package com.sam.sokoun;

/** One coalesced record of blocked traffic: a destination, an app and a rule. */
public final class Attempt {
    public long ts;
    public long lastTs;
    public String pkg;      // may be null when the system could not say which app
    public String host;     // DNS question name when there was one
    public String ip;
    public int port;
    public int proto;
    public String rule = "";
    public int count = 1;

    public static Attempt of(long ts, String pkg, String host, String ip, int port, int proto, String rule) {
        Attempt a = new Attempt();
        a.ts = ts;
        a.lastTs = ts;
        a.pkg = pkg;
        a.host = host;
        a.ip = ip;
        a.port = port;
        a.proto = proto;
        a.rule = rule == null ? "" : rule;
        return a;
    }

    public String key() {
        return (pkg == null ? "-" : pkg) + "|" + (host == null ? "" : host) + "|" + ip + "|" + port + "|" + proto + "|" + rule;
    }
}
