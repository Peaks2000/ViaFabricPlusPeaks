/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.api.model.entity;

import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.GameMode;
import net.raphimc.viabedrock.protocol.data.generated.java.Attributes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class InteractionRangeTest {

    @Test
    void onlyCreativeExtendsEntityTargetingAndSwitchingBackRestoresIt() throws Exception {
        checkRanges(GameMode.SURVIVAL, 3D);
        checkRanges(GameMode.CREATIVE, 5D);
        checkRanges(GameMode.SURVIVAL, 3D);
        checkRanges(GameMode.ADVENTURE, 3D);
        checkRanges(GameMode.SPECTATOR, 3D);
    }

    private static void checkRanges(GameMode mode, double entityRange) throws Exception {
        final var packet = new PacketWrapperImpl(ClientboundPackets26_4.UPDATE_ATTRIBUTES, null, null);
        ClientPlayerEntity.writeInteractionRanges(packet, 300, mode, Map.of(
            Attributes.BLOCK_INTERACTION_RANGE, 17, Attributes.ENTITY_INTERACTION_RANGE, 27));
        final var bytes = Unpooled.buffer();
        try {
            packet.writeToBuffer(bytes);
            assertEquals(ClientboundPackets26_4.UPDATE_ATTRIBUTES.getId(), Types.VAR_INT.readPrimitive(bytes));
            assertEquals(300, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(2, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(17, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(5D, bytes.readDouble());
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(27, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(entityRange, bytes.readDouble());
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }
}
