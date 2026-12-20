/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.MinecraftTestBootstrap;
import java.lang.reflect.Proxy;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MinecraftTestBootstrap.class)
final class BedrockAddonRenderTest {

    @Test
    void noteBlockSlotsPreserveBothRealNoteStates() {
        final var note = Blocks.NOTE_BLOCK.defaultBlockState();
        assertFalse(BedrockAddonBlockRender.isTerrainCarrier(Blocks.GOLD_BLOCK.defaultBlockState()));
        assertFalse(BedrockAddonBlockRender.isTerrainCarrier(note));
        assertFalse(BedrockAddonBlockRender.isTerrainCarrier(note.setValue(NoteBlock.POWERED, true)));
        assertTrue(BedrockAddonBlockRender.isTerrainCarrier(note.setValue(NoteBlock.NOTE, 1)));
        assertTrue(BedrockAddonBlockRender.isTerrainCarrier(note.setValue(NoteBlock.INSTRUMENT, NoteBlockInstrument.BASS)));
    }

    @Test
    void onlyTranslatedDisplayModelsUseFaceLight() {
        assertTrue(BedrockDisplayLight.isModel(Identifier.parse("viabedrock:entities/bed")));
        assertTrue(BedrockDisplayLight.isModel(Identifier.parse("viabedrock:custom_blocks/network/table")));
        assertFalse(BedrockDisplayLight.isModel(Identifier.parse("minecraft:entities/bed")));
        assertFalse(BedrockDisplayLight.isModel(Identifier.parse("viabedrock:item_textures/bed")));
        assertFalse(BedrockDisplayLight.isModel(null));
    }

    @Test
    void lightFromBelowAndOpenSkyStayIndependent() {
        final BlockPos origin = new BlockPos(15, 64, 15);
        final BlockAndLightGetter level = (BlockAndLightGetter) Proxy.newProxyInstance(BlockAndLightGetter.class.getClassLoader(),
            new Class<?>[]{BlockAndLightGetter.class}, (proxy, method, args) -> {
                if (!method.getName().equals("getBrightness")) throw new AssertionError(method);
                if (args[0] == LightLayer.BLOCK && origin.below().equals(args[1])) return 14;
                if (args[0] == LightLayer.SKY && origin.east().equals(args[1])) return 9;
                return 0;
            });
        assertEquals(LightCoordsUtil.pack(14, 9), BedrockDisplayLight.sample(level, origin, 0));
        assertEquals(LightCoordsUtil.pack(15, 9), BedrockDisplayLight.sample(level, origin, LightCoordsUtil.pack(15, 0)));
        assertEquals(0, BedrockDisplayLight.sample(level, origin.above(5), 0));
    }
}
