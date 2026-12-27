package com.sam.sokoun;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The apps that could reach the internet, for the picker. */
public final class AppCatalog {

    public static final class App {
        public final String pkg;
        public final String label;

        public App(String pkg, String label) {
            this.pkg = pkg;
            this.label = label;
        }
    }

    private AppCatalog() {}

    public static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        String self = c.getPackageName();
        List<App> out = new ArrayList<>();
        List<ApplicationInfo> all;
        try {
            all = pm.getInstalledApplications(0);
        } catch (Throwable t) {
            all = new ArrayList<>();
        }
        for (ApplicationInfo ai : all) {
            if (ai == null || ai.packageName == null) continue;
            if (ai.packageName.equals(self)) continue;
            try {
                if (pm.checkPermission(android.Manifest.permission.INTERNET, ai.packageName)
                        != PackageManager.PERMISSION_GRANTED) continue;
                if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
            } catch (Throwable t) {
                continue;
            }
            CharSequence label = null;
            try {
                label = pm.getApplicationLabel(ai);
            } catch (Throwable ignored) {
            }
            out.add(new App(ai.packageName, label == null ? ai.packageName : label.toString()));
        }
        final Collator collator = Collator.getInstance(new Locale("ar"));
        Collections.sort(out, new Comparator<App>() {
            @Override public int compare(App a, App b) { return collator.compare(a.label, b.label); }
        });
        return out;
    }

    private static final java.util.Map<String, String> LABELS = new java.util.HashMap<>();

    /** Display name for a package, falling back to the package id. */
    public static String label(android.content.Context c, String pkg) {
        if (pkg == null) return "تطبيق غير معروف";
        String cached = LABELS.get(pkg);
        if (cached != null) return cached;
        String out = pkg;
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            CharSequence l = c.getPackageManager().getApplicationLabel(ai);
            if (l != null) out = l.toString();
        } catch (Throwable ignored) {
        }
        LABELS.put(pkg, out);
        return out;
    }

    /** App icon, or null when it is gone. */
    public static android.graphics.drawable.Drawable icon(android.content.Context c, String pkg) {
        if (pkg == null) return null;
        try {
            return c.getPackageManager().getApplicationIcon(pkg);
        } catch (Throwable t) {
            return null;
        }
    }
}
