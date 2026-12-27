package com.sam.sokoun;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.ZonedDateTime;
import java.util.List;

/** Wakes the app exactly when a window or a session boundary is due. */
public final class Alarms {

    private static final int REQ = 42;

    private Alarms() {}

    private static PendingIntent pi(Context c) {
        Intent i = new Intent(c, TickReceiver.class).setAction(TickReceiver.ACTION_TICK);
        return PendingIntent.getBroadcast(c, REQ, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static long nextWakeAt(Context c) {
        long now = System.currentTimeMillis();
        long best = 0L;
        long sessionEnd = Prefs.sessionEnd(c);
        if (sessionEnd > now) best = sessionEnd;
        List<Schedule> list = Schedule.parse(Prefs.schedulesJson(c));
        long sched = ScheduleEngine.nextChangeAt(list, ZonedDateTime.now());
        if (sched > now && (best == 0L || sched < best)) best = sched;
        if (best == 0L && Prefs.alwaysOn(c)) best = now + 15 * 60 * 1000L;
        return best;
    }

    public static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent p = pi(c);
        am.cancel(p);
        long at = nextWakeAt(c);
        if (at <= 0L) return;
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            }
        } catch (Throwable t) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, at, p);
            } catch (Throwable ignored) {
            }
        }
    }
}
