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

package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.entity.Relative;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener {

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void reconcileBedrockPosition(final ClientboundPlayerPositionPacket packet, final CallbackInfo ci) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isPassenger() || !ProtocolTranslator.isBedrock()) {
            return;
        }
        BedrockCollision.alignToBlockFaces(player);

        // A local correction can lift us off the floor between ticks. Java
        // keeps the old ground flag and would jump a second time.
        if (packet.id() < 0 && !packet.relatives().contains(Relative.DELTA_Y)
            && packet.change().deltaMovement().y > 0D && player.onGround() && !player.getAbilities().flying
            && !player.isInWater() && !player.isInLava() && !player.onClimbable()
            && player.level().noCollision(player, player.getBoundingBox().move(0D, -0.001D, 0D))) {
            player.setOnGround(false);
        }
    }

}
