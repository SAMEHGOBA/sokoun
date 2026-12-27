package com.sam.sokoun;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

/** Channels, the ongoing protection notification and the one-off alerts. */
public final class Notify {

    public static final String CH_STATE = "state";
    public static final String CH_EVENTS = "events";
    public static final int ID_FOREGROUND = 11;
    public static final int ID_EVENT = 12;

    private Notify() {}

    public static void ensureChannels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel state = new NotificationChannel(CH_STATE, "حالة الحماية", NotificationManager.IMPORTANCE_LOW);
        state.setDescription("بتفضل ظاهرة طول ما الحجب شغّال");
        state.setShowBadge(false);
        nm.createNotificationChannel(state);
        NotificationChannel events = new NotificationChannel(CH_EVENTS, "تنبيهات", NotificationManager.IMPORTANCE_DEFAULT);
        events.setDescription("لما الحماية تتوقف أو تحتاج منك حاجة");
        nm.createNotificationChannel(events);
    }

    public static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent stopIntent(Context c) {
        Intent i = new Intent(c, ActionReceiver.class).setAction(ActionReceiver.ACTION_STOP);
        return PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** The ongoing notification. When countdownEnd > 0 it counts down by itself. */
    public static Notification foreground(Context c, String title, String text, long countdownEnd) {
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_STATE)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(openApp(c))
                .addAction(R.drawable.ic_stop, "إيقاف", stopIntent(c));
        if (countdownEnd > 0) {
            b.setWhen(countdownEnd).setUsesChronometer(true);
            if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true);
        } else {
            b.setWhen(System.currentTimeMillis());
        }
        return b.build();
    }

    public static void event(Context c, int id, String title, String text) {
        ensureChannels(c);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_EVENTS)
                .setSmallIcon(R.drawable.ic_warning)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openApp(c));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }
}
