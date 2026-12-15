/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BedrockHttpSignalingTest {
    private static final byte[] COOKIE_REPLY = HexFormat.of().parseHex(
        "0600ffff00fefefefefdfdfdfd123456780000000000000001010000000004b0");

    @Test
    void requiresExplicitOlderProtocol() {
        assertTrue(BedrockHttpSignaling.advertisesOlderProtocol("{\"protocol\":944}"));
        for (String value : new String[]{"2259", "2260", "null", "-1", "0", "944.2", "\"944\"", "true"}) {
            assertFalse(BedrockHttpSignaling.advertisesOlderProtocol("{\"protocol\":" + value + "}"));
        }
        assertFalse(BedrockHttpSignaling.advertisesOlderProtocol("invalid"));
    }

    @Test
    void validatesRakNetReplyIncludingMagicCookieAndMtu() {
        assertTrue(BedrockRakNetProbe.validReply(ByteBuffer.wrap(COOKIE_REPLY)));
        assertTrue(BedrockRakNetProbe.validReply(ByteBuffer.wrap(HexFormat.of().parseHex(
            "0600ffff00fefefefefdfdfdfd1234567800000000000000010004b0"))));
        for (int index : new int[]{0, 1, 25, 30}) {
            final byte[] damaged = COOKIE_REPLY.clone();
            damaged[index] = 0;
            if (index == 1) damaged[index] = 1;
            assertFalse(BedrockRakNetProbe.validReply(ByteBuffer.wrap(damaged)));
        }
        assertFalse(BedrockRakNetProbe.validReply(ByteBuffer.wrap(COOKIE_REPLY, 0, 27)));
    }

    @Test
    void probesDedicatedServerAndLeavesUnsupportedServersOnTheirExistingTransport() throws Exception {
        final AtomicInteger status = new AtomicInteger(200);
        final AtomicReference<String> body = new AtomicReference<>("");
        try (ServerSocket server = new ServerSocket(0, 4, java.net.InetAddress.getLoopbackAddress())) {
            final Thread responder = Thread.ofPlatform().daemon().start(() -> {
                while (!server.isClosed()) {
                    try (Socket socket = server.accept()) {
                        socket.setSoTimeout(2_000);
                        final var input = socket.getInputStream();
                        if (input.read() == 'G') {
                            int state = 0;
                            final byte[] ending = {'\r', '\n', '\r', '\n'};
                            while (state < ending.length) {
                                final int next = input.read();
                                if (next < 0) break;
                                state = next == ending[state] ? state + 1 : 0;
                            }
                        }
                        // A plaintext BDS endpoint answers the TLS probe with HTTP as well.
                        final String text = body.get();
                        socket.getOutputStream().write(("HTTP/1.1 " + status.get()
                            + " Test\r\nContent-Length: " + text.length() + "\r\nConnection: close\r\n\r\n" + text).getBytes(StandardCharsets.US_ASCII));
                    } catch (java.io.IOException ignored) {
                        // Closing the test listener interrupts accept.
                    }
                }
            });
            final InetSocketAddress address = new InetSocketAddress(server.getInetAddress(), server.getLocalPort());
            final java.net.URI endpoint = BedrockHttpSignaling.probe(address);
            assertNotNull(endpoint);
            assertEquals("http", endpoint.getScheme());
            assertEquals("/v1/join", endpoint.getPath());
            try (DatagramSocket udp = new DatagramSocket(address)) {
                udp.setSoTimeout(2000);
                final AtomicInteger probes = new AtomicInteger();
                Thread.ofPlatform().daemon().start(() -> {
                    while (!udp.isClosed()) {
                        try {
                            final DatagramPacket request = new DatagramPacket(new byte[1400], 1400);
                            udp.receive(request);
                            if (request.getData()[0] != 5 || request.getData()[17] != 11) continue;
                            probes.incrementAndGet();
                            udp.send(new DatagramPacket(COOKIE_REPLY, COOKIE_REPLY.length, request.getSocketAddress()));
                        } catch (java.io.IOException closed) {
                            return;
                        }
                    }
                });
                body.set("{\"protocol\":2259}");
                assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
                body.set("{\"protocol\":944}");
                assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.NETHERNET));
                assertNull(BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.RAKNET));
                assertNull(BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
                assertEquals(1, probes.get());
            }
            assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
            status.set(404);
            assertThrows(ConnectException.class, () -> BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.NETHERNET));
            assertNull(BedrockHttpSignaling.probe(address));
        }
    }
}
