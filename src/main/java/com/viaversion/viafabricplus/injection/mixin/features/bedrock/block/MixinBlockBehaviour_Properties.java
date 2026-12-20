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

package com.viaversion.viafabricplus.injection.mixin.features.bedrock.block;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.Properties.class)
public abstract class MixinBlockBehaviour_Properties {

    @Shadow
    private BlockBehaviour.OffsetFunction offsetFunction;

    @Inject(method = "offsetType", at = @At("RETURN"))
    private void fixBlockOffsets(final BlockBehaviour.OffsetType type, final CallbackInfoReturnable<BlockBehaviour.Properties> cir) {
        if (type != BlockBehaviour.OffsetType.XZ || this.offsetFunction == null) {
            return;
        }
        // Blocks are registered before a server is selected. Resolve the protocol
        // when looking up the offset so rendering and collision use the same stem.
        final BlockBehaviour.OffsetFunction vanilla = this.offsetFunction;
        this.offsetFunction = (state, pos) -> state.getBlock() instanceof BambooStalkBlock && ProtocolTranslator.isBedrock()
            ? BedrockTerrain.bambooOffset(pos) : vanilla.evaluate(state, pos);
    }

}
