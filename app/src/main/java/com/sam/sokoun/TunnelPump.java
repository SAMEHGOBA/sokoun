package com.sam.sokoun;

import java.io.IOException;
import java.io.InputStream;

/** The read side of the tunnel: take a packet, learn from it, drop it. */
public final class TunnelPump {

    public interface Sink {
        void onPacket(PacketInfo info);
    }

    private TunnelPump() {}

    /** Returns false when the tunnel is closed. */
    public static boolean pumpOnce(InputStream in, byte[] buffer, Sink sink) throws IOException {
        int n = in.read(buffer);
        if (n <= 0) return false;
        PacketInfo p = PacketParser.parse(buffer, n);
        if (p != null && sink != null) sink.onPacket(p);
        return true;
    }
}
