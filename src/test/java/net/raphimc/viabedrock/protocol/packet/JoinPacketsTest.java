/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2027 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.packet;

import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class JoinPacketsTest {

    @Test
    void richPresenceConfigurationWithoutAnOverrideLeavesTheNextFieldAligned() {
        assertServerIdAfterPresence(false);
    }

    @Test
    void richPresenceConfigurationConsumesTheOptionalOverride() {
        assertServerIdAfterPresence(true);
    }

    private static void assertServerIdAfterPresence(final boolean hasOverride) {
        final var input = Unpooled.buffer();
        try {
            input.writeBoolean(true); // server join information
            input.writeBoolean(false); // gathering information
            input.writeBoolean(false); // store entry point
            input.writeBoolean(true); // presence configuration
            input.writeBoolean(hasOverride);
            if (hasOverride) {
                BedrockTypes.STRING.write(input, "presence");
            }
            input.writeBoolean(true); // managed chat configuration
            input.writeBoolean(true); // managed chat enabled
            BedrockTypes.STRING.write(input, "test-server");

            final var packet = new PacketWrapperImpl(0, input, null);
            JoinPackets.readServerConfiguration(packet);
            assertEquals("test-server", packet.read(BedrockTypes.STRING));
            assertFalse(input.isReadable());
        } finally {
            input.release();
        }
    }
}
