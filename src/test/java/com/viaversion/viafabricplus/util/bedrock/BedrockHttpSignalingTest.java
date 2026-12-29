/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.sun.net.httpserver.HttpServer;
import dev.kastle.netty.channel.nethernet.config.NetherChannelOption;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.nio.NioEventLoopGroup;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.raphimc.viabedrock.netty.nethernet.NetworkSettingsHandshake;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BedrockHttpSignalingTest {

    @Test
    void onlyAutomaticOffersCarryTheExactResolvedFallbackAddress() {
        final var address = new InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 24992);
        final var endpoint = URI.create("https://example.invalid:24992/v1/join");
        assertTrue(new NetherNetInetSocketAddress(address, endpoint, true).rakNetFallback() == address);
        assertNull(new NetherNetInetSocketAddress(address, endpoint).rakNetFallback());
        assertNull(new NetherNetInetSocketAddress(address).rakNetFallback());
    }

    @Test
    void offersRakNetOnlyForAnActualRejectedOfferOnTheRequestedEndpoint() {
        final URI endpoint = URI.create("https://example.invalid:24819/v1/join");
        final var rejection = BedrockHttpSignaling.signalingFailure(endpoint, 400, "Bad request");
        assertEquals("Bad request", rejection.getMessage());
        for (BedrockTransport transport : BedrockTransport.values()) {
            assertEquals(transport == BedrockTransport.AUTO,
                BedrockHttpSignaling.canOfferRakNet(rejection, endpoint.getHost(), endpoint.getPort(), transport));
        }
        assertTrue(BedrockHttpSignaling.canOfferRakNet(new RuntimeException(rejection), "EXAMPLE.INVALID", 24819, BedrockTransport.AUTO));
        assertFalse(BedrockHttpSignaling.canOfferRakNet(rejection, endpoint.getHost(), endpoint.getPort(), null));
        assertFalse(BedrockHttpSignaling.canOfferRakNet(rejection, "other.invalid", 24819, BedrockTransport.AUTO));
        assertFalse(BedrockHttpSignaling.canOfferRakNet(rejection, endpoint.getHost(), 19132, BedrockTransport.AUTO));
        assertFalse(BedrockHttpSignaling.canOfferRakNet(new ConnectException("HTTP 400"), endpoint.getHost(), 24819, BedrockTransport.AUTO));
        final var ipv6 = BedrockHttpSignaling.signalingFailure(URI.create("https://[2001:db8::1]:19132/v1/join"), 400, "Bad request");
        assertTrue(BedrockHttpSignaling.canOfferRakNet(ipv6, "2001:db8::1", 19132, BedrockTransport.AUTO));
        for (int status : new int[]{0, 200, 401, 403, 404, 429, 500}) {
            final var failure = BedrockHttpSignaling.signalingFailure(endpoint, status, "error");
            assertFalse(BedrockHttpSignaling.canOfferRakNet(failure, endpoint.getHost(), 24819, BedrockTransport.AUTO));
        }
    }

    @Test
    void autoPrefersNetherNetEvenWithStaleProtocolMetadata() throws Exception {
        final AtomicInteger status = new AtomicInteger(200);
        final AtomicReference<String> body = new AtomicReference<>("");
        try (ServerSocket server = new ServerSocket(0, 4, java.net.InetAddress.getLoopbackAddress())) {
            Thread.ofPlatform().daemon().start(() -> {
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
            final URI endpoint = BedrockHttpSignaling.probe(address);
            assertNotNull(endpoint);
            assertEquals("http", endpoint.getScheme());
            assertEquals("/v1/join", endpoint.getPath());
            try (DatagramSocket udp = new DatagramSocket(address)) {
                udp.setSoTimeout(150);
                body.set("{\"protocol\":2259}");
                assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
                body.set("{\"protocol\":944}");
                assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.NETHERNET));
                assertNull(BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.RAKNET));
                assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
                // Auto must not send a second handshake to the same host's RakNet listener.
                assertThrows(SocketTimeoutException.class, () -> udp.receive(new DatagramPacket(new byte[1500], 1500)));
            }
            status.set(204);
            body.set("");
            assertEquals(endpoint, BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
            status.set(404);
            assertThrows(ConnectException.class, () -> BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.NETHERNET));
            assertNull(BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.AUTO));
        }
    }

    @Test
    void rejectedOfferPreservesTheHttpErrorAndDoesNotRetry() throws Exception {
        final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final AtomicInteger offers = new AtomicInteger();
        server.createContext("/v1/join/", exchange -> {
            try (exchange) {
                exchange.getRequestBody().transferTo(OutputStream.nullOutputStream());
                offers.incrementAndGet();
                exchange.sendResponseHeaders(400, -1);
            }
        });
        server.start();
        final NioEventLoopGroup group = new NioEventLoopGroup(1);
        try {
            final URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/join");
            final var identity = BedrockNetherNetIdentity.createSelfSigned("TestPlayer");
            final var signaling = new BedrockHttpSignaling(endpoint, identity);
            final var connect = new Bootstrap().group(group)
                .channelFactory(signaling::newChannel)
                .handler(new NetworkSettingsHandshake())
                .option(NetherChannelOption.NETHER_CLIENT_MAX_HANDSHAKE_ATTEMPTS, 0)
                .connect(server.getAddress());
            assertTrue(connect.await(15, TimeUnit.SECONDS));
            final ConnectException failure = assertInstanceOf(ConnectException.class, connect.cause());
            assertTrue(failure.getMessage().contains("HTTP 400"));
            assertTrue(BedrockHttpSignaling.canOfferRakNet(failure, endpoint.getHost(), endpoint.getPort(), BedrockTransport.AUTO));
            assertTrue(connect.channel().closeFuture().await(5, TimeUnit.SECONDS));
            assertEquals(1, offers.get());
        } finally {
            server.stop(0);
            group.shutdownGracefully(0, 2, TimeUnit.SECONDS).syncUninterruptibly();
        }
    }
}
