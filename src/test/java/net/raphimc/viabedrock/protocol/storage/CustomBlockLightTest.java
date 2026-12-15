/*
 * This file is part of ViaFabricPlusPeaks.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.ChunkPosition;
import com.viaversion.viaversion.libs.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.LightCoordsUtil;
import net.raphimc.viabedrock.api.chunk.light.ChunkLight;
import net.raphimc.viabedrock.api.chunk.light.LightEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomBlockLightTest {
    private final Long2ObjectOpenHashMap<ChunkLight> chunks = new Long2ObjectOpenHashMap<>();
    private final CustomBlockLight lighting = new CustomBlockLight(chunks, -64);

    @Test void darkCarrierUnderOpenSkyAndAnUndergroundTorch() {
        final BlockPosition plant = new BlockPosition(9, -49, 8);
        final byte[][] states = {new byte[4096], new byte[4096]};
        final int center = 15 * 256 + 8 * 16 + 9;
        states[0][center] = 15;
        chunks.put(0L, LightEngine.computeIsolatedLight(states, 2, true));
        assertEquals(LightCoordsUtil.pack(0, 15), lighting.brightness(plant));

        chunks.put(0L, LightEngine.computeIsolatedLight(states, 2, false));
        assertEquals(0, lighting.brightness(plant));
        states[0][center - 1] = (byte) 0xD0;
        chunks.put(0L, LightEngine.computeIsolatedLight(states, 2, false));
        assertEquals(LightCoordsUtil.pack(13, 0), lighting.brightness(plant));
        states[0][center - 1] = 0;
        chunks.put(0L, LightEngine.computeIsolatedLight(states, 2, false));
        assertEquals(0, lighting.brightness(plant));
    }

    @Test void borderAndBottomOfWorldDoNotLeakLight() {
        final BlockPosition plant = new BlockPosition(-1, -64, -1);
        final ChunkLight local = new ChunkLight(2, true);
        chunks.put(ChunkPosition.chunkKey(-1, -1), local);
        assertEquals(0, lighting.brightness(plant));
        final ChunkLight adjacent = new ChunkLight(2, true);
        final byte[] sky = new byte[2048];
        sky[120] = 7;
        adjacent.setSkyLight(1, sky);
        final byte[] torch = new byte[2048];
        torch[127] = (byte) 0xA0;
        local.setBlockLight(1, torch);
        chunks.put(ChunkPosition.chunkKey(0, -1), adjacent);
        assertEquals(LightCoordsUtil.pack(10, 7), lighting.brightness(plant));
        chunks.remove(ChunkPosition.chunkKey(0, -1));
        assertEquals(LightCoordsUtil.pack(10, 0), lighting.brightness(plant));
    }
}
