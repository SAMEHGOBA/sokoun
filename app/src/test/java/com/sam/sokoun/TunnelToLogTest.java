package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * End to end for the part that matters: a real packet goes into the tunnel, gets
 * parsed, gets attributed to the rule that is running, and lands in the log.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class TunnelToLogTest {

    private Context app;
    private LogStore store;

    @Before public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        store = LogStore.get(app);
        store.clear();
        Prefs.clearSession(app);
        Prefs.setSchedulesJson(app, "[]");
        Prefs.setAlwaysOn(app, false);
    }

    @Test public void aBlockedDnsLookupIsRecordedWithItsRule() throws Exception {
        Prefs.setSession(app, System.currentTimeMillis(), System.currentTimeMillis() + 900_000L, "جلسة تركيز");
        final String rule = SessionCtl.activeRuleLabel(app);
        assertEquals("جلسة تركيز", rule);

        byte[] dns = Packets.dnsPacket("192.168.1.7", "graph.instagram.com");
        byte[] tcp = Packets.ipv4Tcp("192.168.1.7", "157.240.1.35", 51000, 443);
        Packets.PacketStream in = new Packets.PacketStream(dns, tcp);

        final Aggregator agg = new Aggregator();
        byte[] buffer = new byte[32768];
        for (int i = 0; i < 2; i++) {
            TunnelPump.pumpOnce(in, buffer, new TunnelPump.Sink() {
                @Override public void onPacket(PacketInfo info) {
                    agg.add(System.currentTimeMillis(), "com.instagram.android",
                            info.dnsName, info.dstIp, info.dstPort, info.protocol, rule);
                }
            });
        }
        store.record(agg.drain());

        List<Attempt> rows = store.recent(0L, null, 10);
        assertEquals(2, rows.size());
        boolean sawHost = false;
        for (Attempt a : rows) {
            assertEquals("com.instagram.android", a.pkg);
            assertEquals("جلسة تركيز", a.rule);
            if ("graph.instagram.com".equals(a.host)) sawHost = true;
        }
        assertTrue("the DNS name reached the log", sawHost);
        assertEquals(2, store.countSince(0L));
    }

    @Test public void anExpiredSessionStopsBeingTheRule() {
        Prefs.setSession(app, System.currentTimeMillis() - 1000, System.currentTimeMillis() - 500, "جلسة تركيز");
        assertNull(SessionCtl.activeRuleLabel(app));
        SessionCtl.reconcile(app);
        assertEquals(0L, Prefs.sessionEnd(app));
    }

    @Test public void aRunningScheduleBecomesTheRule() {
        Schedule s = new Schedule("مذاكرة", 0x7F, 0, 0);
        Prefs.setSchedulesJson(app, Schedule.toJson(java.util.Collections.singletonList(s)));
        assertNotNull(SessionCtl.activeRuleLabel(app));
        assertEquals("مذاكرة", SessionCtl.activeRuleLabel(app));
    }
}
