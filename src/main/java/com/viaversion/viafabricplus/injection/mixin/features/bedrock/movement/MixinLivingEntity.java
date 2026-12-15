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
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockRemotePlayerRespawn;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.raphimc.viabedrock.protocol.model.PlayerFluidInput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity implements BedrockTerrain.ShoreJump {

    @Unique
    private boolean viaFabricPlus$shoreJump;

    @Override
    public boolean viaFabricPlus$waitingForShoreJump() {
        return this.viaFabricPlus$shoreJump && this.noJumpDelay > 0;
    }

    @Shadow
    private int noJumpDelay;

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
