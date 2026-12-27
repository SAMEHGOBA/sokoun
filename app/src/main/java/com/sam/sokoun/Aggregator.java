package com.sam.sokoun;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Holds blocked attempts in memory and merges repeats, so the database is
 * written once every few seconds instead of once per packet.
 */
public final class Aggregator {

    public static final int MAX_KEYS = 500;

    private final Map<String, Attempt> map = new LinkedHashMap<String, Attempt>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Attempt> eldest) {
            return size() > MAX_KEYS;
        }
    };

    public synchronized void add(long ts, String pkg, String host, String ip, int port, int proto, String rule) {
        Attempt a = Attempt.of(ts, pkg, host, ip, port, proto, rule);
        Attempt have = map.get(a.key());
        if (have == null) {
            map.put(a.key(), a);
        } else {
            have.count++;
            have.lastTs = ts;
        }
    }

    public synchronized int size() { return map.size(); }

    /** Empties the buffer and returns what was in it. */
    public synchronized List<Attempt> drain() {
        List<Attempt> out = new ArrayList<>(map.values());
        map.clear();
        return out;
    }
}
