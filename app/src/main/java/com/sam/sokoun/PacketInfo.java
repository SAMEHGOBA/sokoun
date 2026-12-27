package com.sam.sokoun;

/** What the tunnel could learn about one packet before dropping it. */
public final class PacketInfo {
    public int version;      // 4 or 6
    public int protocol;     // 6 = TCP, 17 = UDP, anything else is "other"
    public String srcIp = "";
    public String dstIp = "";
    public int srcPort;
    public int dstPort;
    /** Question name when this packet was a DNS lookup. */
    public String dnsName;

    public boolean isDns() { return protocol == 17 && (dstPort == 53 || srcPort == 53); }

    public String protoName() {
        if (protocol == 6) return "TCP";
        if (protocol == 17) return "UDP";
        return "IP" + protocol;
    }

    @Override public String toString() {
        return protoName() + " " + srcIp + ":" + srcPort + " -> " + dstIp + ":" + dstPort
                + (dnsName != null ? " [" + dnsName + "]" : "");
    }
}
