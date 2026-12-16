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

package com.viaversion.viafabricplus.injection.mixin.features.bedrock.reach_around_raycast;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft {

    @Shadow
    public abstract @Nullable Entity getCameraEntity();

    @Unique
    private @Nullable BlockHitResult viaFabricPlus$bridgeHit;

    @ModifyExpressionValue(method = "pick(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"))
    private HitResult bedrockReachAroundRaycast(HitResult hitResult) {
        this.viaFabricPlus$bridgeHit = null;
        if (hitResult.getType() != HitResult.Type.MISS || !ProtocolTranslator.isBedrock()) return hitResult;
        final Entity entity = this.getCameraEntity();
        if (entity == null || !entity.isAlive() || !entity.onGround() || entity.isPassenger() || entity.getXRot() < 45) {
            return hitResult;
        }

        // At a ledge the player's centre can already be over air while their feet still
        // overlap the last block. Use the collision support, including on diagonal edges.
        final BlockPos support = entity.mainSupportingBlockPos.orElseGet(entity::getOnPosLegacy);
        final var state = entity.level().getBlockState(support);
        if (state.isAir() || state.getCollisionShape(entity.level(), support).isEmpty()) return hitResult;
        this.viaFabricPlus$bridgeHit = BedrockBridge.faceHit(support, entity.getDirection());
        return this.viaFabricPlus$bridgeHit;
    }

    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I"))
    private int bedrockHeldBridgeDelay(final int delay) {
        final BlockHitResult hit = this.viaFabricPlus$bridgeHit;
        if (delay != 1 || hit == null || !ProtocolTranslator.isBedrock()) return delay;
        final Minecraft game = (Minecraft) (Object) this;
        final LocalPlayer player = game.player;
        if (player == null || player != this.getCameraEntity() || game.hitResult != hit
            || !(player.getMainHandItem().getItem() instanceof BlockItem)
            || !player.level().getBlockState(hit.getBlockPos().relative(hit.getDirection())).isAir()) return delay;

        // Sprinting can cross a whole block in less than four ticks. Only allow the
        // existing held-use path one tick earlier when approaching an exposed edge.
        return BedrockBridge.approachingEdge(hit, player.position(), player.getDeltaMovement()) ? 0 : delay;
    }

}
