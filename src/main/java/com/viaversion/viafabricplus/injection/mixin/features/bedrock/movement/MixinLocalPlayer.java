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
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockBarrierInteraction;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayer {

    @Shadow
    protected abstract boolean isSprintingPossible(final boolean allowedInShallowWater);

    @Shadow
    protected abstract boolean isSlowDueToUsingItem();

    @WrapOperation(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;"))
    private static HitResult targetBedrockFlames(final Entity camera, final double range, final float tickDelta, final boolean fluids,
                                                final Operation<HitResult> original) {
        if (!fluids && camera instanceof LocalPlayer player && player.getMainHandItem().isEmpty() && ProtocolTranslator.isBedrock()) {
            return BedrockTerrain.pickWithFist(player, range, tickDelta);
        }
        return original.call(camera, range, tickDelta, fluids);
    }

    // Bedrock shops can occupy the same space as an invisible barrier. Java's
    // normal pick breaks a tie in favour of the block, hiding the interaction.
    @ModifyReturnValue(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"))
    private static HitResult pickBedrockInteraction(final HitResult original, final Entity camera, final double blockReach,
                                                     final double entityReach, final float tickDelta) {
        if (original.getType() != HitResult.Type.BLOCK || !(original instanceof BlockHitResult hit)
            || !(camera instanceof LocalPlayer player) || !ProtocolTranslator.isBedrock()
            || !player.level().getBlockState(hit.getBlockPos()).is(Blocks.BARRIER)
            || player.isSpectator() || player.isHolding(Items.BARRIER)) {
            return original;
        }
        return BedrockBarrierInteraction.pick(player, hit, entityReach, tickDelta);
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V"))
    private void matchBedrockFlightDescent(final CallbackInfo ci) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        if (!player.getAbilities().flying || !ProtocolTranslator.isBedrock() || Minecraft.getInstance().getCameraEntity() != player
            || player.isPassenger() || !BedrockTerrain.standardCreativeFlight(player)) {
            return;
        }

        final Vec3 motion = player.getDeltaMovement();
        final double vertical = BedrockTerrain.flightVerticalMotion(motion.y, player.input.keyPresses);
        if (vertical != motion.y) {
            player.setDeltaMovement(motion.x, vertical, motion.z);
        }
    }

    // Keep the comparison, packet and lastSentInput consistent without changing the physical keys.
    @ModifyExpressionValue(method = "sendChanges", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/player/ClientInput;keyPresses:Lnet/minecraft/world/entity/player/Input;", opcode = Opcodes.GETFIELD))
    private Input matchBedrockTravelInput(final Input input) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        if (BedrockTerrain.waitingForChunk(player)) {
            return BedrockTerrain.stationaryInput(input);
        }
        // Only defer a repeat on dry ground. The held stroke must still carry us over the lip.
        if (input.jump() && player.onGround() && ProtocolTranslator.isBedrock() && !player.isInWater() && !player.isInLava()
            && !player.isPassenger() && !player.getAbilities().flying && !player.onClimbable()
            && ((BedrockTerrain.ShoreJump) player).viaFabricPlus$waitingForShoreJump()) {
            return BedrockTerrain.withoutJump(input);
        }
        return input;
    }

    @Unique
    private boolean viaFabricPlus$swamLastTick;

    @Inject(method = "aiStep", at = @At("RETURN"))
    private void rememberStroke(final CallbackInfo ci) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        this.viaFabricPlus$swamLastTick = player.isSwimming() && player.isInWater() && ProtocolTranslator.isBedrock();
    }

    @Unique
    private boolean viaFabricPlus$surfacing(final LocalPlayer player) {
        return this.viaFabricPlus$swamLastTick && !player.isInWater() && !player.isInLava() && !player.onGround()
            && BedrockTerrain.forwardStroke(player.input.keyPresses) && !player.isShiftKeyDown()
            && !player.isPassenger() && !player.getAbilities().flying && !player.isFallFlying()
            && player.level().noCollision(player, player.getDimensions(Pose.STANDING).makeBoundingBox(player.position()));
    }

    @ModifyExpressionValue(method = "isMovingSlowly", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;isVisuallyCrawling()Z"))
    private boolean preserveSurfaceInput(final boolean crawling) {
        // Java displays the swimming pose for one more tick after the feet clear the surface.
        return crawling && !this.viaFabricPlus$surfacing((LocalPlayer) (Object) this);
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V"))
    private void finishSurfaceSprint(final CallbackInfo ci) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        // End swim sprint for this air step. Held sprint can start again on the next tick.
        if (player.isSprinting() && this.viaFabricPlus$surfacing(player)) {
            player.setSprinting(false);
        }
    }

    @Unique
    private int viaFabricPlus$lastFootOverlap = -2;

    @Unique
    private int viaFabricPlus$footOverlapStart;

    @ModifyExpressionValue(method = "moveTowardsClosestSpace", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;suffocatesAt(Lnet/minecraft/core/BlockPos;)Z", ordinal = 0))
    private boolean allowBedrockJumpOutOfFootOverlap(final boolean blocked) {
        if (!blocked || !ProtocolTranslator.isBedrock()) return blocked;
        final LocalPlayer player = (LocalPlayer) (Object) this;
        if (player.isPassenger() || player.isInWater() || player.isInLava() || player.onClimbable()
            || player.getAbilities().flying || player.isFallFlying()) return true;

        // A late block update can put a solid block at the feet during a jump.
        // Java's sideways escape impulse then fights the host on successive ticks.
        // Count ticks, not the four corner probes made by LocalPlayer each tick.
        if (player.tickCount - this.viaFabricPlus$lastFootOverlap > 1) {
            this.viaFabricPlus$footOverlapStart = player.tickCount;
        }
        this.viaFabricPlus$lastFootOverlap = player.tickCount;
        if (!BedrockTerrain.canJumpClearOfOverlap(player.input.keyPresses, player.tickCount - this.viaFabricPlus$footOverlapStart)) {
            return true;
        }
        final var feet = player.blockPosition();
        if (!player.level().getBlockState(feet).isSuffocating(player.level(), feet)) return true;
        final double rise = feet.getY() + 1D - player.getY();
        return !player.level().noCollision(player, player.getBoundingBox().move(0D, rise, 0D));
    }

    // Bedrock keeps flight active while descending against a floor. Only skip Java's
    // automatic landing here. Ground contact and explicit flight toggles still apply.
    @ModifyExpressionValue(method = "aiStep", slice = @Slice(from = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V")),
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z", opcode = Opcodes.GETFIELD))
    private boolean allowAutomaticLanding(final boolean flying) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        return flying && !(player.input.keyPresses.shift() && !player.isPassenger()
            && ProtocolTranslator.isBedrock() && BedrockTerrain.standardCreativeFlight(player));
    }

    @Unique
    private boolean viaFabricPlus$glancingCollision;

    @Inject(method = "isHorizontalCollisionMinor", at = @At("HEAD"))
    private void rememberWallTravel(final Vec3 travel, final CallbackInfoReturnable<Boolean> cir) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        // Entity.move has resolved the collision but has not yet cleared the blocked velocity.
        this.viaFabricPlus$glancingCollision = ProtocolTranslator.isBedrock()
            && BedrockTerrain.glancingCollision(player.getDeltaMovement(), travel);
    }

    @Redirect(method = "shouldStopRunSprinting", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/player/LocalPlayer;horizontalCollision:Z", opcode = Opcodes.GETFIELD))
    private boolean keepSprintAlongWalls(final LocalPlayer player) {
        // Bedrock preserves sprint when sliding along a wall, but ends it on a head-on impact.
        if (player.horizontalCollision && this.viaFabricPlus$glancingCollision && player.getAbilities().flying
            && !player.isPassenger() && ProtocolTranslator.isBedrock() && BedrockTerrain.standardCreativeFlight(player)) {
            return false;
        }
        if (player.horizontalCollision && ProtocolTranslator.isBedrock() && player.input.keyPresses.jump()
            && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.getAbilities().flying) {
            final Vec3 motion = player.getDeltaMovement();
            if (BedrockTerrain.slidingSprintJump(player.input.keyPresses, this.viaFabricPlus$glancingCollision) && !player.isFallFlying() && !player.onClimbable()) {
                return false;
            }
            final double yaw = Math.toRadians(player.getYRot());
            final double forward = motion.z * Math.cos(yaw) - motion.x * Math.sin(yaw);
            // Keep the original forward motion check for other wall jumps.
            if (forward > 0.04D && forward * forward >= motion.horizontalDistanceSqr() * 0.5D) {
                return false;
            }
        }
        return player.horizontalCollision;
    }

    @Redirect(method = {"shouldStopRunSprinting", "canStartSprinting"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSprintingPossible(Z)Z"))
    private boolean checkBedrockSprinting(final LocalPlayer instance, final boolean allowedInShallowWater) {
        if (!ProtocolTranslator.isBedrock()) {
            return this.isSprintingPossible(allowedInShallowWater);
        }
        // Java checks the item's sprint rule when starting a sprint. Bedrock also
        // ends an existing run on the first tick of use, before the server replies.
        if (this.isSlowDueToUsingItem() && !instance.isPassenger() && !instance.getAbilities().flying && !instance.isFallFlying()) {
            return false;
        }
        return !BedrockTerrain.slowingForSneak(instance)
            && this.isSprintingPossible(allowedInShallowWater || instance.isSwimming() || instance.onGround());
    }

}
