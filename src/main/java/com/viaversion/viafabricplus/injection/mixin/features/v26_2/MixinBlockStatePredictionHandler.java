/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.viaversion.viafabricplus.injection.mixin.features.v26_2;

import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import com.viaversion.viafabricplus.util.bedrock.BedrockBridge;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockStatePredictionHandler.class)
public abstract class MixinBlockStatePredictionHandler implements IBlockStatePredictionHandler {

    @Unique
    private final BedrockBridge.Tower viaFabricPlus$tower = new BedrockBridge.Tower();

    @Override
    public BedrockBridge.Tower viaFabricPlus$tower() {
        return this.viaFabricPlus$tower;
    }

    @Inject(method = "endPredictionsUpTo", at = @At("RETURN"))
    private void completeTowerPrediction(final int sequence, final ClientLevel level, final CallbackInfo ci) {
        this.viaFabricPlus$tower.acknowledged(sequence);
    }

    @Shadow
    public abstract int currentSequence();

    @Unique
    private int viaFabricPlus$lastBlockChange;

    @Unique
    private BlockPos viaFabricPlus$firstChangedBlock;

    @Inject(method = "retainKnownServerState", at = @At("HEAD"))
    private void recordBlockChange(final BlockPos pos, final BlockState state, final LocalPlayer player, final CallbackInfo ci) {
        if (this.viaFabricPlus$lastBlockChange != this.currentSequence() || this.viaFabricPlus$firstChangedBlock == null) {
            this.viaFabricPlus$lastBlockChange = this.currentSequence();
            this.viaFabricPlus$firstChangedBlock = pos.immutable();
        }
    }

    @Override
    public @Nullable BlockPos viaFabricPlus$firstChangedBlock(final int sequence) {
        return this.viaFabricPlus$lastBlockChange == sequence ? this.viaFabricPlus$firstChangedBlock : null;
    }

}
