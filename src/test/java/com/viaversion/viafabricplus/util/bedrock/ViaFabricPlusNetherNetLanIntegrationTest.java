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

import dev.kastle.netty.channel.nethernet.NetherNetChannelFactory;
import dev.kastle.netty.channel.nethernet.NetherNetClientChannel;
import dev.kastle.netty.channel.nethernet.config.NetherChannelOption;
import dev.kastle.webrtc.PeerConnectionFactory;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.ChannelFactory;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public final class ViaFabricPlusNetherNetLanIntegrationTest {

    @Test
    public void discoversConfiguredLanWorld() throws InterruptedException {
        final String host = System.getenv("VFP_LAN_TEST_HOST");
        assumeTrue(host != null && !host.isBlank());
        discover(host);
    }

    private static BedrockWorld discover(final String host) throws InterruptedException {
        return BedrockWorldDiscovery.discoverLanWorlds().stream().filter(world ->
            world.connection().discoveryAddress() != null
                && world.connection().discoveryAddress().getAddress().getHostAddress().equals(host)
                && BedrockProtocolCompatibility.isSupported(world.protocolVersion())
        ).findFirst().orElseThrow(() -> new AssertionError("No supported LAN advertisement for " + host));
    }

    @Test
    public void connectsToConfiguredLanWorld() throws InterruptedException {
        final String host = System.getenv("VFP_LAN_TEST_HOST");
        assumeTrue(host != null && !host.isBlank());

        // Follow Bedrock Friends. A dedicated host can advertise on UDP 7551 while
        // accepting the WebRTC handshake only through its verified HTTP join endpoint.
        final BedrockWorld world = discover(host);
        final var advertised = new NetherNetInetSocketAddress(world.connection().discoveryAddress(), world.owner());
        final var address = BedrockHttpSignaling.resolveLanAddress(advertised, world.protocolVersion());
        final var identity = BedrockNetherNetIdentity.createSelfSigned("LanIntegrationTest");
        final ChannelFactory<NetherNetClientChannel> factory;
        if (address.httpEndpoint() != null) {
            factory = new BedrockHttpSignaling(address.httpEndpoint(), identity)::newChannel;
        } else {
            final var discovery = NetherNetChannelFactory.client(new PeerConnectionFactory(),
                new BedrockNetherNetIdentitySignaling(new ViaFabricPlusNetherNetDiscoverySignaling(), identity));
            factory = () -> {
                final NetherNetClientChannel channel = discovery.newChannel();
                final var option = NetherChannelOption.NETHER_PORT_ALLOCATOR_CONFIG;
                channel.config().setOption(option, NetherNetPortAllocator.includeAllLocalAdapters(channel.config().getOption(option)));
                return channel;
            };
        }
        final NioEventLoopGroup eventLoopGroup = new NioEventLoopGroup(1);
        try {
            final Bootstrap bootstrap = new Bootstrap()
                .group(eventLoopGroup)
                .channelFactory(factory)
                .attr(BedrockNetherNetIdentity.CHANNEL_ATTRIBUTE, identity)
                .handler(new ChannelInboundHandlerAdapter())
                .option(NetherChannelOption.NETHER_CLIENT_HANDSHAKE_TIMEOUT_MS, 20_000)
                .option(NetherChannelOption.NETHER_CLIENT_MAX_HANDSHAKE_ATTEMPTS, 0);

            final ChannelFuture connectFuture = bootstrap.connect(new InetSocketAddress(address.getAddress(), address.getPort()));
            assertTrue(connectFuture.awaitUninterruptibly(25_000));
            assertTrue(connectFuture.isSuccess(), () -> "Connection failed: " + connectFuture.cause());
        } finally {
            eventLoopGroup.shutdownGracefully().syncUninterruptibly();
        }
    }

}
