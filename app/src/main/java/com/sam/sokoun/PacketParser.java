package com.sam.sokoun;

/**
 * Reads just enough of an IPv4/IPv6 packet to say who it was going to and
 * whether it was a DNS question. Never throws: a packet it cannot understand
 * comes back as null and is dropped all the same.
 */
public final class PacketParser {

    private PacketParser() {}

    public static PacketInfo parse(byte[] b, int len) {
        if (b == null || len < 1) return null;
        try {
            int version = (b[0] >> 4) & 0x0F;
            if (version == 4) return parse4(b, len);
            if (version == 6) return parse6(b, len);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static PacketInfo parse4(byte[] b, int len) {
        if (len < 20) return null;
        int ihl = (b[0] & 0x0F) * 4;
        if (ihl < 20 || ihl > len) return null;
        PacketInfo p = new PacketInfo();
        p.version = 4;
        p.protocol = b[9] & 0xFF;
        p.srcIp = ip4(b, 12);
        p.dstIp = ip4(b, 16);
        if ((p.protocol == 6 || p.protocol == 17) && len >= ihl + 4) {
            p.srcPort = u16(b, ihl);
            p.dstPort = u16(b, ihl + 2);
            if (p.protocol == 17 && (p.dstPort == 53 || p.srcPort == 53)) {
                p.dnsName = dnsQuestion(b, ihl + 8, len);
            }
        }
        return p;
    }

    private static PacketInfo parse6(byte[] b, int len) {
        if (len < 40) return null;
        int next = b[6] & 0xFF;
        PacketInfo p = new PacketInfo();
        p.version = 6;
        p.protocol = next;
        p.srcIp = ip6(b, 8);
        p.dstIp = ip6(b, 24);
        if ((next == 6 || next == 17) && len >= 44) {
            p.srcPort = u16(b, 40);
            p.dstPort = u16(b, 42);
            if (next == 17 && (p.dstPort == 53 || p.srcPort == 53)) {
                p.dnsName = dnsQuestion(b, 48, len);
            }
        }
        return p;
    }

    /** Reads the first question name of a DNS message. */
    static String dnsQuestion(byte[] b, int off, int len) {
        if (off < 0 || off + 12 > len) return null;
        int qdCount = u16(b, off + 4);
        if (qdCount < 1) return null;
        int i = off + 12;
        StringBuilder sb = new StringBuilder();
        int guard = 0;
        while (i < len && guard++ < 128) {
            int l = b[i] & 0xFF;
            if (l == 0) break;
            if ((l & 0xC0) == 0xC0) break; // pointer: nothing more we can read safely
            if (l > 63) break;
            i++;
            if (i + l > len) break;
            if (sb.length() > 0) sb.append('.');
            for (int k = 0; k < l; k++) {
                int ch = b[i + k] & 0xFF;
                sb.append(ch >= 32 && ch < 127 ? (char) ch : '?');
            }
            i += l;
            if (sb.length() > 200) break;
        }
        if (sb.length() == 0) return null;
        return sb.toString().toLowerCase(java.util.Locale.US);
    }

    private static int u16(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static String ip4(byte[] b, int off) {
        return (b[off] & 0xFF) + "." + (b[off + 1] & 0xFF) + "." + (b[off + 2] & 0xFF) + "." + (b[off + 3] & 0xFF);
    }

    private static String ip6(byte[] b, int off) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i += 2) {
            if (sb.length() > 0) sb.append(':');
            sb.append(Integer.toHexString(((b[off + i] & 0xFF) << 8) | (b[off + i + 1] & 0xFF)));
        }
        return sb.toString();
    }
}
