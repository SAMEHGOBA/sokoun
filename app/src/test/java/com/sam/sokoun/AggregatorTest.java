package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class AggregatorTest {

    @Test public void repeatsCollapseIntoOneRecordWithACount() {
        Aggregator a = new Aggregator();
        for (int i = 0; i < 7; i++) {
            a.add(1000L + i, "com.instagram.android", "graph.instagram.com", "157.240.1.35", 443, 6, "جلسة تركيز");
        }
        List<Attempt> out = a.drain();
        assertEquals(1, out.size());
        assertEquals(7, out.get(0).count);
        assertEquals("graph.instagram.com", out.get(0).host);
        assertEquals(1006L, out.get(0).lastTs);
        assertTrue(a.drain().isEmpty());
    }

    @Test public void differentDestinationsStaySeparate() {
        Aggregator a = new Aggregator();
        a.add(1L, "p", "a.com", "1.1.1.1", 443, 6, "r");
        a.add(1L, "p", "b.com", "2.2.2.2", 443, 6, "r");
        a.add(1L, "p", "a.com", "1.1.1.1", 443, 6, "جلسة تركيز");
        assertEquals(3, a.drain().size());
    }

    @Test public void theBufferCannotGrowWithoutLimit() {
        Aggregator a = new Aggregator();
        for (int i = 0; i < Aggregator.MAX_KEYS + 200; i++) {
            a.add(1L, "p" + i, null, "10.0.0." + (i % 250), 80, 6, "r");
        }
        assertEquals(Aggregator.MAX_KEYS, a.size());
    }
}
