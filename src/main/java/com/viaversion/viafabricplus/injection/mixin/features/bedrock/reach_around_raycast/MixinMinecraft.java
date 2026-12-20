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

    @Unique
    private @Nullable BlockHitResult viaFabricPlus$lastHeldBridge;

    @Unique
    private int viaFabricPlus$lastBridgeTick;

    @ModifyExpressionValue(method = "pick(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"))
    private HitResult bedrockReachAroundRaycast(HitResult hitResult) {
        this.viaFabricPlus$bridgeHit = null;
        if (hitResult.getType() != HitResult.Type.MISS || !ProtocolTranslator.isBedrock()) return hitResult;
        final Entity entity = this.getCameraEntity();
        if (entity == null || !entity.isAlive() || entity.isPassenger() || entity.getXRot() < 45) {
            return hitResult;
        }

        final BlockHitResult last = this.viaFabricPlus$lastHeldBridge;
        if (!entity.onGround()) {
            // Continue a held bridge over the last placed block during a normal jump.
            // Never extend from a missing support or over a gap.
            if (last == null || !(entity instanceof LocalPlayer player) || player.getAbilities().flying
                || player.isFallFlying() || player.isInWater() || player.isInLava()
                || !player.input.keyPresses.forward() || !player.input.keyPresses.jump()
                || !((Minecraft) (Object) this).options.keyUse.isDown()
                || !(player.getMainHandItem().getItem() instanceof BlockItem)) return hitResult;
            final BlockPos below = BedrockBridge.jumpSupport(last, player.getBoundingBox(), player.getDirection(),
                player.tickCount - this.viaFabricPlus$lastBridgeTick);
            if (below == null || !player.level().getBlockState(below).isCollisionShapeFullBlock(player.level(), below)
                || !player.level().getBlockState(below.relative(player.getDirection())).isAir()
                || !player.isWithinBlockInteractionRange(below, 0D)) return hitResult;
            this.viaFabricPlus$bridgeHit = BedrockBridge.faceHit(below, player.getDirection());
            return this.viaFabricPlus$bridgeHit;
        }

        // At a ledge the player's centre can already be over air while their feet still
        // overlap the last block. Use the collision support, including on diagonal edges.
        BlockPos support = entity.mainSupportingBlockPos.orElseGet(entity::getOnPosLegacy);
        // The host can reject a placement just before pick(), one tick before the
        // cached support is recomputed. Only use a solid block still under the feet.
        if (last != null && entity.level().getBlockState(support).isAir()
            && entity instanceof LocalPlayer player && player.input.keyPresses.forward()
            && !player.input.keyPresses.jump() && ((Minecraft) (Object) this).options.keyUse.isDown()
            && BedrockBridge.overlapsLastSupport(last, support, player.getBoundingBox(), player.getDirection(),
                player.tickCount - this.viaFabricPlus$lastBridgeTick)) {
            support = last.getBlockPos();
        }
        final var state = entity.level().getBlockState(support);
        if (state.isAir() || state.getCollisionShape(entity.level(), support).isEmpty()) return hitResult;
        final var side = entity instanceof LocalPlayer player && player.input.keyPresses.forward()
            && ((Minecraft) (Object) this).options.keyUse.isDown() && player.getMainHandItem().getItem() instanceof BlockItem
            ? BedrockBridge.exposedSide(support, player.getDirection(), player.position(), player.getDeltaMovement())
            : entity.getDirection();
        this.viaFabricPlus$bridgeHit = BedrockBridge.faceHit(support, side);
        return this.viaFabricPlus$bridgeHit;
    }

    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I"))
    private int bedrockHeldBridgeDelay(final int delay) {
        final BlockHitResult hit = this.viaFabricPlus$bridgeHit;
        if (delay > 1 || !ProtocolTranslator.isBedrock()) return delay;
        final Minecraft game = (Minecraft) (Object) this;
        final LocalPlayer player = game.player;
        if (player == null || player != this.getCameraEntity() || !(player.getMainHandItem().getItem() instanceof BlockItem)) return delay;

        if (hit == null || game.hitResult != hit) {
            // After a setback the crosshair can land on top of the last bridge block.
            // Defer only held repeats there. A new click still uses vanilla targeting.
            if (delay == 0 && !player.input.keyPresses.jump() && game.hitResult instanceof BlockHitResult current
                && BedrockBridge.crossingLastPlacement(this.viaFabricPlus$lastHeldBridge, current,
                    player.tickCount - this.viaFabricPlus$lastBridgeTick, player.getDirection(), player.input.keyPresses.forward())) {
                return 1;
            }
            return delay;
        }
        if (!player.level().getBlockState(hit.getBlockPos().relative(hit.getDirection())).isAir()) return delay;

        // Sprinting can cross a whole block in less than four ticks. Only allow the
        // existing held-use path one tick earlier when approaching an exposed edge.
        if (delay == 1 && !BedrockBridge.approachingEdge(hit, player.position(), player.getDeltaMovement(), player.isSprinting())) return delay;
        this.viaFabricPlus$lastHeldBridge = hit;
        this.viaFabricPlus$lastBridgeTick = player.tickCount;
        return 0;
    }

}
