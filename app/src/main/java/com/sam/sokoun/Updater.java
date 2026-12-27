package com.sam.sokoun;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The only thing this app ever uses the network for: reading the public release
 * feed of its own repository, and downloading a newer APK from it.
 */
public final class Updater {

    static final String API = "https://api.github.com/repos/SAMEHGOBA/sokoun/releases/latest";
    static final String PREFS = "sokoun_upd";
    static final long AUTO_INTERVAL_MS = 12L * 60 * 60 * 1000;

    public interface Callback {
        void onResult(Offer offer);
    }

    public static final class Offer {
        public final boolean available;
        public final int versionCode;
        public final String tag;
        public final String apkUrl;
        public final String sha256;
        public final long size;
        public final String reason;

        Offer(boolean available, int versionCode, String tag, String apkUrl, String sha256, long size, String reason) {
            this.available = available;
            this.versionCode = versionCode;
            this.tag = tag;
            this.apkUrl = apkUrl;
            this.sha256 = sha256;
            this.size = size;
            this.reason = reason;
        }

        static Offer none(String reason) { return new Offer(false, 0, "", "", null, 0, reason); }
    }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    private Updater() {}

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int installedCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static String installedName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    /** The offer found by an earlier check, if it is still newer than what is installed. */
    public static Offer pending(Context c) {
        SharedPreferences sp = prefs(c);
        int code = sp.getInt("p_code", 0);
        String url = sp.getString("p_url", "");
        if (code <= 0 || url == null || url.isEmpty()) return null;
        if (code <= installedCode(c)) {
            clearPending(c);
            return null;
        }
        return new Offer(true, code, sp.getString("p_tag", ""), url,
                sp.getString("p_sha", null), sp.getLong("p_size", 0), "");
    }

    public static void clearPending(Context c) {
        prefs(c).edit().remove("p_code").remove("p_url").remove("p_tag")
                .remove("p_sha").remove("p_size").apply();
    }

    /** Reads the release feed. Skipped automatically when checked recently. */
    public static void check(final Context ctx, final boolean manual, final Callback cb) {
        final SharedPreferences sp = prefs(ctx);
        long last = sp.getLong("last", 0);
        if (!manual && System.currentTimeMillis() - last < AUTO_INTERVAL_MS) {
            Offer p = pending(ctx);
            if (p != null && cb != null) cb.onResult(p);
            return;
        }
        final Context app = ctx.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override public void run() {
                Offer offer;
                try {
                    offer = fetch(app);
                } catch (Throwable t) {
                    offer = Offer.none("network");
                }
                sp.edit().putLong("last", System.currentTimeMillis()).apply();
                if (offer.available) {
                    sp.edit().putInt("p_code", offer.versionCode)
                            .putString("p_url", offer.apkUrl)
                            .putString("p_tag", offer.tag)
                            .putString("p_sha", offer.sha256 == null ? "" : offer.sha256)
                            .putLong("p_size", offer.size).apply();
                }
                if (cb != null) cb.onResult(offer);
            }
        });
    }

    private static Offer fetch(Context ctx) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(API).openConnection();
            c.setConnectTimeout(9000);
            c.setReadTimeout(9000);
            c.setRequestProperty("User-Agent", "sokoun-android");
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) return Offer.none("http " + c.getResponseCode());

            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            InputStream in = new BufferedInputStream(c.getInputStream());
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();

            JSONObject o = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            String body = o.optString("body", "");
            String tag = o.optString("tag_name", "");
            String url = "";
            long size = 0;
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    if (name.toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                        url = a.optString("browser_download_url", "");
                        size = a.optLong("size", 0);
                        break;
                    }
                }
            }
            UpdateCheck.Result r = UpdateCheck.evaluate(body, installedCode(ctx), url != null && !url.isEmpty());
            if (!r.offer) return Offer.none(r.reason);
            return new Offer(true, r.versionCode, tag, url, r.sha256, size, "");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Downloads the APK, checks its hash when the release declared one, then installs it. */
    public static void downloadAndInstall(final Context ctx, final Offer offer, final Callback cb) {
        final Context app = ctx.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override public void run() {
                Offer result;
                try {
                    File dir = new File(app.getCacheDir(), "updates");
                    if (!dir.exists()) dir.mkdirs();
                    File apk = new File(dir, "sokoun-" + offer.versionCode + ".apk");
                    HttpURLConnection c = (HttpURLConnection) new URL(offer.apkUrl).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", "sokoun-android");
                    c.setInstanceFollowRedirects(true);
                    if (c.getResponseCode() != 200) {
                        result = Offer.none("download " + c.getResponseCode());
                    } else {
                        OutputStream out = new FileOutputStream(apk);
                        InputStream in = new BufferedInputStream(c.getInputStream());
                        byte[] chunk = new byte[16384];
                        int n;
                        while ((n = in.read(chunk)) > 0) out.write(chunk, 0, n);
                        out.close();
                        in.close();
                        c.disconnect();

                        if (offer.sha256 != null && !offer.sha256.isEmpty()) {
                            String got = sha256(apk);
                            if (!offer.sha256.equalsIgnoreCase(got)) {
                                apk.delete();
                                result = Offer.none("hash mismatch");
                                if (cb != null) cb.onResult(result);
                                return;
                            }
                        }
                        install(app, apk);
                        result = new Offer(true, offer.versionCode, offer.tag, offer.apkUrl, offer.sha256, offer.size, "installing");
                    }
                } catch (Throwable t) {
                    result = Offer.none("download failed");
                }
                if (cb != null) cb.onResult(result);
            }
        });
    }

    /** Hands the file to the system installer. */
    public static void install(Context ctx, File apk) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".files", apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }

    /** True when Android will let this app hand an APK to the installer. */
    public static boolean canInstall(Context c) {
        try {
            return c.getPackageManager().canRequestPackageInstalls();
        } catch (Throwable t) {
            return Build.VERSION.SDK_INT < 26;
        }
    }

    public static void askInstallPermission(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** One line of Arabic for a check result, for the card and the settings screen. */
    public static String describe(Context c, Offer o) {
        if (o == null) return "مش قادر أتحقق من التحديثات دلوقتي";
        if (o.available) {
            String name = o.tag == null || o.tag.isEmpty() ? String.valueOf(o.versionCode) : o.tag;
            String size = o.size > 0 ? " (" + Math.max(1, o.size / (1024 * 1024)) + " ميجا)" : "";
            return "سُكون " + name + " جاهزة" + size;
        }
        String r = o.reason == null ? "" : o.reason;
        if (r.startsWith("not newer")) return "إنت على آخر نسخة (" + installedName(c) + ")";
        if (r.equals("no versionCode line")) return "آخر نسخة على GitHub مش مكتوب فيها سطر versionCode، فمش هينفع أتأكد إنها أحدث";
        if (r.equals("versionCode line disagrees with itself")) return "رقم الإصدار مكتوب مرتين بأرقام مختلفة، مش هعرض حاجة";
        if (r.equals("no apk in the release")) return "النسخة الجديدة على GitHub مفيهاش ملف APK";
        if (r.equals("no release body")) return "النسخة الجديدة مفيهاش وصف، مش هعرض حاجة";
        if (r.startsWith("http 404")) return "مفيش نسخ منشورة على GitHub لسه";
        if (r.equals("hash mismatch")) return "الملف اللي نزل مش مطابق للبصمة، اتمسح";
        return "مش قادر أوصل لـ GitHub دلوقتي";
    }
}
