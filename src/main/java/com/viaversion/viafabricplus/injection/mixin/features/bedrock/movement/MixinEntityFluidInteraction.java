/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EntityFluidInteraction.class)
public abstract class MixinEntityFluidInteraction {

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float matchBedrockWaterSurface(final float height, @Local(argsOnly = true) final Entity entity,
                                            @Local final FluidState fluid, @Local final BlockPos.MutableBlockPos pos) {
        if (entity instanceof LocalPlayer player && !player.onGround() && player.input != null
            && !player.isPassenger() && !player.getAbilities().flying && fluid.isSource()
            && height < 1F && fluid.is(FluidTags.WATER) && ProtocolTranslator.isBedrock()
            && BedrockTerrain.approachingBank(player.input.keyPresses, player.getLookAngle().y)
            && player.level().getBlockState(pos).is(Blocks.WATER)) {
            return BedrockTerrain.jumpingWaterHeight(height, player.getY() - pos.getY());
        }
        return height;
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"), index = 0)
    private double matchBedrockShallowCurrent(final double depth, @Local(argsOnly = true) final Entity entity,
                                              @Local final FluidState fluid) {
        // Java attenuates currents below 0.4 blocks. Bedrock keeps pushing grounded
        // players at the full flow rate even at the thin edge of a stream.
        if (entity instanceof LocalPlayer player && player.onGround() && !player.isSwimming()
            && !player.isPassenger() && !player.getAbilities().flying && !fluid.isSource()
            && fluid.is(FluidTags.WATER) && ProtocolTranslator.isBedrock()) {
            return 1D;
        }
        return depth;
    }

}
