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
import com.viaversion.viafabricplus.util.bedrock.BedrockAddonBlockRender;
import com.viaversion.viafabricplus.util.bedrock.BedrockTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.raphimc.viabedrock.protocol.model.FluidItemHit;
import net.raphimc.viabedrock.protocol.storage.BlockPlacementPredictionTracker;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MixinMultiPlayerGameMode {

    @Shadow @Final
    private ClientPacketListener connection;

    @Shadow @Final
    private Minecraft minecraft;

    @Shadow
    private BlockPos destroyBlockPos;

    @Shadow
    private float destroyProgress;

    @Shadow
    private boolean isDestroying;

    @Shadow
    private int destroyDelay;

    @Shadow
    protected abstract boolean sameDestroyTarget(BlockPos pos);

    @Unique
    private int viaFabricPlus$deferredTicks;

    @Unique
    private BlockPos viaFabricPlus$finishingBreak;

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void debounceBedrockMiningEdge(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
        final int deferred = this.viaFabricPlus$deferredTicks;
        this.viaFabricPlus$deferredTicks = 0;
        final LocalPlayer player = this.minecraft.player;
        if (!this.isDestroying || this.destroyBlockPos.distManhattan(pos) != 1
            || !this.viaFabricPlus$canPauseBreak(player)) {
            return;
        }
        // A crouched strafe can carry the crosshair just over the seam for several
        // ticks. Pause local progress and keep the existing server break until aim returns.
        final var keys = player.input.keyPresses;
        if (player.isCrouching() && keys.left() != keys.right() && this.minecraft.options.keyAttack.isDown()
            && this.minecraft.hitResult instanceof BlockHitResult hit && pos.equals(hit.getBlockPos())
            && BedrockTerrain.crossedMiningSeam(this.destroyBlockPos, hit)) {
            if (deferred < 10) {
                this.viaFabricPlus$deferredTicks = deferred + 1;
                cir.setReturnValue(false);
            }
            return;
        }
        if (deferred > 0) {
            return;
        }
        // When crouched above a seam, even the change in eye height can
        // move the cursor onto the next top face for one tick.
        final boolean crouchedAbove = player.isCrouching() && direction == Direction.UP
            && this.destroyBlockPos.getY() == pos.getY() && pos.getY() + 1D <= player.getY() + 1E-5D;
        if (crouchedAbove || keys.left() != keys.right() || this.destroyProgress >= 0.8F) {
            this.viaFabricPlus$deferredTicks = 1;
            cir.setReturnValue(false);
        }
    }

    @Unique
    private boolean viaFabricPlus$canPauseBreak(final LocalPlayer player) {
        return this.isDestroying && this.destroyProgress > 0F && this.destroyDelay <= 0
            && player != null && !player.getAbilities().instabuild && ProtocolTranslator.isBedrock()
            && this.sameDestroyTarget(this.destroyBlockPos) && player.isWithinBlockInteractionRange(this.destroyBlockPos, 0D)
            && !player.level().getBlockState(this.destroyBlockPos).isAir();
    }

    @Inject(method = "getDestroyStage", at = @At("HEAD"), cancellable = true)
    private void showFinalBedrockCrack(final CallbackInfoReturnable<Integer> cir) {
        if (this.viaFabricPlus$finishingBreak != null) {
            cir.setReturnValue(9);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void checkBedrockBreakConfirmation(final CallbackInfo ci) {
        final BlockPos pos = this.viaFabricPlus$finishingBreak;
        if (pos != null && (this.destroyDelay <= 0 || this.minecraft.level == null || this.minecraft.level.getBlockState(pos).isAir())) {
            this.viaFabricPlus$clearMiningState();
        }
    }

    @Inject(method = "stopDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void pauseBriefBedrockMiss(final CallbackInfo ci) {
        // A miss reaches stopDestroyBlock directly. Do not extend an existing
        // pause. Always honour a real release or a switch to an entity.
        if (this.viaFabricPlus$deferredTicks == 0 && this.destroyProgress >= 0.8F
            && this.minecraft.options.keyAttack.isDown() && this.minecraft.gui.screen() == null
            && this.minecraft.hitResult != null && this.minecraft.hitResult.getType() == HitResult.Type.MISS
            && this.viaFabricPlus$canPauseBreak(this.minecraft.player)) {
            this.viaFabricPlus$deferredTicks = 1;
            ci.cancel();
            return;
        }
        this.viaFabricPlus$clearMiningState();
    }

    @Inject(method = "startDestroyBlock", at = @At("HEAD"))
    private void resetBedrockMining(final CallbackInfoReturnable<Boolean> cir) {
        this.viaFabricPlus$clearMiningState();
    }

    @Unique
    private void viaFabricPlus$clearMiningState() {
        this.viaFabricPlus$deferredTicks = 0;
        if (this.viaFabricPlus$finishingBreak != null && this.minecraft.player != null && this.minecraft.level != null) {
            this.minecraft.level.destroyBlockProgress(this.minecraft.player.getId(), this.viaFabricPlus$finishingBreak, -1);
        }
        this.viaFabricPlus$finishingBreak = null;
    }

    @Inject(method = "destroyBlock", cancellable = true, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;playerWillDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private void waitForBedrockBreak(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
        final var connection = this.connection.getConnection();
        if (!ProtocolTranslator.isBedrock(((IConnection) connection).viaFabricPlus$getTargetVersion())
            || this.minecraft.gameMode == null || this.minecraft.gameMode.getPlayerMode().isCreative() || this.minecraft.level == null) {
            return;
        }
        final var predictions = this.minecraft.level.getBlockStatePredictionHandler();
        if (!predictions.isPredicting()) {
            return;
        }

        // Vanilla has validated the target. Complete its input action, but leave the block,
        // collision and break effects to the host. Instant breaks still send START only.
        // Keep the last crack during the ordinary cooldown, without predicting air or
        // delaying the host's confirmation. Instant breaks have no crack sequence.
        if (this.destroyProgress >= 1F) {
            this.viaFabricPlus$finishingBreak = pos.immutable();
        }
        final int sequence = predictions.currentSequence();
        final var channel = connection.channel;
        channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.DEFERRED_BREAK_SEQUENCE).set(sequence));
        cir.setReturnValue(true);
    }

    @WrapOperation(method = "performUseItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;useWithoutItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult passThroughBedrockTerrain(final BlockState state, final Level level, final Player player,
                                                        final BlockHitResult hit, final Operation<InteractionResult> original) {
        if (BedrockAddonBlockRender.isTerrainCarrier(state)
            && ProtocolTranslator.isBedrock(((IConnection) this.connection.getConnection()).viaFabricPlus$getTargetVersion())) {
            // Preserve the Bedrock block transaction and let Java try the held item as usual.
            return InteractionResult.PASS;
        }
        return original.call(state, level, player, hit);
    }

    // BucketItem removes the source during Java prediction. Capture its hit before that happens.
    @Inject(method = "lambda$useItem$0", at = @At("HEAD"))
    private void captureBucketPickup(final InteractionHand hand, final Player player,
                                     final MutableObject<InteractionResult> result, final int sequence,
                                     final CallbackInfoReturnable<Packet<?>> cir) {
        if (hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).is(Items.BUCKET)
            && ProtocolTranslator.isBedrock(((IConnection) this.connection.getConnection()).viaFabricPlus$getTargetVersion())) {
            final BlockHitResult hit = this.viaFabricPlus$bucketSource(player);
            if (hit != null) {
                this.viaFabricPlus$rememberHit(hit, sequence, true);
            }
        }
    }

    @Unique
    private BlockHitResult viaFabricPlus$bucketSource(final Player player) {
        final var start = player.getEyePosition();
        final var end = start.add(player.getViewVector(1F).scale(player.blockInteractionRange()));
        final var hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        return hit.getType() == HitResult.Type.BLOCK && player.level().getFluidState(hit.getBlockPos()).isSource() ? hit : null;
    }

    @Inject(method = "lambda$useItem$0", at = @At("RETURN"))
    private void captureBoatPlacement(final InteractionHand hand, final Player player,
                                      final MutableObject<InteractionResult> result, final int sequence,
                                      final CallbackInfoReturnable<Packet<?>> cir) {
        if (!result.getValue().consumesAction() || hand != InteractionHand.MAIN_HAND
            || !(player.getItemInHand(hand).getItem() instanceof BoatItem)
            || !ProtocolTranslator.isBedrock(((IConnection) this.connection.getConnection()).viaFabricPlus$getTargetVersion())) {
            return;
        }
        if (player.pick(player.blockInteractionRange(), 1F, true) instanceof BlockHitResult hit
            && hit.getType() == HitResult.Type.BLOCK) {
            this.viaFabricPlus$rememberHit(hit, sequence, false);
        }
    }

    @Unique
    private void viaFabricPlus$rememberHit(final BlockHitResult hit, final int sequence, final boolean pickup) {
        final var pos = hit.getBlockPos();
        final var click = hit.getLocation();
        final double[] snapshot = {sequence, pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().get3DDataValue(),
            click.x() - pos.getX(), click.y() - pos.getY(), click.z() - pos.getZ(), pickup ? 1 : 0};
        final var channel = this.connection.getConnection().channel;
        channel.eventLoop().execute(() -> channel.attr(FluidItemHit.HIT).set(snapshot));
    }

    @Inject(method = "lambda$useItemOn$0", at = @At("RETURN"))
    private void skipFluidUseOnFallback(final MutableObject<InteractionResult> result, final LocalPlayer player,
                                       final InteractionHand hand, final BlockHitResult hit, final int sequence,
                                       final CallbackInfoReturnable<Packet<?>> cir) {
        if (result.getValue() != InteractionResult.PASS || hand != InteractionHand.MAIN_HAND
            || !ProtocolTranslator.isBedrock(((IConnection) this.connection.getConnection()).viaFabricPlus$getTargetVersion())) {
            return;
        }
        // Java may click a solid block behind water before trying the fluid-aware item use.
        if (player.getItemInHand(hand).getItem() instanceof BoatItem
            || player.getItemInHand(hand).is(Items.BUCKET) && this.viaFabricPlus$bucketSource(player) != null) {
            final var channel = this.connection.getConnection().channel;
            channel.eventLoop().execute(() -> channel.attr(FluidItemHit.SKIP_USE_ON).set(sequence));
        }
    }

}
