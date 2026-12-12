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
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockStatePredictionHandler.class)
public abstract class MixinBlockStatePredictionHandler implements IBlockStatePredictionHandler {

    @Shadow
    public abstract int currentSequence();

    @Unique
    private int viaFabricPlus$lastBlockChange;

    @Inject(method = "retainKnownServerState", at = @At("HEAD"))
    private void recordBlockChange(final CallbackInfo ci) {
        this.viaFabricPlus$lastBlockChange = this.currentSequence();
    }

    @Override
    public boolean viaFabricPlus$changedBlocks(final int sequence) {
        return this.viaFabricPlus$lastBlockChange == sequence;
    }

}
