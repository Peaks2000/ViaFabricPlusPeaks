/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.io.IOException;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;

/** A status check never opens a game session or waits for a Java status packet. */
public final class BedrockServerStatus {
    private BedrockServerStatus() {
    }

    public static void ping(final ServerData data, final InetSocketAddress address, final BedrockTransport transport) throws IOException {
        if (address.isUnresolved() || address.getAddress().isMulticastAddress() || address.getAddress().isAnyLocalAddress()) {
            throw new ConnectException("Expected a single Bedrock server");
        }
        long start = System.nanoTime();
        final BedrockWorld world = transport == BedrockTransport.NETHERNET ? null : rakNetStatus(address);
        if (world == null) {
            if (transport == BedrockTransport.RAKNET) throw new ConnectException("No Bedrock pong");
            start = System.nanoTime();
            // Dedicated hosts can return an empty response. Check only endpoint
            // availability, without running the login transport negotiation.
            BedrockHttpSignaling.serverEndpoint(address, BedrockTransport.NETHERNET);
            data.version = Component.literal("Bedrock");
            data.motd = Component.literal("Bedrock (NetherNet)");
            data.players = null;
            data.status = CommonComponents.EMPTY;
            data.playerList = List.of();
        } else {
            data.version = Component.literal("Bedrock " + world.version());
            final String subtitle = world.name().equals(world.owner()) ? "" : "\n§r" + world.name();
            data.motd = Component.literal(world.owner() + subtitle);
            data.players = new ServerStatus.Players(world.maxPlayerCount(), world.playerCount(), List.of());
            data.status = ServerStatusPinger.formatPlayerCount(world.playerCount(), world.maxPlayerCount());
            data.playerList = List.of(data.version, Component.literal("Protocol: " + world.protocolVersion()), Component.literal(world.gameMode()));
        }
        data.ping = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        data.protocol = SharedConstants.getProtocolVersion();
    }

    static BedrockWorld rakNetStatus(final InetSocketAddress address) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(false);
            socket.connect(address);
            socket.setSoTimeout(750);
            final byte[] ping = BedrockWorldDiscovery.rakNetPing();
            socket.send(new DatagramPacket(ping, ping.length));
            final DatagramPacket response = new DatagramPacket(new byte[2048], 2048);
            socket.receive(response);
            return BedrockWorldDiscovery.parseRakNetAdvertisement(response.getData(), response.getLength(), address);
        } catch (IOException | IllegalArgumentException ignored) {
            return null;
        }
    }
}
