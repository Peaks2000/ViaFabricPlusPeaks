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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockCollision;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener {

    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z"))
    private boolean interpolateWaterCorrection(final PositionMoveRotation change, final Set<Relative> relatives,
                                                final Entity entity, final boolean interpolate, final Operation<Boolean> original,
                                                final ClientboundPlayerPositionPacket packet) {
        final Vec3 before = entity.position();
        final Vec3 previous = entity.oldPosition();
        final boolean result = original.call(change, relatives, entity, interpolate);
        // The translator preserves Y velocity when replaying an older prediction.
        // Direct teleports and new vertical impulses keep their exact destination.
        if (entity instanceof LocalPlayer player && !player.isPassenger() && ProtocolTranslator.isBedrock()
            && BedrockTerrain.isLocalReplay(packet.id(), relatives)) {
            BedrockCollision.resolveReplay(player, before);
        }
        // Apply the authoritative position and velocity immediately. Keep the start of
        // the render tick for small water adjustments instead of snapping both ends.
        if (entity instanceof LocalPlayer player && player.isInWater() && !player.getAbilities().flying
            && !player.isPassenger() && ProtocolTranslator.isBedrock()
            && BedrockTerrain.interpolateWaterCorrection(packet.id(), relatives, before, player.position())) {
            player.setOldPosAndRot(previous, player.yRotO, player.xRotO);
        }
        return result;
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void reconcileBedrockPosition(final ClientboundPlayerPositionPacket packet, final CallbackInfo ci) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isPassenger() || !ProtocolTranslator.isBedrock()) {
            return;
        }
        BedrockCollision.alignToBlockFaces(player);

        // A sideways resync can also move the last supporting heel off a ledge.
        // Never retain a stale grounded jump or grant ground contact in midair.
        if (packet.id() < 0 && player.onGround() && !player.getAbilities().flying
            && !player.isInWater() && !player.isInLava() && !player.onClimbable()
            && player.level().noCollision(player, player.getBoundingBox().move(0D, -0.001D, 0D))) {
            player.setOnGround(false);
        }
    }

}
