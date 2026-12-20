/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.packet;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class EndCreditsTest {

    private final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
        new Class<?>[]{UserConnection.class}, (proxy, method, args) -> null);
    private final ClientPlayerEntity player = new ClientPlayerEntity(user, 300L, UUID.randomUUID(),
        new PlayerAbilities(1L, (byte) 0, (byte) 0, Map.of()));

    private PacketWrapperImpl credits(Dimension dimension, int state) {
        // Runtime ID 300 is an unsigned varlong. The state uses ZigZag encoding.
        final var input = Unpooled.buffer().writeByte(0xAC).writeByte(0x02).writeByte(state);
        try {
            final var packet = new PacketWrapperImpl(ClientboundPackets26_4.GAME_EVENT, input, user);
            ClientPlayerPackets.handleCredits(packet, player, dimension);
            assertFalse(input.isReadable());
            return packet;
        } finally {
            input.release();
        }
    }

    private PacketWrapperImpl respawn() {
        final var packet = new PacketWrapperImpl(ServerboundBedrockPackets.RESPAWN, null, user);
        ClientPlayerPackets.handleRespawnCommand(packet, player);
        return packet;
    }

    @Test
    void opensWinScreenAndAcknowledgesItOnceWithoutSendingADeathRespawn() throws Exception {
        final var start = credits(Dimension.END, 0);
        assertFalse(start.isCancelled());
        assertEquals(4, start.get(Types.UNSIGNED_BYTE, 0).intValue());
        assertEquals(1F, start.get(Types.FLOAT, 0));
        assertTrue(credits(Dimension.END, 0).isCancelled());

        final var bytes = Unpooled.buffer();
        try {
            respawn().writeToBuffer(bytes);
            assertEquals(ServerboundBedrockPackets.SHOW_CREDITS.getId(), Types.VAR_INT.readPrimitive(bytes));
            assertEquals(0xAC, bytes.readUnsignedByte());
            assertEquals(0x02, bytes.readUnsignedByte());
            assertEquals(0x02, bytes.readUnsignedByte());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
        assertTrue(respawn().isCancelled());
        assertTrue(credits(Dimension.END, 0).isCancelled());
    }

    @Test
    void ignoresUnexpectedStartsAndPreservesDeathRespawn() {
        assertTrue(credits(Dimension.OVERWORLD, 0).isCancelled());
        assertTrue(credits(Dimension.NETHER, 0).isCancelled());
        assertTrue(credits(Dimension.END, 2).isCancelled());
        assertTrue(credits(Dimension.END, 4).isCancelled());
        player.setHealth(0F);
        assertTrue(credits(Dimension.END, 0).isCancelled());
        final var packet = respawn();
        assertFalse(packet.isCancelled());
        assertEquals(ServerboundBedrockPackets.RESPAWN, packet.getPacketType());
        assertTrue(respawn().isCancelled());
    }
}
