package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.button.MaterialButton;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashSet;

/**
 * Every screen is actually created and laid out here. This is the check that a
 * layout cannot ship without having been inflated.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LaunchTest {

    private Context app;

    @Before public void seed() {
        app = ApplicationProvider.getApplicationContext();
        HashSet<String> blocked = new HashSet<>();
        blocked.add("com.instagram.android");
        Prefs.setBlocked(app, blocked);
        Prefs.setMode(app, Prefs.MODE_BLOCK);
        Prefs.clearSession(app);
        Prefs.setSchedulesJson(app, "[]");
        LogStore.get(app).clear();
    }

    @Test public void homeScreenOpens() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                TextView title = a.findViewById(R.id.statusTitle);
                TextView sub = a.findViewById(R.id.statusSub);
                TextView apps = a.findViewById(R.id.appsCount);
                MaterialButton action = a.findViewById(R.id.btnAction);
                assertNotNull(title);
                assertNotNull(title.getText());
                assertTrue(title.getText().length() > 0);
                assertEquals("تطبيق واحد", apps.getText().toString());
                assertEquals("ابدأ جلسة تركيز", action.getText().toString());
                assertTrue(sub.getText().length() > 0);
            });
        }
    }

    @Test public void homeShowsARunningSession() {
        Prefs.setSession(app, System.currentTimeMillis(), System.currentTimeMillis() + 25 * 60_000L, "جلسة تركيز");
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                TextView title = a.findViewById(R.id.statusTitle);
                TextView big = a.findViewById(R.id.statusBig);
                MaterialButton action = a.findViewById(R.id.btnAction);
                assertEquals("جلسة تركيز شغّالة", title.getText().toString());
                assertEquals(android.view.View.VISIBLE, big.getVisibility());
                assertTrue(big.getText().toString().contains(":"));
                assertEquals("إيقاف الجلسة", action.getText().toString());
            });
        }
    }

    @Test public void theUpdateCardShowsWhenANewerBuildIsKnown() {
        Updater.prefs(app).edit().putInt("p_code", 99).putString("p_url", "https://example.invalid/x.apk")
                .putString("p_tag", "v1.9").putInt("dismissed", 0).apply();
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                android.view.View card = a.findViewById(R.id.cardUpdate);
                TextView text = a.findViewById(R.id.updateText);
                assertEquals(android.view.View.VISIBLE, card.getVisibility());
                assertTrue(text.getText().toString().contains("v1.9"));
            });
        }
        Updater.clearPending(app);
    }

    @Test public void theUpdateCardStaysAwayWhenNothingNewerIsKnown() {
        Updater.clearPending(app);
        Updater.prefs(app).edit().putInt("dismissed", 0).apply();
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> assertEquals(android.view.View.GONE,
                    a.findViewById(R.id.cardUpdate).getVisibility()));
        }
    }

    @Test public void appsScreenOpens() {
        try (ActivityScenario<AppsActivity> s = ActivityScenario.launch(AppsActivity.class)) {
            s.onActivity(a -> {
                assertNotNull(a.findViewById(R.id.list));
                TextView footer = a.findViewById(R.id.footer);
                assertTrue(footer.getText().toString(), footer.getText().toString().contains("تطبيق واحد"));
            });
        }
    }

    @Test public void schedulesScreenOpens() {
        try (ActivityScenario<SchedulesActivity> s = ActivityScenario.launch(SchedulesActivity.class)) {
            s.onActivity(a -> {
                assertNotNull(a.findViewById(R.id.list));
                assertEquals(android.view.View.VISIBLE, a.findViewById(R.id.empty).getVisibility());
            });
        }
    }

    @Test public void scheduleEditorOpens() {
        try (ActivityScenario<ScheduleEditActivity> s = ActivityScenario.launch(ScheduleEditActivity.class)) {
            s.onActivity(a -> {
                assertNotNull(a.findViewById(R.id.nameInput));
                MaterialButton start = a.findViewById(R.id.btnStart);
                assertTrue(start.getText().toString().startsWith("من "));
            });
        }
    }

    @Test public void logScreenOpens() {
        try (ActivityScenario<LogActivity> s = ActivityScenario.launch(LogActivity.class)) {
            s.onActivity(a -> {
                assertNotNull(a.findViewById(R.id.logList));
                assertEquals(android.view.View.VISIBLE, a.findViewById(R.id.empty).getVisibility());
                TextView sum = a.findViewById(R.id.sumCount);
                assertEquals("0", sum.getText().toString());
            });
        }
    }

    @Test public void settingsScreenOpens() {
        try (ActivityScenario<SettingsActivity> s = ActivityScenario.launch(SettingsActivity.class)) {
            s.onActivity(a -> {
                assertNotNull(a.findViewById(R.id.swAlways));
                TextView v = a.findViewById(R.id.version);
                assertTrue(v.getText().toString().startsWith("سكون 1."));
            });
        }
    }
}
