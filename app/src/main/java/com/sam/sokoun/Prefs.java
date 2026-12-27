package com.sam.sokoun;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Single place for the app's stored state. */
public final class Prefs {
    public static final String FILE = "sokoun";
    public static final int MODE_BLOCK = 0;   // block the chosen apps
    public static final int MODE_ALLOW = 1;   // block everything except the chosen apps

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static Set<String> blocked(Context c) {
        Set<String> s = sp(c).getStringSet("blocked", null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public static void setBlocked(Context c, Set<String> s) {
        sp(c).edit().putStringSet("blocked", new HashSet<String>(s)).apply();
    }

    public static int mode(Context c) { return sp(c).getInt("mode", MODE_BLOCK); }

    public static void setMode(Context c, int m) { sp(c).edit().putInt("mode", m).apply(); }

    public static boolean alwaysOn(Context c) { return sp(c).getBoolean("alwaysOn", false); }

    public static void setAlwaysOn(Context c, boolean v) { sp(c).edit().putBoolean("alwaysOn", v).apply(); }

    public static long sessionStart(Context c) { return sp(c).getLong("sessionStart", 0L); }

    public static long sessionEnd(Context c) { return sp(c).getLong("sessionEnd", 0L); }

    public static String sessionLabel(Context c) {
        String s = sp(c).getString("sessionLabel", "");
        return s == null ? "" : s;
    }

    public static void setSession(Context c, long start, long end, String label) {
        sp(c).edit().putLong("sessionStart", start).putLong("sessionEnd", end)
                .putString("sessionLabel", label == null ? "" : label).apply();
    }

    public static void clearSession(Context c) {
        sp(c).edit().remove("sessionEnd").remove("sessionStart").remove("sessionLabel").apply();
    }

    public static String schedulesJson(Context c) {
        String s = sp(c).getString("schedules", "[]");
        return s == null ? "[]" : s;
    }

    public static void setSchedulesJson(Context c, String json) {
        sp(c).edit().putString("schedules", json).apply();
    }

    public static int lastDuration(Context c) { return sp(c).getInt("lastDuration", 25); }

    public static void setLastDuration(Context c, int m) { sp(c).edit().putInt("lastDuration", m).apply(); }

    public static boolean onboardingDone(Context c) { return sp(c).getBoolean("onboardingDone", false); }

    public static void setOnboardingDone(Context c, boolean v) { sp(c).edit().putBoolean("onboardingDone", v).apply(); }
}
