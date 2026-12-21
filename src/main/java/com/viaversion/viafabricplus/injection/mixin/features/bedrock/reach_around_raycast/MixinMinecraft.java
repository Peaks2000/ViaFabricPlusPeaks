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
import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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

    @Unique
    private BlockPos viaFabricPlus$jumpSupport;

    @Unique
    private int viaFabricPlus$groundTick;

    @Unique
    private @Nullable BlockPos viaFabricPlus$heldSupport;

    // A fresh click bypasses the held-use delay check. On plain terrain,
    // avoid starting a four-tick cooldown for a placement inside our feet.
    // The held-use path will retry as soon as there is space.
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void waitForFirstTowerJump(final CallbackInfo ci) {
        final Minecraft game = (Minecraft) (Object) this;
        final LocalPlayer player = game.player;
        if (player == null || player != this.getCameraEntity() || !game.options.keyUse.isDown() || !game.options.keyJump.isDown()
            || player.isPassenger() || player.getAbilities().flying || player.hasInfiniteMaterials()
            || !(player.getMainHandItem().getItem() instanceof BlockItem item)
            || (!player.getOffhandItem().isEmpty() && !player.getOffhandItem().is(Items.SHIELD))
            || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
            || !ProtocolTranslator.isBedrock()) return;

        final var level = player.level();
        final boolean plain = BedrockBridge.plainTowerBlock(item.getBlock());
        // Just before wall contact, the ray may hit the side while the target
        // still intersects our feet. A failed use can reach Bedrock after we
        // clear the cell and race the actual placement on the following tick.
        if (plain && BedrockBridge.occupiedWallTarget(hit, player.getBoundingBox(), player.getXRot())) {
            final var wall = level.getBlockState(hit.getBlockPos());
            final BlockPos target = hit.getBlockPos().relative(hit.getDirection());
            if (BedrockBridge.plainTowerBlock(wall.getBlock()) && wall.isCollisionShapeFullBlock(level, hit.getBlockPos())
                && BedrockBridge.towerCell(level.getBlockState(target))
                && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(level, target)) {
                ci.cancel();
            }
            return;
        }
        if (player.getDeltaMovement().horizontalDistanceSqr() >= 1E-6D || player.getXRot() < (plain ? 75F : 85F)
            || !hit.getBlockPos().above().equals(player.blockPosition())
            || !BedrockBridge.waitForClearance(hit, player.getBoundingBox(), player.getDeltaMovement().y)) return;

        final var support = level.getBlockState(hit.getBlockPos());
        if (BedrockBridge.plainTowerBlock(support.getBlock()) && support.isCollisionShapeFullBlock(level, hit.getBlockPos())
            && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(level, player.blockPosition())) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("RETURN"))
    private void recordHeldSupport(final CallbackInfo ci) {
        final Minecraft game = (Minecraft) (Object) this;
        this.viaFabricPlus$heldSupport = null;
        if (game.player == null || game.level == null || !game.options.keyUse.isDown()
            || !(game.player.getMainHandItem().getItem() instanceof BlockItem item)
            || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
            || !(game.options.keyJump.isDown() || hit == this.viaFabricPlus$bridgeHit) || !ProtocolTranslator.isBedrock()) return;

        final var predictions = game.level.getBlockStatePredictionHandler();
        final BlockPos target = ((IBlockStatePredictionHandler) predictions).viaFabricPlus$firstChangedBlock(predictions.currentSequence());
        // On rejection a tower falls back to host confirmation on the next
        // jump. Do not let the bridge rollback latch block every subsequent try.
        if (target != null && ((IBlockStatePredictionHandler) predictions).viaFabricPlus$tower().pendingAt(target)) return;
        if (target != null && target.equals(hit.getBlockPos().relative(hit.getDirection()))
            && game.level.getBlockState(target).is(item.getBlock())) {
            this.viaFabricPlus$heldSupport = target;
        }
    }

    @Unique
    private BlockHitResult viaFabricPlus$towerHit(final LocalPlayer player, final BlockHitResult hit) {
        final Minecraft game = (Minecraft) (Object) this;
        final BlockPos floor = this.viaFabricPlus$jumpSupport;
        if (floor == null || !game.options.keyJump.isDown() || !game.options.keyUse.isDown() || game.options.keyAttack.isDown()
            || !BedrockBridge.aboveTakeoff(floor, player.position(), player.tickCount - this.viaFabricPlus$groundTick, player.getXRot())
            || player.getAbilities().flying || player.hasInfiniteMaterials() || player.isFallFlying() || !player.mayBuild()
            || player.isInWater() || player.isInLava() || player.onClimbable()
            || !(player.getMainHandItem().getItem() instanceof BlockItem item) || !BedrockBridge.plainTowerBlock(item.getBlock())
            || (!player.getOffhandItem().isEmpty() && !player.getOffhandItem().is(Items.SHIELD))) return hit;

        final var level = player.level();
        final var target = floor.above();
        final var cell = level.getBlockState(target);
        // During descent the new floor can already exist before onGround updates
        // the takeoff position. Keep the repeat on its top for waitForClearance.
        final boolean landed = cell.is(item.getBlock()) && cell.isCollisionShapeFullBlock(level, target)
            && player.getY() >= target.getY() + 1D;
        if (!landed && !BedrockBridge.towerCell(cell)) return hit;
        final var clicked = level.getBlockState(hit.getBlockPos());
        final boolean plant = !landed && !cell.isAir() && target.equals(hit.getBlockPos());
        if (!plant && (!BedrockBridge.wallAboveFloor(hit, floor, player.getBoundingBox())
            || !BedrockBridge.plainTowerBlock(clicked.getBlock()) || !clicked.isCollisionShapeFullBlock(level, hit.getBlockPos()))) return hit;

        final var support = level.getBlockState(floor);
        if ((!BedrockBridge.plainTowerBlock(support.getBlock()) && !support.is(Blocks.CRIMSON_NYLIUM) && !support.is(Blocks.WARPED_NYLIUM))
            || !support.isCollisionShapeFullBlock(level, floor)) return hit;
        final BlockPos top = landed ? target : floor;
        final Vec3 contact = new Vec3(player.getX(), top.getY() + 1D, player.getZ());
        if (player.getEyePosition().distanceToSqr(contact) > player.blockInteractionRange() * player.blockInteractionRange()) return hit;
        return new BlockHitResult(contact, Direction.UP, top, false);
    }

    @ModifyExpressionValue(method = "pick(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"))
    private HitResult bedrockReachAroundRaycast(HitResult hitResult) {
        this.viaFabricPlus$bridgeHit = null;
        if (!((Minecraft) (Object) this).options.keyUse.isDown()) {
            this.viaFabricPlus$heldSupport = null;
        }
        if (!ProtocolTranslator.isBedrock()) return hitResult;
        final Entity entity = this.getCameraEntity();
        if (entity == null || !entity.isAlive() || entity.isPassenger()) {
            return hitResult;
        }

        if (entity.onGround()) {
            this.viaFabricPlus$jumpSupport = entity.mainSupportingBlockPos.orElseGet(entity::getOnPosLegacy);
            this.viaFabricPlus$groundTick = entity.tickCount;
        }
        if (hitResult.getType() == HitResult.Type.BLOCK && hitResult instanceof BlockHitResult hit
            && entity instanceof LocalPlayer player && player == ((Minecraft) (Object) this).player) {
            return this.viaFabricPlus$towerHit(player, hit);
        }
        if (entity.getXRot() < 45 || hitResult.getType() != HitResult.Type.MISS) return hitResult;

        // At a ledge the player's centre can already be over air while their feet still
        // overlap the last block. Use the collision support, including on diagonal edges.
        BlockPos support = this.viaFabricPlus$jumpSupport;
        if (!entity.onGround()) {
            // During a forward jump the normal ray passes over the edge. Only
            // extend the same ledge while directly above a real block.
            if (!(entity instanceof LocalPlayer player) || !player.input.keyPresses.jump()
                || !player.input.keyPresses.forward() || player.getAbilities().flying
                || !((Minecraft) (Object) this).options.keyUse.isDown()
                || !(player.getMainHandItem().getItem() instanceof BlockItem)
                || !BedrockBridge.jumpingFromEdge(this.viaFabricPlus$jumpSupport, player.position(),
                    player.tickCount - this.viaFabricPlus$groundTick)) return hitResult;
            // Use the actual footprint, including the trailing edge of a
            // higher step. Never use the cached takeoff block across a gap.
            final AABB feet = player.getBoundingBox();
            support = player.level().findSupportingBlock(player, new AABB(feet.minX, support.getY() + 0.99D, feet.minZ,
                feet.maxX, feet.minY, feet.maxZ)).orElse(null);
            if (support == null || support.getY() + 1D > feet.minY + 1E-5D
                || !player.level().getBlockState(support.above()).isAir()
                || !player.level().getBlockState(support.relative(player.getDirection())).isAir()) return hitResult;
        }
        // The host can reject a placement just before pick(), one tick before the
        // cached support is recomputed. Only use a solid block still under the feet.
        final BlockHitResult last = this.viaFabricPlus$lastHeldBridge;
        if (last != null && entity.level().getBlockState(support).isAir()
            && entity instanceof LocalPlayer player && player.input.keyPresses.forward()
            && !player.input.keyPresses.jump() && ((Minecraft) (Object) this).options.keyUse.isDown()
            && BedrockBridge.overlapsLastSupport(last, support, player.getBoundingBox(), player.getDirection(),
                player.tickCount - this.viaFabricPlus$lastBridgeTick)) {
            support = last.getBlockPos();
        }
        final var state = entity.level().getBlockState(support);
        if (state.isAir() || state.getCollisionShape(entity.level(), support).isEmpty()) return hitResult;
        this.viaFabricPlus$bridgeHit = BedrockBridge.faceHit(support, entity.getDirection());
        return this.viaFabricPlus$bridgeHit;
    }

    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I"))
    private int bedrockHeldBridgeDelay(final int delay) {
        final BlockHitResult hit = this.viaFabricPlus$bridgeHit;
        if (delay > 1 || !ProtocolTranslator.isBedrock()) return delay;
        final Minecraft game = (Minecraft) (Object) this;
        final LocalPlayer player = game.player;
        if (player == null || player != this.getCameraEntity() || !(player.getMainHandItem().getItem() instanceof BlockItem item)) return delay;

        // A server rollback must not become an endless loop of landing on
        // the same ghost block. Only suppress held repeats at that exact cell.
        // A fresh click goes straight through startUseItem as usual.
        final BlockPos last = this.viaFabricPlus$heldSupport;
        if (last != null && game.hitResult instanceof BlockHitResult current
            && current.getType() == HitResult.Type.BLOCK && current.getBlockPos().relative(current.getDirection()).equals(last)
            && player.level().getBlockState(last).isAir()) {
            return 1;
        }
        if (delay == 0 && game.options.keyJump.isDown() && !player.getAbilities().flying && !player.isPassenger()
            && game.hitResult instanceof BlockHitResult current
            && BedrockBridge.waitForClearance(current, player.getBoundingBox(), player.getDeltaMovement().y)
            && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(player.level(), current.getBlockPos().above())) {
            return 1;
        }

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
