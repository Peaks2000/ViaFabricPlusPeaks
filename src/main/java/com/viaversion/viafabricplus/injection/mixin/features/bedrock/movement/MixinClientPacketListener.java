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

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener {

    @ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/protocol/game/ClientboundPlayerPositionPacket;change()Lnet/minecraft/world/entity/PositionMoveRotation;"))
    private PositionMoveRotation resolveBedrockReplay(final PositionMoveRotation change, final ClientboundPlayerPositionPacket packet) {
        // Only a local position replay that preserves vertical velocity can carry
        // the last falling step into the floor. Teleports and new impulses are absolute.
        if (packet.id() >= 0 || packet.relatives().contains(Relative.Y) || !packet.relatives().contains(Relative.DELTA_Y)
            || !ProtocolTranslator.isBedrock()) return change;
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.noPhysics || player.getAbilities().flying || player.getDeltaMovement().y >= 0D) return change;
        final var pos = change.position();
        final double x = packet.relatives().contains(Relative.X) ? player.getX() + pos.x : pos.x;
        final double z = packet.relatives().contains(Relative.Z) ? player.getZ() + pos.z : pos.z;
        final double y = BedrockCollision.replayedFeet(player, x, pos.y, z);
        if (y == pos.y) return change;
        return new PositionMoveRotation(new Vec3(pos.x, y, pos.z), change.deltaMovement(), change.yRot(), change.xRot());
    }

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
