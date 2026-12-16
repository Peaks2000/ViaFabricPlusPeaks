/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockJoinProgress;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.timeout.ReadTimeoutHandler;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedrockJoinProgressTest {
    private static final class StatsChannel extends EmbeddedChannel implements BedrockJoinProgress.TransferStats {
        private long bytes;
        private int samples;

        @Override
        public void sampleReceivedBytes(final LongConsumer result) {
            samples++;
            result.accept(bytes);
        }

        void advance(final long received) {
            bytes += received;
            advanceTimeBy(2, TimeUnit.SECONDS);
            runScheduledPendingTasks();
            runPendingTasks();
        }

        void receive(final ClientboundBedrockPackets packet) {
            final ByteBuf buffer = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(buffer, packet.getId());
            assertTrue(writeInbound(buffer));
            assertSame(buffer, readInbound());
            buffer.release();
            runPendingTasks();
        }
    }

    @Test
    void largeStartGameKeepsItsExistingTimeoutOnlyWhileDataArrives() {
        final var channel = new StatsChannel();
        final int[] resets = {0};
        final var timeout = new ReadTimeoutHandler(30) {
            @Override
            public void resetReadTimeout() {
                resets[0]++;
                super.resetReadTimeout();
            }
        };
        try {
            channel.freezeTime();
            channel.pipeline().addLast(timeout, new BedrockJoinProgress());
            channel.receive(ClientboundBedrockPackets.RESOURCE_PACK_STACK);
            for (int i = 0; i < 20; i++) channel.advance(32_768);
            assertEquals(20, resets[0]);
            for (int i = 0; i < 5; i++) channel.advance(64);
            channel.advance(0);
            assertEquals(20, resets[0]);
            channel.receive(ClientboundBedrockPackets.START_GAME);
            final int samples = channel.samples;
            channel.advance(262_144);
            assertEquals(samples, channel.samples);
            assertSame(timeout, channel.pipeline().get(ReadTimeoutHandler.class));
            assertEquals(30_000, timeout.getReaderIdleTimeInMillis());
        } finally {
            channel.finishAndReleaseAll();
        }
    }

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
