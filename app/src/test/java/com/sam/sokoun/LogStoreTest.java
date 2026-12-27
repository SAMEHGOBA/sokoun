package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LogStoreTest {

    private LogStore store;

    @Before public void setUp() {
        Context c = ApplicationProvider.getApplicationContext();
        store = new LogStore(c);
        store.clear();
    }

    private Attempt row(long ts, String pkg, String host, int count) {
        Attempt a = Attempt.of(ts, pkg, host, "1.2.3.4", 443, 6, "جلسة تركيز");
        a.count = count;
        return a;
    }

    @Test public void recordsWhatWasBlockedAndCountsIt() {
        long now = System.currentTimeMillis();
        List<Attempt> batch = new ArrayList<>();
        batch.add(row(now, "com.instagram.android", "graph.instagram.com", 5));
        batch.add(row(now + 1, "com.zhiliaoapp.musically", "api.tiktok.com", 3));
        store.record(batch);

        assertEquals(8, store.countSince(now - 1000));
        assertEquals(2, store.appsSince(now - 1000));
        List<Attempt> rows = store.recent(now - 1000, null, 10);
        assertEquals(2, rows.size());
        // newest first
        assertEquals("api.tiktok.com", rows.get(0).host);
        assertEquals("graph.instagram.com", rows.get(1).host);
    }

    @Test public void filtersByApp() {
        long now = System.currentTimeMillis();
        List<Attempt> batch = new ArrayList<>();
        batch.add(row(now, "a", "a.com", 1));
        batch.add(row(now, "b", "b.com", 1));
        store.record(batch);
        List<Attempt> only = store.recent(now - 1000, "b", 10);
        assertEquals(1, only.size());
        assertEquals("b.com", only.get(0).host);
    }

    @Test public void topAppsComesBiggestFirst() {
        long now = System.currentTimeMillis();
        List<Attempt> batch = new ArrayList<>();
        batch.add(row(now, "small", "x", 2));
        batch.add(row(now, "big", "y", 40));
        store.record(batch);
        List<Attempt> top = store.topApps(now - 1000, 5);
        assertEquals("big", top.get(0).pkg);
        assertEquals(40, top.get(0).count);
    }

    @Test public void theLogIsTrimmedToTheRowCap() {
        long now = System.currentTimeMillis();
        List<Attempt> batch = new ArrayList<>();
        for (int i = 0; i < LogStore.MAX_ROWS + 300; i++) {
            batch.add(row(now - i, "pkg" + (i % 20), "h" + i, 1));
        }
        store.record(batch);
        assertTrue("row count was " + store.rowCount(), store.rowCount() <= LogStore.MAX_ROWS);
    }

    @Test public void nothingOlderThanTheKeepWindowSurvives() {
        long now = System.currentTimeMillis();
        long old = now - LogStore.KEEP_MS - 60_000L;
        List<Attempt> batch = new ArrayList<>();
        batch.add(row(old, "old", "old.com", 1));
        batch.add(row(now, "new", "new.com", 1));
        store.record(batch);
        assertEquals(1, store.recent(0L, null, 10).size());
        assertEquals("new", store.recent(0L, null, 10).get(0).pkg);
    }

    @Test public void clearingWipesEverything() {
        store.record(java.util.Collections.singletonList(row(System.currentTimeMillis(), "x", "y", 1)));
        store.clear();
        assertEquals(0, store.rowCount());
    }
}
