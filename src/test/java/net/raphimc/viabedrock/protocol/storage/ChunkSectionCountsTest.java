/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSectionImpl;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.libs.fastutil.ints.IntOpenHashSet;
import net.raphimc.viabedrock.api.chunk.datapalette.BedrockBlockArray;
import net.raphimc.viabedrock.api.chunk.datapalette.BedrockDataPalette;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChunkSectionCountsTest {

    @Test
    void transferCoalescesDuplicateEntriesAndSkipsUnusedStates() {
        final var source = new BedrockDataPalette();
        for (int id : new int[]{130, 400, 130, 700, 999}) {
            source.addId(id);
        }
        final var target = new ChunkSectionImpl(false).palette(PaletteType.BLOCKS);
        for (int i = 0; i < ChunkSection.SIZE; i++) {
            source.setPaletteIndexAt(i, (i * 17 + i / 13) % 4);
        }
        ChunkTracker.transferPaletteData(source, target);
        assertEquals(3, target.size());
        for (int i = 0; i < ChunkSection.SIZE; i++) {
            assertEquals(source.idAt(i), target.idAt(i >> 8, i & 15, (i >> 4) & 15));
        }
    }

    @Test
    void legacyBlockArrayRetainsMetadataWithoutPaletteIndices() {
        final var source = new BedrockBlockArray();
        source.setIdAt(2, 13, 7, 0x37B);
        final var target = new BedrockDataPalette();
        ChunkTracker.transferPaletteData(source, target);
        assertEquals(0x37B, target.idAt(2, 13, 7));
        assertEquals(0, target.idAt(13, 2, 7));
    }

    @Test
    void countUniformAndRemappedWaterloggedSections() {
        final var section = new ChunkSectionImpl(false);
        final var palette = section.palette(PaletteType.BLOCKS);
        final var fluids = new IntOpenHashSet(new int[]{5, 8});
        palette.addId(5);
        ChunkTracker.countSectionBlocks(section, palette, fluids);
        assertEquals(ChunkSection.SIZE, section.getNonAirBlocksCount());
        assertEquals(ChunkSection.SIZE, section.getFluidCount());

        palette.addId(0);
        palette.addId(3);
        palette.addId(7);
        palette.addId(8);
        for (int i = 0; i < ChunkSection.SIZE; i++) {
            palette.setPaletteIndexAt(i, i % 4);
        }
        palette.replaceIds(id -> id == 7 ? 5 : id);
        ChunkTracker.countSectionBlocks(section, palette, fluids);
        assertEquals(3072, section.getNonAirBlocksCount());
        assertEquals(2048, section.getFluidCount());
    }
}
