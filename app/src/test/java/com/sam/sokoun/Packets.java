package com.sam.sokoun;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Builds real packet bytes for the tests. */
final class Packets {

    static byte[] ipv4Tcp(String src, String dst, int sport, int dport) {
        byte[] b = new byte[44];
        b[0] = 0x45;
        b[2] = 0;
        b[3] = 44;
        b[8] = 64;
        b[9] = 6; // TCP
        putIp4(b, 12, src);
        putIp4(b, 16, dst);
        b[20] = (byte) (sport >> 8);
        b[21] = (byte) sport;
        b[22] = (byte) (dport >> 8);
        b[23] = (byte) dport;
        return b;
    }

    static byte[] ipv4Udp(String src, String dst, int sport, int dport, byte[] payload) {
        int total = 28 + (payload == null ? 0 : payload.length);
        byte[] b = new byte[total];
        b[0] = 0x45;
        b[2] = (byte) (total >> 8);
        b[3] = (byte) total;
        b[8] = 64;
        b[9] = 17; // UDP
        putIp4(b, 12, src);
        putIp4(b, 16, dst);
        b[20] = (byte) (sport >> 8);
        b[21] = (byte) sport;
        b[22] = (byte) (dport >> 8);
        b[23] = (byte) dport;
        if (payload != null) System.arraycopy(payload, 0, b, 28, payload.length);
        return b;
    }

    static byte[] ipv6Udp(String src, String dst, int sport, int dport, byte[] payload) {
        int total = 48 + (payload == null ? 0 : payload.length);
        byte[] b = new byte[total];
        b[0] = 0x60;
        b[4] = (byte) ((payload == null ? 0 : payload.length + 8) >> 8);
        b[5] = (byte) (payload == null ? 8 : payload.length + 8);
        b[6] = 17;
        b[7] = 64;
        putIp6(b, 8, src);
        putIp6(b, 24, dst);
        b[40] = (byte) (sport >> 8);
        b[41] = (byte) sport;
        b[42] = (byte) (dport >> 8);
        b[43] = (byte) dport;
        if (payload != null) System.arraycopy(payload, 0, b, 48, payload.length);
        return b;
    }

    static byte[] dnsQuery(String name) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x12);
        out.write(0x34);
        out.write(0x01); // standard query, recursion desired
        out.write(0x00);
        out.write(0x00);
        out.write(0x01); // 1 question
        for (int i = 0; i < 6; i++) out.write(0);
        for (String part : name.split("\\.")) {
            out.write(part.length());
            for (int i = 0; i < part.length(); i++) out.write(part.charAt(i));
        }
        out.write(0);
        out.write(0);
        out.write(1); // A
        out.write(0);
        out.write(1); // IN
        return out.toByteArray();
    }

    static byte[] dnsPacket(String appIp, String name) {
        return ipv4Udp(appIp, "8.8.8.8", 41234, 53, dnsQuery(name));
    }

    private static void putIp4(byte[] b, int off, String ip) {
        String[] p = ip.split("\\.");
        for (int i = 0; i < 4; i++) b[off + i] = (byte) Integer.parseInt(p[i]);
    }

    private static void putIp6(byte[] b, int off, String ip) {
        String[] groups = ip.split(":", -1);
        if (groups.length != 8) throw new IllegalArgumentException("write IPv6 in full form: " + ip);
        int i = 0;
        for (String g : groups) {
            int v = Integer.parseInt(g, 16);
            b[off + i++] = (byte) (v >> 8);
            b[off + i++] = (byte) v;
        }
    }

    /** An InputStream that hands out one packet per read, the way a tun device does. */
    static class PacketStream extends java.io.InputStream {
        private final byte[][] packets;
        private int index = 0;

        PacketStream(byte[]... packets) { this.packets = packets; }

        @Override public int read() throws IOException {
            throw new IOException("not supported");
        }

        @Override public int read(byte[] b) throws IOException { return read(b, 0, b.length); }

        @Override public int read(byte[] b, int off, int len) throws IOException {
            if (index >= packets.length) return -1;
            byte[] p = packets[index++];
            int n = Math.min(len, p.length);
            System.arraycopy(p, 0, b, off, n);
            return n;
        }
    }
}
