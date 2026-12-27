package com.sam.sokoun;

import android.content.Context;
import android.content.Intent;
import android.net.VpnService;

import androidx.core.content.ContextCompat;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

/** Decides whether protection should be running, and starts or stops it. */
public final class SessionCtl {

    private SessionCtl() {}

    public static boolean sessionActive(Context c) {
        long end = Prefs.sessionEnd(c);
        return end > 0 && end > System.currentTimeMillis();
    }

    public static void startSession(Context c, int minutes, String label) {
        long now = System.currentTimeMillis();
        Prefs.setSession(c, now, now + minutes * 60_000L, label);
        Prefs.setLastDuration(c, minutes);
        reconcile(c);
    }

    public static void stopSession(Context c) {
        Prefs.clearSession(c);
        reconcile(c);
    }

    /** Name of the rule that is protecting right now, or null. */
    public static String activeRuleLabel(Context c) {
        if (sessionActive(c)) return "جلسة تركيز";
        List<Schedule> list = Schedule.parse(Prefs.schedulesJson(c));
        Schedule s = ScheduleEngine.activeRule(list, ZonedDateTime.now());
        if (s != null) return s.name == null || s.name.isEmpty() ? "جدول" : s.name;
        if (Prefs.alwaysOn(c)) return "الحماية الدايمة";
        return null;
    }

    public static boolean shouldProtect(Context c) {
        Set<String> blocked = Prefs.blocked(c);
        if (blocked.isEmpty()) return false;
        boolean active = sessionActive(c) || Prefs.alwaysOn(c)
                || ScheduleEngine.activeRule(Schedule.parse(Prefs.schedulesJson(c)), ZonedDateTime.now()) != null;
        if (!active) return false;
        try {
            return VpnService.prepare(c) == null;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Brings the tunnel and the alarm in line with the stored state. */
    public static void reconcile(Context c) {
        long end = Prefs.sessionEnd(c);
        if (end > 0 && end <= System.currentTimeMillis()) Prefs.clearSession(c);
        boolean need = shouldProtect(c);
        Intent svc = new Intent(c, BlockerService.class);
        if (need) {
            try {
                ContextCompat.startForegroundService(c, svc);
            } catch (Throwable ignored) {
            }
        } else {
            try {
                c.stopService(svc);
            } catch (Throwable ignored) {
            }
        }
        Alarms.scheduleNext(c);
    }
}
