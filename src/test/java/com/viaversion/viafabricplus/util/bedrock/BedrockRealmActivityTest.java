/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockRealmActivity;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.concurrent.TimeUnit;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BedrockRealmActivityTest {
    @Test
    void forwardsBuffersUnchangedAndStopsThirtySecondsAfterStartGame() {
        final var handler = new BedrockRealmActivity();
        final var channel = new EmbeddedChannel(handler);
        try {
            channel.freezeTime();
            channel.advanceTimeBy(45, TimeUnit.SECONDS);
            channel.runScheduledPendingTasks();
            assertNotNull(channel.pipeline().context(handler));

            final var start = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(start, ClientboundBedrockPackets.START_GAME.getId());
            assertTrue(channel.writeInbound(start));
            assertSame(start, channel.readInbound());
            assertEquals(0, start.readerIndex());
            start.release();

            final var input = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(input, ServerboundBedrockPackets.PLAYER_AUTH_INPUT.getId());
            assertTrue(channel.writeOutbound(input));
            assertSame(input, channel.readOutbound());
            assertEquals(0, input.readerIndex());
            input.release();
            for (int i = 0; i < 3; i++) {
                assertNotNull(channel.pipeline().context(handler));
                channel.advanceTimeBy(10, TimeUnit.SECONDS);
                channel.runScheduledPendingTasks();
            }
            assertNull(channel.pipeline().context(handler));
            assertEquals(-1, channel.runScheduledPendingTasks());
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
