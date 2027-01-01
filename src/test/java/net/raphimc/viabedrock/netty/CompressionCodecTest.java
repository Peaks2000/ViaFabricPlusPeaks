/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2027 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.netty;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PacketCompressionAlgorithm;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CompressionCodecTest {

    @Test
    void zeroDisablesCompressionForBothAlgorithms() {
        final byte[] payload = new byte[256];
        for (final var algorithm : new PacketCompressionAlgorithm[]{PacketCompressionAlgorithm.ZLib, PacketCompressionAlgorithm.Snappy}) {
            assertOutboundBatch(payload, algorithm, 0, PacketCompressionAlgorithm.None);
            assertOutboundBatch(payload, algorithm, payload.length + 1, PacketCompressionAlgorithm.None);
            assertOutboundBatch(payload, algorithm, payload.length, algorithm);
        }
    }

    private static void assertOutboundBatch(final byte[] payload, final PacketCompressionAlgorithm algorithm,
                                            final int threshold, final PacketCompressionAlgorithm expectedHeader) {
        final var channel = new EmbeddedChannel(new CompressionCodec(algorithm, threshold));
        try {
            assertTrue(channel.writeOutbound(Unpooled.wrappedBuffer(payload)));
            final ByteBuf encoded = channel.readOutbound();
            try {
                assertEquals(expectedHeader.getValue() & 0xff, encoded.getUnsignedByte(encoded.readerIndex()));
                assertTrue(channel.writeInbound(encoded.retainedDuplicate()));
                final ByteBuf decoded = channel.readInbound();
                try {
                    assertArrayEquals(payload, ByteBufUtil.getBytes(decoded));
                } finally {
                    decoded.release();
                }
            } finally {
                encoded.release();
            }
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
