/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.raphimc.viabedrock.protocol.model.PlayerFluidInput;
import net.raphimc.viabedrock.protocol.storage.BlockPlacementPredictionTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft {

    @Shadow
    public LocalPlayer player;

    @Shadow
    private int rightClickDelay;

    @WrapOperation(method = {"startAttack", "continueAttack"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void markBlockMiningSwing(final ClientPacketListener listener, final Packet<?> packet, final Operation<Void> original) {
        final var connection = listener.getConnection();
        final HitResult hit = ((Minecraft) (Object) this).hitResult;
        if (hit == null || hit.getType() != HitResult.Type.BLOCK
            || !(packet instanceof net.minecraft.network.protocol.game.ServerboundPunchPacket)
            || !ProtocolTranslator.isBedrock(((IConnection) connection).viaFabricPlus$getTargetVersion())) {
            original.call(listener, packet);
            return;
        }

        // A fast block can defer START by a tick. Its initial punch is still
        // mining, not a missed attack. Scope the marker to this exact send.
        final var channel = connection.channel;
        channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.HELD_MINING_SWING).set(true));
        try {
            original.call(listener, packet);
        } finally {
            channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.HELD_MINING_SWING).set(null));
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void sendLocalFluidInput(final ClientPacketListener listener, final Packet<?> packet,
                                    final Operation<Void> original) {
        final var connection = listener.getConnection();
        if (packet instanceof ServerboundClientTickEndPacket && this.player != null
            && ProtocolTranslator.isBedrock(((IConnection) connection).viaFabricPlus$getTargetVersion())) {
            final var velocity = this.player.getDeltaMovement();
            final var level = this.player.level();
            // Held jump briefly lifts the feet clear of the surface between swimming strokes.
            final double surfaceProbe = this.player.input.keyPresses.jump() ? 0.25D : 0.05D;
            final var belowFeet = BlockPos.containing(this.player.getX(), this.player.getY() - surfaceProbe, this.player.getZ());
            final var fluid = level.getFluidState(belowFeet);
            final boolean waterContact = this.player.isInWater() || !this.player.onGround() && fluid.is(FluidTags.WATER)
                && BedrockTerrain.surfaceContact(fluid.isSource(), fluid.getHeight(level, belowFeet),
                    this.player.getY() - belowFeet.getY(), surfaceProbe);
            final var stack = this.player.getUseItem();
            // Match LocalPlayer's movement input for every active use, including a drawn bow.
            // ViaBedrock scales the move vector and keeps the raw key vector unchanged.
            final boolean usingItem = this.player.isUsingItem() && !this.player.isPassenger();
            final float useSpeed = usingItem ? stack.getOrDefault(DataComponents.USE_EFFECTS, UseEffects.DEFAULT).speedMultiplier() : 1F;
            if (usingItem && this.player.getUseItemRemainingTicks() <= 0
                && (stack.getUseAnimation() == ItemUseAnimation.EAT || stack.getUseAnimation() == ItemUseAnimation.DRINK)) {
                // Java waits for a Java completion event that Bedrock never sends. End only
                // the local slowdown and animation. The server still owns the stack and effects.
                this.player.stopUsingItem();
                this.rightClickDelay = Math.max(this.rightClickDelay, 4);
            }
            final float[] snapshot = {this.player.isSwimming() ? 1 : 0, this.player.isInWater() || this.player.isInLava() ? 1 : 0,
                (float) velocity.x(), (float) velocity.y(), (float) velocity.z(),
                this.player.onClimbable() ? 1 : 0, waterContact ? 1 : 0, useSpeed};
            final double[] riderPosition = this.player.isPassenger()
                ? new double[]{this.player.getX(), this.player.getY(), this.player.getZ()} : null;
            final var vehicle = this.player.getVehicle();
            final var vehicleMotion = vehicle != null && vehicle.getControllingPassenger() == this.player
                ? vehicle.getDeltaMovement() : null;
            final float[] vehicleVelocity = vehicleMotion != null
                ? new float[]{(float) vehicleMotion.x(), (float) vehicleMotion.y(), (float) vehicleMotion.z()} : null;
            // Connection.send queues the packet on the same event loop immediately afterward.
            connection.channel.eventLoop().execute(() -> {
                connection.channel.attr(PlayerFluidInput.KEY).set(snapshot);
                connection.channel.attr(PlayerFluidInput.RIDER_POSITION).set(riderPosition);
                connection.channel.attr(PlayerFluidInput.VEHICLE_VELOCITY).set(vehicleVelocity);
            });
        }
        original.call(listener, packet);
    }
}
