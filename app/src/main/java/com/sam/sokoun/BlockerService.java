package com.sam.sokoun;

import android.app.Notification;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The local firewall. Traffic of the chosen apps is routed into this tunnel and
 * thrown away, so those apps cannot reach the internet while everything else
 * keeps working normally.
 */
public class BlockerService extends VpnService implements TunnelPump.Sink {

    public static volatile boolean running = false;

    private static final String ADDR4 = "10.66.0.1";
    private static final String ADDR6 = "fd00:1:fd00:1:fd00:1:fd00:1";

    private ParcelFileDescriptor tunnel;
    private Thread reader;
    private volatile boolean stop;
    private String activeSignature = "";

    private final Aggregator aggregator = new Aggregator();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ExecutorService writer;
    private ConnectivityManager cm;
    private PackageManager pm;

    private final Map<String, Integer> uidCache = new HashMap<>();
    private final Map<String, Long> uidCacheAt = new HashMap<>();

    private final Runnable flushTick = new Runnable() {
        @Override public void run() {
            flush();
            if (!stop) handler.postDelayed(this, 5000);
        }
    };

    private final Runnable stateTick = new Runnable() {
        @Override public void run() {
            if (stop) return;
            if (!SessionCtl.shouldProtect(BlockerService.this)) {
                flush();
                stopSelf();
                return;
            }
            String sig = signature();
            if (!sig.equals(activeSignature)) {
                flush();
                teardownTunnel();
                if (!establish()) {
                    stopSelf();
                    return;
                }
            }
            handler.postDelayed(this, 20000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        pm = getPackageManager();
        cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        writer = Executors.newSingleThreadExecutor();
        Notify.ensureChannels(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if ("stop".equals(action)) {
            flush();
            stopSelf();
            return START_NOT_STICKY;
        }
        Notification n = Notify.foreground(this, title(), text(), countdownEnd());
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(Notify.ID_FOREGROUND, n,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(Notify.ID_FOREGROUND, n);
            }
        } catch (Throwable t) {
            startForeground(Notify.ID_FOREGROUND, n);
        }

        if (!SessionCtl.shouldProtect(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        String sig = signature();
        if (tunnel == null || !sig.equals(activeSignature)) {
            teardownTunnel();
            if (!establish()) {
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        handler.removeCallbacks(flushTick);
        handler.removeCallbacks(stateTick);
        handler.postDelayed(flushTick, 5000);
        handler.postDelayed(stateTick, 20000);
        return START_STICKY;
    }

    private String title() {
        String rule = SessionCtl.activeRuleLabel(this);
        return rule == null ? "سكون شغّال" : "سكون — " + rule;
    }

    private String text() {
        int n = Prefs.blocked(this).size();
        if (Prefs.mode(this) == Prefs.MODE_ALLOW) {
            return "مسموح " + Fmt.apps(n) + " بالإنترنت، والباقي محجوب";
        }
        return "محجوب " + Fmt.apps(n) + " عن الإنترنت";
    }

    private long countdownEnd() {
        return SessionCtl.sessionActive(this) ? Prefs.sessionEnd(this) : 0L;
    }

    private String signature() {
        Set<String> b = Prefs.blocked(this);
        List<String> list = new ArrayList<>(b);
        Collections.sort(list);
        return Prefs.mode(this) + ":" + list;
    }

    /** Builds the tunnel. Returns false when it could not be built. */
    private boolean establish() {
        Set<String> blocked = Prefs.blocked(this);
        int mode = Prefs.mode(this);
        if (!BlockEngine.shouldRun(blocked, mode, true)) return false;

        Builder b = new Builder();
        b.setSession("سكون");
        try {
            b.addAddress(ADDR4, 32);
            b.addAddress(ADDR6, 128);
        } catch (Throwable ignored) {
        }
        b.addRoute("0.0.0.0", 0);
        try {
            b.addRoute("::", 0);
        } catch (Throwable ignored) {
        }
        b.setMtu(1500);
        try {
            b.setBlocking(true);
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                b.setMetered(false);
            } catch (Throwable ignored) {
            }
        }

        List<String> allowed = BlockEngine.allowedAppsForVpn(blocked, mode, getPackageName());
        for (String p : allowed) {
            try {
                b.addAllowedApplication(p);
            } catch (PackageManager.NameNotFoundException ignored) {
            } catch (Throwable ignored) {
            }
        }
        List<String> disallowed = BlockEngine.disallowedAppsForVpn(blocked, mode, getPackageName());
        for (String p : disallowed) {
            try {
                b.addDisallowedApplication(p);
            } catch (PackageManager.NameNotFoundException ignored) {
            } catch (Throwable ignored) {
            }
        }

        ParcelFileDescriptor fd;
        try {
            fd = b.establish();
        } catch (Throwable t) {
            fd = null;
        }
        if (fd == null) {
            Notify.event(this, Notify.ID_EVENT, "الحماية مشتغلتش",
                    "أندرويد رفض تشغيل الـ VPN. لو في تطبيق VPN تاني شغّال، اقفله وجرب تاني من سكون.");
            return false;
        }
        tunnel = fd;
        activeSignature = signature();
        stop = false;
        running = true;
        reader = new Thread(new Runnable() {
            @Override public void run() {
                loop();
            }
        }, "sokoun-tunnel");
        reader.setDaemon(true);
        reader.start();
        return true;
    }

    private void loop() {
        byte[] buffer = new byte[32768];
        try {
            InputStream in = new FileInputStream(tunnel.getFileDescriptor());
            while (!stop && !Thread.currentThread().isInterrupted()) {
                if (!TunnelPump.pumpOnce(in, buffer, this)) break;
            }
        } catch (Throwable ignored) {
        } finally {
            flush();
            running = false;
        }
    }

    @Override public void onPacket(PacketInfo p) {
        String rule = SessionCtl.activeRuleLabel(this);
        if (rule == null) rule = "حجب";
        String pkg = packageFor(ownerUid(p));
        aggregator.add(System.currentTimeMillis(), pkg, p.dnsName, p.dstIp, p.dstPort, p.protocol, rule);
    }

    /** Which app owns the socket that sent this packet, when Android can tell us. */
    private int ownerUid(PacketInfo p) {
        if (Build.VERSION.SDK_INT < 29 || cm == null) return -1;
        String key = p.srcIp + ":" + p.srcPort;
        long now = System.currentTimeMillis();
        Integer cached = uidCache.get(key);
        Long at = uidCacheAt.get(key);
        if (cached != null && at != null && now - at < 120000L) return cached;
        int uid = -1;
        try {
            InetAddress src = InetAddress.getByName(p.srcIp);
            InetAddress dst = InetAddress.getByName(p.dstIp);
            uid = cm.getConnectionOwnerUid(p.protocol,
                    new InetSocketAddress(src, p.srcPort),
                    new InetSocketAddress(dst, p.dstPort));
        } catch (Throwable ignored) {
        }
        if (uidCache.size() > 400) {
            uidCache.clear();
            uidCacheAt.clear();
        }
        uidCache.put(key, uid);
        uidCacheAt.put(key, now);
        return uid;
    }

    private String packageFor(int uid) {
        if (uid < 0 || pm == null) return null;
        try {
            String[] pkgs = pm.getPackagesForUid(uid);
            if (pkgs != null && pkgs.length > 0) return pkgs[0];
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Writes whatever the tunnel learned to the log. */
    private void flush() {
        final List<Attempt> batch = aggregator.drain();
        if (batch.isEmpty() || writer == null || writer.isShutdown()) return;
        try {
            writer.execute(new Runnable() {
                @Override public void run() {
                    try {
                        LogStore.get(BlockerService.this).record(batch);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void teardownTunnel() {
        stop = true;
        running = false;
        if (reader != null) {
            reader.interrupt();
            reader = null;
        }
        if (tunnel != null) {
            try {
                tunnel.close();
            } catch (Throwable ignored) {
            }
            tunnel = null;
        }
    }

    @Override public void onRevoke() {
        teardownTunnel();
        Notify.event(this, Notify.ID_EVENT, "الحماية اتوقفت",
                "تطبيق تاني أخد مكان الـ VPN، فسكون وقف. افتح سكون وشغّل الحماية تاني.");
        stopSelf();
        super.onRevoke();
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        flush();
        teardownTunnel();
        running = false;
        if (writer != null) writer.shutdown();
        super.onDestroy();
    }
}
