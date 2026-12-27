package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PacketParserTest {

    @Test public void readsIpv4TcpDestination() {
        PacketInfo p = PacketParser.parse(Packets.ipv4Tcp("192.168.1.7", "157.240.1.35", 45123, 443), 44);
        assertNotNull(p);
        assertEquals(4, p.version);
        assertEquals(6, p.protocol);
        assertEquals("192.168.1.7", p.srcIp);
        assertEquals("157.240.1.35", p.dstIp);
        assertEquals(45123, p.srcPort);
        assertEquals(443, p.dstPort);
        assertNull(p.dnsName);
        assertTrue(p.toString().contains("TCP"));
    }

    @Test public void readsTheNameInsideADnsQuestion() {
        byte[] packet = Packets.dnsPacket("192.168.1.7", "graph.instagram.com");
        PacketInfo p = PacketParser.parse(packet, packet.length);
        assertNotNull(p);
        assertEquals(17, p.protocol);
        assertEquals(53, p.dstPort);
        assertTrue(p.isDns());
        assertEquals("graph.instagram.com", p.dnsName);
    }

    @Test public void readsIpv6() {
        byte[] packet = Packets.ipv6Udp("fd00:1:fd00:1:fd00:1:fd00:1", "2a00:1450:4009:81f:0:0:0:200e", 5000, 443, null);
        PacketInfo p = PacketParser.parse(packet, packet.length);
        assertNotNull(p);
        assertEquals(6, p.version);
        assertEquals(443, p.dstPort);
        assertEquals("2a00:1450:4009:81f:0:0:0:200e", p.dstIp);
    }

    @Test public void garbageNeverThrows() {
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < 20000; i++) {
            byte[] b = new byte[r.nextInt(80)];
            r.nextBytes(b);
            PacketParser.parse(b, b.length);
        }
        assertNull(PacketParser.parse(new byte[0], 0));
        assertNull(PacketParser.parse(null, 0));
        assertNull(PacketParser.parse(new byte[]{0x45}, 1));
    }

    @Test public void truncatedDnsNameDoesNotOverrun() {
        byte[] packet = Packets.dnsPacket("10.0.0.2", "example.com");
        byte[] cut = new byte[packet.length - 6];
        System.arraycopy(packet, 0, cut, 0, cut.length);
        PacketInfo p = PacketParser.parse(cut, cut.length);
        assertNotNull(p);
    }

    @Test public void compressionPointerStopsCleanly() {
        byte[] dns = new byte[20];
        dns[5] = 1;
        dns[12] = (byte) 0xC0;
        dns[13] = 0x0C;
        byte[] packet = Packets.ipv4Udp("10.0.0.2", "1.1.1.1", 5000, 53, dns);
        PacketInfo p = PacketParser.parse(packet, packet.length);
        assertNotNull(p);
        assertNull(p.dnsName);
    }
}
