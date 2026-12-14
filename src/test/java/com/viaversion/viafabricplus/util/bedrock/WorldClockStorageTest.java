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

import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.storage.WorldClockStorage;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

final class WorldClockStorageTest {

    @Test
    void resolvesTheNamedOverworldAndAppliesOnlyItsLaterUpdates() {
        final var clocks = new WorldClockStorage();
        final long overworldId = 1L << 35;
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 1);
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 2);
            writeClock(buffer, 1, "minecraft:custom_clock", 17, false);
            writeClock(buffer, overworldId, "minecraft:overworld", 6000, true);
            assertEquals(new WorldClockStorage.ClockState(6000, true), read(clocks, buffer));

            buffer.clear();
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 0);
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 1);
            writeState(buffer, 1, 12000, false);
            assertNull(read(clocks, buffer));

            buffer.clear();
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 0);
            BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 2);
            writeState(buffer, overworldId, 6200, false);
            writeState(buffer, 1, 18000, true);
            assertEquals(new WorldClockStorage.ClockState(6200, false), read(clocks, buffer));
        } finally {
            buffer.release();
        }
    }

    private static WorldClockStorage.ClockState read(final WorldClockStorage clocks, final ByteBuf buffer) {
        final var wrapper = new PacketWrapperImpl(ClientboundBedrockPackets.SYNC_WORLD_CLOCKS, buffer, null);
        final var result = clocks.readUpdate(wrapper);
        assertFalse(buffer.isReadable());
        return result;
    }

    private static void writeClock(final ByteBuf buffer, final long id, final String name, final int time,
                                   final boolean paused) {
        BedrockTypes.UNSIGNED_VAR_LONG.writePrimitive(buffer, id);
        BedrockTypes.STRING.write(buffer, name);
        BedrockTypes.VAR_INT.writePrimitive(buffer, time);
        buffer.writeBoolean(paused);
        BedrockTypes.UNSIGNED_VAR_INT.writePrimitive(buffer, 2);
        for (int marker = 0; marker < 2; marker++) {
            BedrockTypes.UNSIGNED_VAR_LONG.writePrimitive(buffer, marker);
            BedrockTypes.STRING.write(buffer, "marker" + marker);
            BedrockTypes.VAR_INT.writePrimitive(buffer, -400);
            buffer.writeBoolean(marker == 0);
            if (marker == 0) {
                buffer.writeIntLE(24000);
            }
        }
    }

    private static void writeState(final ByteBuf buffer, final long id, final int time, final boolean paused) {
        BedrockTypes.UNSIGNED_VAR_LONG.writePrimitive(buffer, id);
        BedrockTypes.VAR_INT.writePrimitive(buffer, time);
        buffer.writeBoolean(paused);
    }

}
