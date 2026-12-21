/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.visual;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class MixinLevel {

    @WrapOperation(method = "getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/chunk/LevelChunk;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int clipBedrockRain(final LevelChunk chunk, final Heightmap.Types type, final int x, final int z, final Operation<Integer> original) {
        final int height = original.call(chunk, type, x, z);
        if (type != Heightmap.Types.MOTION_BLOCKING || !((Object) this instanceof ClientLevel) || !ProtocolTranslator.isBedrock()) {
            return height;
        }
        // During subchunk updates the network heightmap can lag behind a solid roof.
        // Java independently tracks the first open sky cell from the actual blocks.
        // Level adds one to the highest occupied Y for both rain columns and splashes.
        return BedrockTerrain.rainSurface(height, chunk.getSkyLightSources().getLowestSourceY(x, z));
    }

}
