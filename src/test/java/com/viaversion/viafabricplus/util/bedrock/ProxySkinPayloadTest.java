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

import io.netty.buffer.Unpooled;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.raphimc.viabedrock.protocol.types.primitive.ImageType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ProxySkinPayloadTest {
    private static final UUID PLAYER = UUID.randomUUID();

    @Test
    void restoresClassicPixelsCapeAndArmSize() {
        final var skin = new ProxySkinPayload.Assembler().accept(part(PLAYER, body("", false), 0));
        assertNotNull(skin);
        assertEquals(PLAYER, skin.player());
        assertEquals("slim", skin.skin().armSize());
        assertEquals(0xFF11CCEE, skin.skin().skinData().getRGB(1, 2));
        assertEquals(0xFF332211, skin.skin().capeData().getRGB(0, 0));
        assertFalse(skin.skin().persona());
        assertTrue(skin.skin().animations().isEmpty());
    }

    @Test
    void assemblesLargeGeometryAndAnimatedLayersOnlyAfterTheLastPart() {
        final String geometry = "雪".repeat(240000);
        final var body = body(geometry, true);
        final var stream = new ProxySkinPayload.Assembler();
        assertNull(stream.accept(part(PLAYER, body, 0)));
        final var result = stream.accept(part(PLAYER, body, ProxySkinPayload.CHUNK));
        assertNotNull(result);
        assertEquals(geometry, result.skin().geometryData());
        assertTrue(result.skin().persona());
        final var strip = result.skin().animations().getFirst();
        assertEquals(1, strip.type());
        assertEquals(2F, strip.frames());
        assertEquals(0xFF11CCEE, strip.image().getRGB(1, 2));
    }

    @Test
    void partialSkinsCannotCrossPlayersOrConnectionsAndNewUpdatesReplaceThem() {
        final var body = body("a".repeat(700000), true);
        final var stream = new ProxySkinPayload.Assembler();
        assertNull(stream.accept(part(PLAYER, body, 0)));
        assertNull(new ProxySkinPayload.Assembler().accept(part(PLAYER, body, ProxySkinPayload.CHUNK)));
        assertNull(stream.accept(part(UUID.randomUUID(), body, ProxySkinPayload.CHUNK)));
        assertNull(stream.accept(part(PLAYER, body, ProxySkinPayload.CHUNK)));
        assertNull(stream.accept(part(PLAYER, body, 0)));
        assertNotNull(stream.accept(part(PLAYER, body("", false), 0)));
        assertNull(stream.accept(part(PLAYER, body, ProxySkinPayload.CHUNK)));
    }

    @Test
    void ignoresTruncatedOversizedAndTrailingDataWithoutPoisoningTheNextSkin() {
        final var stream = new ProxySkinPayload.Assembler();
        final byte[] valid = part(PLAYER, body("", false), 0);
        assertNull(stream.accept(new byte[8]));
        assertNull(stream.accept(ByteBuffer.wrap(valid.clone()).putInt(16, Integer.MAX_VALUE).array()));
        assertNull(stream.accept(ByteBuffer.wrap(valid.clone()).putInt(20, -1).array()));
        assertNull(stream.accept(ByteBuffer.wrap(valid.clone()).putInt(27, Integer.MAX_VALUE).array()));
        assertNull(stream.accept(part(PLAYER, new byte[8], 0)));
        final var trailing = java.util.Arrays.copyOf(valid, valid.length + 1);
        assertNull(stream.accept(ByteBuffer.wrap(trailing).putInt(16, trailing.length - 24).array()));
        assertNotNull(stream.accept(valid));
    }

    private static byte[] part(UUID id, byte[] data, int start) {
        int n = Math.min(data.length - start, ProxySkinPayload.CHUNK);
        return ByteBuffer.allocate(24 + n).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits())
            .putInt(data.length).putInt(start).put(data, start, n).array();
    }

    private static byte[] body(String geometry, boolean persona) {
        final var buffer = Unpooled.buffer();
        try {
            buffer.writeBoolean(true).writeBoolean(persona).writeBoolean(false);
            final byte[] bytes = geometry.getBytes(StandardCharsets.UTF_8);
            buffer.writeInt(0).writeInt(bytes.length).writeBytes(bytes);
            final var image = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            final var codec = new ImageType(2048);
            image.setRGB(1, 2, 0xFF11CCEE);
            codec.write(buffer, image);
            image.setRGB(0, 0, 0xFF332211);
            codec.write(buffer, image);
            buffer.writeByte(persona ? 1 : 0);
            if (persona) {
                buffer.writeInt(1).writeFloat(2F).writeInt(0);
                codec.write(buffer, image);
            }
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
