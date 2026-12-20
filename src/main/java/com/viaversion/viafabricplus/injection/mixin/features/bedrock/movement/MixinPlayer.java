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
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.injection.mixin.features.v1_13_2.movement.MixinLivingEntity;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class MixinPlayer extends MixinLivingEntity {

    @Unique
    private int viaFabricPlus$ticksSinceSwimming;

    @Unique
    private int viaFabricPlus$surfaceTicks;

    public MixinPlayer(final EntityType<?> type, final Level world) {
        super(type, world);
    }

    // The Bedrock host applies knockback to the target and continues simulating
    // the attacker's normal input. Java also slows the attacker on a sprint hit.
    @WrapWithCondition(method = "causeExtraKnockback", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private boolean applyJavaAttackFriction(final Player attacker, final Vec3 velocity) {
        return !(attacker instanceof LocalPlayer) || !ProtocolTranslator.isBedrock();
    }

    @WrapWithCondition(method = "causeExtraKnockback", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;setSprinting(Z)V"))
    private boolean applyJavaAttackSprintChange(final Player attacker, final boolean sprinting) {
        return !(attacker instanceof LocalPlayer) || !ProtocolTranslator.isBedrock();
    }

    @ModifyReturnValue(method = "maybeBackOffFromEdge", at = @At("RETURN"))
    private Vec3 stopAtBedrockLedge(final Vec3 allowed, final Vec3 requested) {
        if ((allowed.x != requested.x || allowed.z != requested.z) && (Object) this instanceof LocalPlayer player
            && ProtocolTranslator.isBedrock() && BedrockTerrain.sneakingOnGround(player)) {
            // After a crouched step is shortened at an edge Bedrock starts that
            // axis from rest, even if a new block supports the following step.
            player.setDeltaMovement(BedrockTerrain.ledgeVelocity(requested, allowed, player.getDeltaMovement()));
        }
        return allowed;
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void waitForBedrockTerrain(final Vec3 input, final CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && BedrockTerrain.waitingForChunk(player)) {
            // Pause only travel so teleport acknowledgements and camera updates still run.
            ci.cancel();
        }
    }

    @Redirect(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;containing(DDD)Lnet/minecraft/core/BlockPos;"))
    private BlockPos modifyWaterAbovePosition(double x, double y, double z) {
        if (ProtocolTranslator.isBedrock()) {
            return BlockPos.containing(x, y - 0.9, z);
        } else {
            return BlockPos.containing(x, y, z);
        }
    }

    @WrapWithCondition(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;addDeltaMovement(DDD)V"))
    private boolean preventSwimmingMotionWhenJumping(Player instance, double x, double y, double z) {
        return !ProtocolTranslator.isBedrock() || !instance.isJumping();
    }

    @Inject(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAbilities()Lnet/minecraft/world/entity/player/Abilities;"))
    private void preventJumpingWhenStartedSwimming(Vec3 input, CallbackInfo ci) {
        if (!ProtocolTranslator.isBedrock()) {
            return;
        }

        if ((Object) this instanceof LocalPlayer player) {
            final boolean stroke = player.isJumping() && !player.input.keyPresses.shift()
                && !player.onGround() && !player.isPassenger() && !player.getAbilities().flying && !player.isInLava();
            final int previous = this.viaFabricPlus$surfaceTicks;
            this.viaFabricPlus$surfaceTicks = BedrockTerrain.surfaceDelay(previous, this.isSwimming(), stroke);
            if (stroke && player.isSwimming() && player.isInWater() && player.getDeltaMovement().y > 0
                && BedrockTerrain.finishingStroke(player.getY() - player.blockPosition().getY())
                && player.level().getBlockState(player.blockPosition()).is(Blocks.WATER)
                && player.level().getFluidState(player.blockPosition()).isSource()
                && player.level().getFluidState(player.blockPosition().above()).isEmpty()) {
                // The last stroke still gets water drag, but normal fluid gravity resumes
                // immediately. Count this tick as the first one out of the swimming pose.
                player.setSwimming(false);
                this.viaFabricPlus$surfaceTicks = BedrockTerrain.surfaceDelay(this.viaFabricPlus$surfaceTicks, false, true);
            } else if (stroke && previous > 0 && !this.isSwimming() && player.isInWater()) {
                // Resolve the stroke before travel. Water drag, gravity and the bank impulse still run.
                final Vec3 motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x, 0, motion.z);
            }
        }

        if (this.isSwimming()) {
            this.viaFabricPlus$ticksSinceSwimming++;
        } else {
            this.viaFabricPlus$ticksSinceSwimming = 0;
        }

        if (this.viaFabricPlus$ticksSinceSwimming > 0 && this.viaFabricPlus$ticksSinceSwimming < 10 && ((Player) (Object) this).isJumping()
            && !this.viaFabricPlus$leavingWater()) {
            this.setDeltaMovement(this.getDeltaMovement().x(), 0, this.getDeltaMovement().z());
        }
    }

    @Unique
    private boolean viaFabricPlus$leavingWater() {
        if (!((Object) this instanceof LocalPlayer) || !this.horizontalCollision || !this.isInWater() || this.getDeltaMovement().y <= 0) {
            return false;
        }
        // Test clearance over the lip without moving the player or adding any velocity.
        final Vec3 forward = this.getLookAngle().multiply(1, 0, 1).normalize().scale(0.35);
        return this.level().noCollision(this, this.getBoundingBox().move(forward.x, 0.6, forward.z));
    }

    @Unique
    private boolean viaFabricPlus$startedTickOnFoot;

    @Inject(method = "tick", at = @At("HEAD"))
    private void rememberFlightState(final CallbackInfo ci) {
        this.viaFabricPlus$startedTickOnFoot = (Object) this instanceof LocalPlayer player && !player.getAbilities().flying;
    }

    // The host accepts the climb input immediately, but finishes the takeoff
    // tick with ordinary air acceleration and gravity. Keep the ability itself intact.
    @ModifyExpressionValue(method = {"travel", "getFlyingSpeed"}, at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z"))
    private boolean matchBedrockTakeoff(final boolean flying) {
        if (flying && this.viaFabricPlus$startedTickOnFoot && (Object) this instanceof LocalPlayer player
            && player.input.keyPresses.jump() && !player.isPassenger() && player.isCreative()
            && !player.isInWater() && !player.isInLava() && player.getAbilities().getFlyingSpeed() == 0.05F
            && ProtocolTranslator.isBedrock()) {
            return false;
        }
        return flying;
    }

    @Redirect(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSwimming()Z"))
    private boolean preventSwimmingResurface(Player instance) {
        if (!ProtocolTranslator.isBedrock() || !instance.isSwimming()) {
            return instance.isSwimming();
        }

        // Preserve the vanilla jumpOutOfFluid impulse when pressing against a shore.
        if (instance.isJumping() && this.viaFabricPlus$leavingWater()) {
            return true;
        }

        // An active forward stroke carries its full vertical impulse across the surface.
        if (instance instanceof LocalPlayer player && player.isJumping() && BedrockTerrain.forwardStroke(player.input.keyPresses)) {
            return true;
        }
        final double d = this.getLookAngle().y;
        // TODO: The value used here (0.55) isn't entirely correct, however in most cases it should be fine.
        if (this.level().getFluidState(BlockPos.containing(this.getX(), this.getY() + 0.4, this.getZ())).isEmpty() && d > 0 && d < 0.55) {
            instance.setDeltaMovement(instance.getDeltaMovement().x(), 0, instance.getDeltaMovement().z());
            return false;
        }

        return true;
    }

    @Redirect(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void brakeBedrockFlight(Player instance, Vec3 vec3d, @Local(argsOnly = true) Vec3 input) {
        if (ProtocolTranslator.isBedrock() && input.horizontalDistanceSqr() == 0) {
            if (instance instanceof LocalPlayer && instance.isCreative() && !instance.isInWater() && !instance.isInLava()
                && instance.getAbilities().getFlyingSpeed() == 0.05F) {
                instance.setDeltaMovement(BedrockTerrain.brakeFlight(vec3d));
            } else {
                instance.setDeltaMovement(new Vec3(0, vec3d.y, 0));
            }
        } else {
            instance.setDeltaMovement(vec3d);
        }
    }

}
