package com.sam.sokoun;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowPackageManager;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Draws the real screens, laid out by the real Android layout engine, into PNGs
 * so the result can be looked at instead of assumed.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
public class ScreenshotTest {

    private Context app;

    private static final String[][] APPS = {
            {"com.instagram.android", "Instagram"},
            {"com.zhiliaoapp.musically", "TikTok"},
            {"com.google.android.youtube", "YouTube"},
            {"com.facebook.katana", "Facebook"},
            {"com.whatsapp", "WhatsApp"},
            {"com.twitter.android", "X"},
            {"com.snapchat.android", "Snapchat"},
            {"com.netflix.mediaclient", "Netflix"},
            {"com.spotify.music", "Spotify"},
    };

    @Before public void seed() {
        app = ApplicationProvider.getApplicationContext();
        PackageManager pm = app.getPackageManager();
        ShadowPackageManager spm = Shadows.shadowOf(pm);
        for (String[] a : APPS) {
            ApplicationInfo ai = new ApplicationInfo();
            ai.packageName = a[0];
            ai.nonLocalizedLabel = a[1];
            ai.flags = ApplicationInfo.FLAG_INSTALLED;
            PackageInfo pi = new PackageInfo();
            pi.packageName = a[0];
            pi.applicationInfo = ai;
            pi.requestedPermissions = new String[]{Manifest.permission.INTERNET};
            pi.requestedPermissionsFlags = new int[]{PackageInfo.REQUESTED_PERMISSION_GRANTED};
            spm.installPackage(pi);
            spm.addActivityIfNotPresent(new ComponentName(a[0], a[0] + ".Main"));
        }

        HashSet<String> blocked = new HashSet<>();
        blocked.add("com.instagram.android");
        blocked.add("com.zhiliaoapp.musically");
        blocked.add("com.google.android.youtube");
        blocked.add("com.facebook.katana");
        Prefs.setBlocked(app, blocked);
        Prefs.setMode(app, Prefs.MODE_BLOCK);

        List<Schedule> schedules = new ArrayList<>();
        Schedule work = new Schedule("الشغل", 0x1F, 9 * 60, 17 * 60);
        schedules.add(work);
        Schedule night = new Schedule("قبل النوم", 0x7F, 23 * 60, 1 * 60);
        night.enabled = false;
        schedules.add(night);
        Prefs.setSchedulesJson(app, Schedule.toJson(schedules));

        LogStore store = LogStore.get(app);
        store.clear();
        long now = System.currentTimeMillis();
        List<Attempt> batch = new ArrayList<>();
        Attempt ig = Attempt.of(now - 90_000, "com.instagram.android", "graph.instagram.com", "157.240.1.35", 443, 6, "جلسة تركيز");
        ig.count = 14;
        Attempt tt = Attempt.of(now - 300_000, "com.zhiliaoapp.musically", "api.tiktok.com", "31.13.64.35", 443, 6, "جلسة تركيز");
        tt.count = 9;
        Attempt yt = Attempt.of(now - 600_000, "com.google.android.youtube", "www.youtube.com", "142.250.1.1", 443, 6, "الشغل");
        yt.count = 5;
        batch.add(ig);
        batch.add(tt);
        batch.add(yt);
        batch.add(Attempt.of(now - 900_000, "com.facebook.katana", null, "157.240.2.1", 443, 6, "الشغل"));
        batch.add(Attempt.of(now - 3_600_000, "com.instagram.android", "i.instagram.com", "157.240.1.40", 443, 6, "الشغل"));
        store.record(batch);
        Prefs.clearSession(app);
    }

    private void shoot(ActivityScenario<?> scenario, String name) throws Exception {
        scenario.onActivity(a -> {
            if (a instanceof AppsActivity) {
                androidx.recyclerview.widget.RecyclerView rv = a.findViewById(R.id.list);
                if (rv != null && rv.getAdapter() instanceof AppListAdapter) {
                    List<AppCatalog.App> fake = new ArrayList<>();
                    for (String[] s : APPS) fake.add(new AppCatalog.App(s[0], s[1]));
                    ((AppListAdapter) rv.getAdapter()).setData(fake, Prefs.blocked(a));
                }
            }
            View root = a.getWindow().getDecorView();
            int w = 1080, h = 2400;
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(0xFFF4FBFA);
            root.draw(canvas);
            try {
                File out = new File("/tmp/shots/" + name + ".png");
                FileOutputStream fos = new FileOutputStream(out);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.close();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test public void captureAllScreens() throws Exception {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            shoot(s, "1-home-idle");
        }
        Prefs.setSession(app, System.currentTimeMillis(), System.currentTimeMillis() + 24 * 60_000L + 38_000L, "جلسة تركيز");
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            shoot(s, "2-home-session");
        }
        Prefs.clearSession(app);
        Updater.prefs(app).edit().putInt("p_code", 3).putString("p_url", "https://example.invalid/x.apk")
                .putString("p_tag", "v1.2").putLong("p_size", 4300000).putInt("dismissed", 0).apply();
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            shoot(s, "8-home-update");
        }
        Updater.clearPending(app);
        try (ActivityScenario<AppsActivity> s = ActivityScenario.launch(AppsActivity.class)) {
            shoot(s, "3-apps");
        }
        try (ActivityScenario<SchedulesActivity> s = ActivityScenario.launch(SchedulesActivity.class)) {
            shoot(s, "4-schedules");
        }
        try (ActivityScenario<LogActivity> s = ActivityScenario.launch(LogActivity.class)) {
            shoot(s, "5-log");
        }
        try (ActivityScenario<SettingsActivity> s = ActivityScenario.launch(SettingsActivity.class)) {
            shoot(s, "6-settings");
        }
        try (ActivityScenario<ScheduleEditActivity> s = ActivityScenario.launch(ScheduleEditActivity.class)) {
            shoot(s, "7-schedule-edit");
        }
    }
}
