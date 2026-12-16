/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockJoinProgress;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedrockJoinProgressTest {
    @Test
    void passesUnchangedPacketsAndStopsAtWorldStart() {
        final var progress = new BedrockJoinProgress();
        final var channel = new EmbeddedChannel(progress);
        try {
            final ByteBuf response = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(response, ServerboundBedrockPackets.RESOURCE_PACK_CLIENT_RESPONSE.getId());
            response.writeByte(3);
            assertTrue(channel.writeOutbound(response));
            assertSame(response, channel.readOutbound());
            assertEquals(0, response.readerIndex());
            assertEquals(3, response.getUnsignedByte(response.writerIndex() - 1));
            response.release();

            for (final var type : new ClientboundBedrockPackets[]{ClientboundBedrockPackets.RESOURCE_PACK_STACK, ClientboundBedrockPackets.START_GAME}) {
                final ByteBuf packet = Unpooled.buffer();
                Types.VAR_INT.writePrimitive(packet, type.getId());
                assertTrue(channel.writeInbound(packet));
                assertSame(packet, channel.readInbound());
                assertEquals(0, packet.readerIndex());
                packet.release();
            }
            assertNull(channel.pipeline().context(progress));
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
