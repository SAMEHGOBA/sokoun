package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** The tunnel reads every packet, learns from it, and sends nothing back. */
public class TunnelPumpTest {

    @Test public void everyPacketThatEntersIsReadAndDropped() throws Exception {
        byte[] tcp = Packets.ipv4Tcp("192.168.1.7", "31.13.64.35", 50123, 443);
        byte[] dns = Packets.dnsPacket("192.168.1.7", "api.tiktok.com");
        byte[] v6 = Packets.ipv6Udp("fd00:0:0:0:0:0:0:2", "2a00:1450:0:0:0:0:0:1", 6000, 443, null);

        Packets.PacketStream in = new Packets.PacketStream(tcp, dns, v6);
        final List<PacketInfo> seen = new ArrayList<>();
        byte[] buffer = new byte[32768];

        for (int i = 0; i < 3; i++) {
            assertTrue(TunnelPump.pumpOnce(in, buffer, new TunnelPump.Sink() {
                @Override public void onPacket(PacketInfo info) { seen.add(info); }
            }));
        }
        assertFalse("tunnel is closed after the last packet", TunnelPump.pumpOnce(in, buffer, null));

        assertEquals(3, seen.size());
        assertEquals("31.13.64.35", seen.get(0).dstIp);
        assertEquals("api.tiktok.com", seen.get(1).dnsName);
        assertEquals(6, seen.get(2).version);
    }

    @Test public void aPacketItCannotReadIsStillConsumed() throws Exception {
        Packets.PacketStream in = new Packets.PacketStream(new byte[]{1, 2, 3});
        byte[] buffer = new byte[32768];
        final int[] count = {0};
        assertTrue(TunnelPump.pumpOnce(in, buffer, new TunnelPump.Sink() {
            @Override public void onPacket(PacketInfo info) { count[0]++; }
        }));
        assertEquals(0, count[0]);
    }
}
