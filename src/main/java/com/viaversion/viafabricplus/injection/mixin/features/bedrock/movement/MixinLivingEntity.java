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
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockRemotePlayerRespawn;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.Vec3;
import net.raphimc.viabedrock.protocol.model.PlayerFluidInput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity implements BedrockTerrain.ShoreJump {

    // Bedrock ends a glide on contact. Check again before the next step in case
    // delayed actor metadata restored the airborne flag after we landed.
    @Inject(method = "travel", at = {@At("HEAD"), @At("RETURN")})
    private void stopGlidingOnLanding(final Vec3 input, final CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && player.onGround() && player.isFallFlying()
            && !player.isPassenger() && !player.getAbilities().flying && ProtocolTranslator.isBedrock()) {
            player.stopFallFlying();
            final Vec3 velocity = player.getDeltaMovement();
            // Like travelInAir, keep downward momentum for the next ground check.
            // Leave fluid motion, jumps and bounces alone.
            if (velocity.y == 0D && !player.isInLiquid()) {
                player.setDeltaMovement(velocity.x, -player.getGravity() * 0.98F, velocity.z);
            }
        }
    }

    @ModifyExpressionValue(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;getFrictionInfluencedSpeed(F)F"))
    private float matchBedrockSoulSandAcceleration(final float speed) {
        if ((Object) this instanceof LocalPlayer player && ProtocolTranslator.isBedrock() && player.onGround()
            && !player.getAbilities().flying && !player.isPassenger()
            && player.level().getBlockState(BedrockTerrain.groundBelowCentre(player.position())).is(Blocks.SOUL_SAND)) {
            final var boots = player.getItemBySlot(EquipmentSlot.FEET);
            final int soulSpeed = boots.isEmpty() ? 0 : player.level().registryAccess().get(Enchantments.SOUL_SPEED)
                .map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment, boots)).orElse(0);
            return BedrockTerrain.soulSandAcceleration(speed, soulSpeed, (float) player.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY));
        }
        return speed;
    }

    @ModifyArg(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"), index = 1)
    private Vec3 matchBedrockHorizontalInput(final Vec3 input) {
        if ((input.x == 0D && input.z == 0D) || !((Object) this instanceof LocalPlayer player) || !ProtocolTranslator.isBedrock()) {
            return input;
        }
        if (BedrockTerrain.slowingForSneak(player)) {
            return BedrockTerrain.horizontalInput(input, player.getAttributeValue(Attributes.SNEAKING_SPEED));
        }
        if (input.x != 0D && input.z != 0D && !player.isPassenger() && !player.isInWater() && !player.isInLava()
            && !player.onClimbable() && !player.isFallFlying()) {
            return BedrockTerrain.horizontalInput(input);
        }
        return input;
    }

    // Preserve small lateral velocities between contacts, including at a wet ledge.
    @ModifyConstant(method = "aiStep", constant = @Constant(doubleValue = 9.0E-6D))
    private double retainLedgeMomentum(final double cutoff) {
        if ((Object) this instanceof LocalPlayer player && ProtocolTranslator.isBedrock()
            && player.horizontalCollision && player.input.keyPresses.forward() && player.input.keyPresses.jump()
            && !player.isPassenger() && !player.isInLava() && !player.getAbilities().flying
            && !player.isFallFlying() && !player.onClimbable()) {
            return 0D;
        }
        return cutoff;
    }

    // Recover the original Y after the vanilla dead zone, before applying the next stroke.
    @ModifyArg(method = "aiStep", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"), index = 1)
    private double retainStrokeMomentum(final double vertical) {
        if (vertical == 0D && (Object) this instanceof LocalPlayer player && ProtocolTranslator.isBedrock()
            && player.input.keyPresses.jump() && !player.isPassenger() && !player.getAbilities().flying
            && !player.isInLava() && !player.isFallFlying() && !player.onClimbable()
            && (player.isInWater() || player.level().getFluidState(player.blockPosition()).is(FluidTags.WATER)
                || player.level().getFluidState(player.blockPosition().below()).is(FluidTags.WATER))) {
            return player.getDeltaMovement().y;
        }
        return vertical;
    }

    @Unique
    private boolean viaFabricPlus$shoreJump;

    @Override
    public boolean viaFabricPlus$waitingForShoreJump() {
        return this.viaFabricPlus$shoreJump && this.noJumpDelay > 0;
    }

    @Shadow
    private int noJumpDelay;

    @Inject(method = "travelInAir", at = @At("RETURN"))
    private void stopBedrockDiveAtBank(final Vec3 input, final CallbackInfo ci) {
        if (!((Object) this instanceof LocalPlayer player) || !player.horizontalCollision || player.onGround()
            || !player.isJumping() || !player.isSprinting() || player.isPassenger() || player.getAbilities().flying
            || player.getDeltaMovement().y >= 0 || !ProtocolTranslator.isBedrock()
            || !BedrockTerrain.approachingBank(player.input.keyPresses, player.getLookAngle().y)) {
            return;
        }
        final var feet = player.blockPosition();
        // On a sprinting return to the surface, stop the dive at a clear lip.
        // The next water stroke and vanilla jumpOutOfFluid still provide all upward motion.
        if (BedrockTerrain.reenteringWater(player.yo - feet.getY(), player.getY() - feet.getY())
            && player.level().getBlockState(feet).is(Blocks.WATER) && player.level().getFluidState(feet).isSource()
            && player.level().getFluidState(feet.above()).isEmpty()) {
            final Vec3 forward = player.getLookAngle().multiply(1, 0, 1).normalize().scale(0.35);
            if (!player.level().noCollision(player, player.getBoundingBox().move(forward.x, feet.getY() + 1D - player.getY(), forward.z))) {
                return;
            }
            final Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, 0, motion.z);
        }
    }

    @Inject(method = "jumpOutOfFluid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private void spaceBedrockShoreJumps(final double y, final CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && player.isInWater() && player.isJumping() && ProtocolTranslator.isBedrock()) {
            // Allow the shore impulse to land before repeating a held jump. Releasing jump clears this timer.
            this.viaFabricPlus$shoreJump = true;
            this.noJumpDelay = Math.max(this.noJumpDelay, 14);
        }
    }

    @Shadow
    public abstract @Nullable MobEffectInstance getEffect(final Holder<MobEffect> effect);

    @Inject(method = "tick", at = @At("HEAD"))
    private void resetRemoteBedrockPlayerDeathTime(final CallbackInfo ci) {
        final LivingEntity entity = (LivingEntity) (Object) this;
        if (BedrockRemotePlayerRespawn.shouldResetDeathTime(
                ProtocolTranslator.isBedrock(), entity instanceof RemotePlayer, entity.getHealth(), entity.deathTime)) {
            entity.deathTime = 0;
        }
    }

    @Inject(method = "jumpFromGround", at = @At("RETURN"))
    private void recordBedrockTakeoff(final CallbackInfo ci) {
        this.viaFabricPlus$shoreJump = false;
        if ((Object) this instanceof LocalPlayer player && player.onGround() && player.getDeltaMovement().y() > 0) {
            final var connection = player.connection.getConnection();
            if (ProtocolTranslator.isBedrock(((IConnection) connection).viaFabricPlus$getTargetVersion())) {
                connection.channel.eventLoop().execute(() -> connection.channel.attr(PlayerFluidInput.GROUNDED_JUMP).set(true));
            }
        }
    }

    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;handleOnClimbable(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 matchBedrockLadderEntry(final LivingEntity entity, final Vec3 incoming, final Operation<Vec3> original) {
        final Vec3 movement = original.call(entity, incoming);
        if (!(entity instanceof LocalPlayer player) || !ProtocolTranslator.isBedrock()
            || !player.getInBlockState().is(Blocks.LADDER) || player.getAbilities().flying || player.isPassenger()
            || player.isInWater() || player.isInLava() || player.isShiftKeyDown()) {
            return movement;
        }
        // The host carries momentum into the ladder face. Keep Java's limit
        // along the wall and let normal collision resolution stop the player.
        final var facing = player.getInBlockState().getValue(LadderBlock.FACING);
        final var axis = facing.getAxis();
        if (incoming.get(axis) * facing.getAxisDirection().getStep() >= 0D) {
            return movement;
        }
        final Vec3 entry = movement.with(axis, incoming.get(axis));
        return player.onGround() && player.isJumping() && entry.y > 0.2D
            ? new Vec3(entry.x, 0.2D, entry.z) : entry;
    }

    @ModifyArg(method = "handleOnClimbable", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"), index = 1)
    private double matchBedrockLadderDescent(final double limit) {
        if ((Object) this instanceof LocalPlayer player && ProtocolTranslator.isBedrock()
            && player.getInBlockState().is(Blocks.LADDER) && !player.getAbilities().flying
            && !player.isPassenger() && !player.isInWater() && !player.isInLava()) {
            return BedrockTerrain.ladderVerticalLimit(player.isJumping() && !player.isShiftKeyDown() && !player.onGround());
        }
        return limit;
    }

    @WrapOperation(method = "travelInAir", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private void keepBedrockLadderAscentSpeed(final LivingEntity entity, final double x, double y, final double z,
                                             final Operation<Void> original, @Local(ordinal = 1) final Vec3 movement) {
        if (entity instanceof LocalPlayer player && ProtocolTranslator.isBedrock()
            && (player.horizontalCollision || player.input.keyPresses.jump())
            && player.getInBlockState().is(Blocks.LADDER) && this.getEffect(MobEffects.LEVITATION) == null) {
            // Bedrock retains the ladder climb velocity between ticks.
            y = movement.y;
        }
        original.call(entity, x, y, z);
    }

    @Redirect(method = "getFluidFallingAdjustedMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSprinting()Z"))
    private boolean changeFluidGravityCondition(LivingEntity instance) {
        return ProtocolTranslator.isBedrock() ? instance.isSwimming() : instance.isSprinting();
    }

    @Inject(method = "getFluidFallingAdjustedMovement", at = @At("HEAD"), cancellable = true)
    private void applyLevitationVelocity(double baseGravity, boolean isFalling, Vec3 movement, CallbackInfoReturnable<Vec3> ci) {
        final MobEffectInstance effect = this.getEffect(MobEffects.LEVITATION);
        if (ProtocolTranslator.isBedrock() && effect != null) {
            ci.setReturnValue(new Vec3(movement.x, movement.y + (((effect.getAmplifier() + 1) * 0.05) - movement.y) * 0.2, movement.z));
        }
    }

}
