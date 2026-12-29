/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.util.bedrock;

import com.google.gson.JsonParser;
import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockJoinProgress;
import dev.kastle.netty.channel.nethernet.NetherNetClientChannel;
import dev.kastle.netty.channel.nethernet.NetherNetConstants;
import dev.kastle.netty.channel.nethernet.signaling.NetherNetClientSignaling;
import dev.kastle.webrtc.PeerConnectionFactory;
import dev.kastle.webrtc.RTCIceGatheringState;
import dev.kastle.webrtc.RTCStatsType;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import javax.net.ssl.SSLException;

/** The dedicated-server HTTP handshake carries a complete, non-trickled WebRTC offer. */
public final class BedrockHttpSignaling implements NetherNetClientSignaling {

    public static final String HIVE_ALTERNATE = "hivebedrock.network:19132";
    private static final int DEFAULT_DEDICATED_PORT = 19132;
    private static final int MAX_SERVER_INFO_BYTES = 16_384;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final URI endpoint;
    private final BedrockNetherNetIdentity identity;
    private final String networkId = Long.toUnsignedString(UUID.randomUUID().getLeastSignificantBits());
    private volatile SignalHandler handler;
    private volatile boolean closed;
    private HttpChannel channel;
    private long connectionId;
    private boolean offerPending;

    public BedrockHttpSignaling(final URI endpoint, final BedrockNetherNetIdentity identity) {
        this.endpoint = endpoint;
        this.identity = identity;
    }

    public static URI probe(final InetSocketAddress address) {
        return probe(address, null, -1);
    }

    static boolean useRakNet(final InetSocketAddress address, final BedrockTransport transport) {
        if (transport != BedrockTransport.AUTO) return transport == BedrockTransport.RAKNET;
        // Galaxite advertises HTTP but closes both data channels before NetworkSettings.
        // Its RakNet listener responds to the current protocol despite the stale pong.
        final String host = address.getHostString();
        return address.getPort() == DEFAULT_DEDICATED_PORT
            && ("play.galaxite.net".equalsIgnoreCase(host) || "play.galaxite.net.".equalsIgnoreCase(host));
    }

    public static URI serverEndpoint(final InetSocketAddress address, final BedrockTransport transport) throws ConnectException {
        if (useRakNet(address, transport)) return null;
        final URI endpoint = probe(address);
        if (endpoint == null && transport == BedrockTransport.NETHERNET) {
            throw new ConnectException("NetherNet is unavailable. Try Auto-detect in Bedrock settings.");
        }
        return endpoint;
    }

    public static NetherNetInetSocketAddress resolveLanAddress(final NetherNetInetSocketAddress discoveryAddress,
                                                               final int protocol) {
        final String advertisedServerName = discoveryAddress.advertisedServerName();
        if (advertisedServerName == null || advertisedServerName.isBlank()
            || !BedrockProtocolCompatibility.isSupported(protocol)) {
            return discoveryAddress;
        }

        // Revision 7 advertisements do not include the dedicated server's TCP port.
        final InetSocketAddress address = new InetSocketAddress(discoveryAddress.getAddress(), DEFAULT_DEDICATED_PORT);
        final URI endpoint = probe(address, advertisedServerName, protocol);
        return endpoint != null ? new NetherNetInetSocketAddress(address, endpoint) : discoveryAddress;
    }

    private static URI probe(final InetSocketAddress address, final String advertisedServerName, final int protocol) {
        final String host = address.getHostString();
        final String authority = (host.contains(":") ? "[" + host + "]" : host) + ":" + address.getPort();
        final URI secure = URI.create("https://" + authority + "/v1/join");
        try {
            return accepts(secure, advertisedServerName, protocol) ? secure : null;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception failure) {
            if (allowsPlainProbe(failure, advertisedServerName != null)) {
                final URI plain = URI.create("http://" + authority + "/v1/join");
                try {
                    return accepts(plain, advertisedServerName, protocol) ? plain : null;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private static boolean allowsPlainProbe(final Throwable failure, final boolean advertisedLan) {
        Throwable cause = failure;
        while (cause.getCause() != null && !(cause instanceof SSLException) && !(cause instanceof ConnectException)) {
            cause = cause.getCause();
        }
        // Plain dedicated servers can reset a TLS attempt before an SSL session is created.
        return cause instanceof SSLException || (advertisedLan && cause instanceof ConnectException);
    }

    private static boolean accepts(final URI uri, final String advertisedServerName, final int protocol) throws Exception {
        final HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2))
            .header("Accept", "application/json").GET().build();
        // GET /v1/join advertises NetherNet independently of the game version. Legacy RakNet
        // listeners may still answer a handshake even when they cannot accept current clients.
        final HttpResponse<String> response = HTTP.send(request,
            HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofString(), MAX_SERVER_INFO_BYTES));
        if (response.statusCode() / 100 != 2) return false;
        return advertisedServerName == null || matchesAdvertisement(response.body(), advertisedServerName, protocol);
    }

    static boolean matchesAdvertisement(final String body, final String advertisedServerName, final int protocol) {
        try {
            final var metadata = JsonParser.parseString(body).getAsJsonObject();
            final var name = metadata.getAsJsonPrimitive("name");
            final var serverProtocol = metadata.getAsJsonPrimitive("protocol");
            return name != null && name.isString() && advertisedServerName.equals(name.getAsString())
                && serverProtocol != null && serverProtocol.isNumber() && serverProtocol.getAsBigDecimal().intValueExact() == protocol;
        } catch (final RuntimeException invalidMetadata) {
            return false;
        }
    }

    public NetherNetClientChannel newChannel() {
        this.channel = new HttpChannel(new PeerConnectionFactory(), this);
        this.channel.setTargetNetworkId("0");
        return this.channel;
    }

    @Override
    public CompletableFuture<List<IceServerInfo>> connect(final SocketAddress address) {
        return CompletableFuture.completedFuture(List.of());
    }

    @Override
    public void sendSignal(final String targetNetworkId, final String signal) {
        if (this.closed || !signal.startsWith("CONNECTREQUEST ") || this.offerPending) {
            return;
        }
        this.connectionId = Long.parseUnsignedLong(signal.split(" ", 3)[1]);
        this.offerPending = true;
        this.channel.eventLoop().execute(this::sendGatheredOffer);
    }

    private void sendGatheredOffer() {
        if (this.closed || !this.channel.isOpen()) {
            return;
        }
        final String offer = this.channel.gatheredOffer();
        if (offer == null) {
            this.channel.eventLoop().schedule(this::sendGatheredOffer, 50, TimeUnit.MILLISECONDS);
            return;
        }
        final URI join = URI.create(this.endpoint.toString() + "/" + this.networkId);
        final HttpRequest request = HttpRequest.newBuilder(join).timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/sdp").header("Accept", "application/sdp")
            .POST(HttpRequest.BodyPublishers.ofString(this.identity.augmentOffer(offer))).build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, failure) ->
            this.channel.eventLoop().execute(() -> {
                if (this.closed) {
                    return;
                }
                if (failure != null || response.statusCode() / 100 != 2 || !response.body().startsWith("v=")) {
                    final String reason = failure != null ? "NetherNet HTTP signaling failed: " + failure.getClass().getSimpleName()
                        : "NetherNet HTTP signaling returned HTTP " + response.statusCode() + " without a usable SDP answer";
                    this.channel.failHandshake(signalingFailure(this.endpoint, response == null ? 0 : response.statusCode(), reason));
                } else if (this.handler != null) {
                    this.handler.onSignal(NetherNetConstants.buildSignalConnectResponse(this.connectionId, response.body()));
                }
            }));
    }

    static ConnectException signalingFailure(final URI endpoint, final int status, final String reason) {
        if (status == 400 && "https".equalsIgnoreCase(endpoint.getScheme()) && endpoint.getPort() == DEFAULT_DEDICATED_PORT
            && "nethernet.playhive.com".equalsIgnoreCase(endpoint.getHost())) {
            return new HiveOfferRejected(reason + ". Try " + HIVE_ALTERNATE + " with Auto-detect or RakNet.");
        }
        return new ConnectException(reason);
    }

    public static boolean offerHiveAlternate(final Throwable failure, final String host, final int port, final BedrockTransport transport) {
        return (failure instanceof HiveOfferRejected || failure.getCause() instanceof HiveOfferRejected)
            && transport == BedrockTransport.AUTO && port == DEFAULT_DEDICATED_PORT
            && "nethernet.playhive.com".equalsIgnoreCase(host);
    }

    private static final class HiveOfferRejected extends ConnectException {
        private HiveOfferRejected(final String reason) {
            super(reason);
        }
    }

    @Override
    public void setNotFoundHandler(final NotFoundHandler handler) {
    }

    @Override
    public void setSignalHandler(final long connectionId, final SignalHandler handler) {
        this.handler = handler;
    }

    @Override
    public void removeSignalHandler(final long connectionId) {
        this.handler = null;
    }

    @Override
    public String getLocalNetworkId() {
        return this.networkId;
    }

    @Override
    public void close() {
        this.closed = true;
        this.handler = null;
    }

    private static final class HttpChannel extends NetherNetClientChannel implements BedrockJoinProgress.TransferStats {
        private ChannelPromise pendingConnect;

        HttpChannel(final PeerConnectionFactory factory, final NetherNetClientSignaling signaling) {
            super(factory, signaling);
            // Closing the channel alone reports a blank ClosedChannelException to the join screen.
            pipeline().addLast(new ChannelOutboundHandlerAdapter() {
                @Override
                public void connect(final ChannelHandlerContext ctx, final SocketAddress remote, final SocketAddress local,
                                    final ChannelPromise promise) {
                    pendingConnect = promise;
                    promise.addListener(_ -> pendingConnect = null);
                    ctx.pipeline().remove(this);
                    ctx.connect(remote, local, promise);
                }
            });
        }

        void failHandshake(final ConnectException reason) {
            if (this.pendingConnect != null) this.pendingConnect.tryFailure(reason);
            close();
        }

        @Override
        public void sampleReceivedBytes(final LongConsumer result) {
            if (this.peerConnection == null || !isActive()) return;
            this.peerConnection.getStats(report -> {
                long total = 0;
                for (final var stat : report.getStats().values()) {
                    if (stat.getType() == RTCStatsType.TRANSPORT
                        && stat.getAttributes().get("bytesReceived") instanceof Number received) {
                        total += received.longValue();
                    }
                }
                result.accept(total);
            });
        }

        String gatheredOffer() {
            return this.peerConnection != null && this.peerConnection.getIceGatheringState() == RTCIceGatheringState.COMPLETE
                ? this.peerConnection.getLocalDescription().sdp : null;
        }
    }
}
