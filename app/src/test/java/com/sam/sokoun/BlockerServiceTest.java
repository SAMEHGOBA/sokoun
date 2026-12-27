package com.sam.sokoun;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.util.HashSet;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class BlockerServiceTest {

    private Context app;

    @Before public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        Prefs.clearSession(app);
        Prefs.setAlwaysOn(app, false);
        Prefs.setSchedulesJson(app, "[]");
        Prefs.setBlocked(app, new HashSet<String>());
    }

    @Test public void withNothingToBlockItStopsInsteadOfRunning() {
        ServiceController<BlockerService> c = Robolectric.buildService(BlockerService.class,
                new Intent(app, BlockerService.class));
        BlockerService s = c.create().startCommand(0, 0).get();
        assertNotNull(s);
        assertFalse(BlockerService.running);
    }

    @Test public void withAChoiceAndNoPermissionItDoesNotPretendToBeRunning() {
        HashSet<String> blocked = new HashSet<>();
        blocked.add("com.instagram.android");
        Prefs.setBlocked(app, blocked);
        Prefs.setSession(app, System.currentTimeMillis(), System.currentTimeMillis() + 600_000L, "جلسة تركيز");

        ServiceController<BlockerService> c = Robolectric.buildService(BlockerService.class,
                new Intent(app, BlockerService.class));
        BlockerService s = c.create().startCommand(0, 0).get();
        assertNotNull(s);
        // Robolectric has no tun device, so establish() cannot succeed; the point
        // of this test is that the attempt is clean and the service never claims
        // to be protecting when it is not.
        assertFalse(BlockerService.running);

        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull(nm);
        assertNotNull("the foreground notification is posted before the tunnel is built",
                shadowOf(nm).getNotification(Notify.ID_FOREGROUND));
    }

    @Test public void aStopActionStopsIt() {
        HashSet<String> blocked = new HashSet<>();
        blocked.add("com.instagram.android");
        Prefs.setBlocked(app, blocked);
        ServiceController<BlockerService> c = Robolectric.buildService(BlockerService.class,
                new Intent(app, BlockerService.class).setAction("stop"));
        BlockerService s = c.create().startCommand(0, 0).get();
        assertNotNull(s);
        assertFalse(BlockerService.running);
    }

    @Test public void sessionControlDoesNotProtectWithAnEmptyList() {
        Prefs.setSession(app, System.currentTimeMillis(), System.currentTimeMillis() + 600_000L, "جلسة تركيز");
        assertFalse(SessionCtl.shouldProtect(app));
        assertTrue(SessionCtl.sessionActive(app));
    }
}
