/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockAddonBlockRender;
import com.viaversion.viafabricplus.util.bedrock.BedrockBridge;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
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
    private boolean viaFabricPlus$miningUnderside;

    @Unique
    private int viaFabricPlus$deferredTicks;

    @Unique
    private int viaFabricPlus$fastClickTick;

    @Unique
    private BlockPos viaFabricPlus$fastClickTarget;

    // Vanilla keeps the last position and tool after ABORT and STOP. Reusing
    // that target without a live break advances cracks without sending START.
    // Use vanilla's normal start branch after the cooldown and creative checks.
    @ModifyExpressionValue(method = "continueDestroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;sameDestroyTarget(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean requireActiveBedrockBreak(final boolean sameTarget) {
        return sameTarget && (this.isDestroying || !ProtocolTranslator.isBedrock());
    }

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void debounceBedrockMiningEdge(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
        final int deferred = this.viaFabricPlus$deferredTicks;
        this.viaFabricPlus$deferredTicks = 0;
        final LocalPlayer player = this.minecraft.player;
        if (player != null && this.viaFabricPlus$fastClickTarget != null) {
            // continueDestroyBlock alone can reuse a stale target after ABORT
            // without sending START. Re-enter vanilla start with the current hit.
            cir.setReturnValue(player.tickCount != this.viaFabricPlus$fastClickTick
                && ((MultiPlayerGameMode) (Object) this).startDestroyBlock(pos, direction));
            return;
        }
        // The eye drops as crouch begins. A diagonal ray can briefly cross
        // both horizontal boundaries of a bottom face in a single frame.
        if (deferred == 0 && this.viaFabricPlus$miningUnderside && player != null && player.isCrouching()
            && this.minecraft.options.keyAttack.isDown() && this.minecraft.gui.screen() == null
            && this.minecraft.hitResult instanceof BlockHitResult edge && pos.equals(edge.getBlockPos())
            && this.viaFabricPlus$canPauseBreak(player) && BedrockTerrain.crossedUndersideEdge(this.destroyBlockPos, edge)) {
            this.viaFabricPlus$deferredTicks = 1;
            cir.setReturnValue(false);
            return;
        }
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

    @Inject(method = "tick", at = @At("HEAD"))
    private void checkBedrockBreakConfirmation(final CallbackInfo ci) {
        // Bedrock can finish a fast block on START before Java reaches STOP.
        // End the old target before the raycast can start on the block behind it.
        if (this.isDestroying && this.minecraft.level != null && this.minecraft.player != null
            && ProtocolTranslator.isBedrock() && this.minecraft.level.getBlockState(this.destroyBlockPos).isAir()) {
            ((MultiPlayerGameMode) (Object) this).stopDestroyBlock();
            if (this.minecraft.options.keyAttack.isDown()) {
                this.destroyDelay = 5;
            }
        }
    }

    @Inject(method = "stopDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void pauseBriefBedrockMiss(final CallbackInfo ci) {
        // A miss reaches stopDestroyBlock directly. Do not extend an existing
        // pause. Always honour a real release or a switch to an entity.
        if (this.viaFabricPlus$deferredTicks == 0 && (this.destroyProgress >= 0.8F
            || this.viaFabricPlus$miningUnderside && this.minecraft.player != null && this.minecraft.player.isCrouching())
            && this.minecraft.options.keyAttack.isDown() && this.minecraft.gui.screen() == null
            && this.minecraft.hitResult != null && this.minecraft.hitResult.getType() == HitResult.Type.MISS
            && this.viaFabricPlus$canPauseBreak(this.minecraft.player)) {
            this.viaFabricPlus$deferredTicks = 1;
            ci.cancel();
            return;
        }
        this.viaFabricPlus$clearMiningState();
    }

    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void resetBedrockMining(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
        final LocalPlayer player = this.minecraft.player;
        final boolean continuing = player != null && pos.equals(this.viaFabricPlus$fastClickTarget)
            && player.tickCount - this.viaFabricPlus$fastClickTick == 1;
        this.viaFabricPlus$clearMiningState();
        this.viaFabricPlus$miningUnderside = direction == Direction.DOWN && ProtocolTranslator.isBedrock();
        if (!continuing && !this.isDestroying && player != null && !player.getAbilities().instabuild && ProtocolTranslator.isBedrock()) {
            // On two-tick blocks the host can finish before an immediate release
            // arrives. Require held input next tick, never queue a delayed attack.
            final float speed = player.level().getBlockState(pos).getDestroyProgress(player, player.level(), pos);
            if (speed >= 0.5F && speed < 1F) {
                this.viaFabricPlus$fastClickTarget = pos.immutable();
                this.viaFabricPlus$fastClickTick = player.tickCount;
                cir.setReturnValue(false);
            }
        }
    }

    @Unique
    private void viaFabricPlus$clearMiningState() {
        this.viaFabricPlus$miningUnderside = false;
        this.viaFabricPlus$fastClickTarget = null;
        this.viaFabricPlus$deferredTicks = 0;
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

        final int sequence = predictions.currentSequence();
        final var channel = connection.channel;
        // A completed survival STOP uses vanilla prediction immediately. The
        // translator retains the original state for rollback until Bedrock confirms.
        // Instant breaks have no STOP. Keep sensitive blocks and footing on the host.
        final LocalPlayer player = this.minecraft.player;
        if (player != null && BedrockTerrain.predictCompletedBreak(this.destroyProgress,
            this.minecraft.level.getBlockState(pos), pos, player.getBoundingBox())) {
            channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.COMPLETED_BREAK_SEQUENCE).set(sequence));
            return;
        }
        channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.DEFERRED_BREAK_SEQUENCE).set(sequence));
        cir.setReturnValue(true);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void checkTowerSupport(final CallbackInfo ci) {
        final LocalPlayer player = this.minecraft.player;
        if (player == null || this.minecraft.level == null || !ProtocolTranslator.isBedrock()) return;
        final BedrockBridge.Tower tower = ((IBlockStatePredictionHandler) this.minecraft.level.getBlockStatePredictionHandler()).viaFabricPlus$tower();
        final BlockPos support = tower.awaitingFloor(player.tickCount, player.blockPosition());
        if (support == null) return;
        final BlockState state = player.level().getBlockState(support);
        if (!state.isCollisionShapeFullBlock(player.level(), support)) return;
        tower.confirm();

        // The player already cleared this block when placing it. A normal
        // step-height limit can leave the legs inside it and trigger Java's
        // sideways escape impulse before the next movement tick.
        final double depth = tower.landingDepth(player.position(), player.getDeltaMovement());
        if (depth > 0D && !player.isPassenger() && !player.noPhysics && !player.getAbilities().flying
            && !player.isFallFlying() && !player.isInWater() && !player.isInLava() && !player.onClimbable()
            && player.level().noCollision(player, player.getBoundingBox().move(0D, depth, 0D))) {
            player.setPos(player.getX(), support.getY() + 1D, player.getZ());
            // A descending player has landed on this full collision shape.
            // Let vanilla process held jump with its existing cooldown.
            if (player.getDeltaMovement().y < 0D) player.setOnGround(true);
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void waitForTowerAck(final LocalPlayer player, final InteractionHand hand, final BlockHitResult hit,
                                 final CallbackInfoReturnable<InteractionResult> cir) {
        if (hand == InteractionHand.MAIN_HAND && hit.getDirection() == Direction.UP && this.minecraft.options.keyJump.isDown()
            && player.getMainHandItem().getItem() instanceof BlockItem && ProtocolTranslator.isBedrock()
            && ((IBlockStatePredictionHandler) this.minecraft.level.getBlockStatePredictionHandler()).viaFabricPlus$tower().pendingAt(hit.getBlockPos())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @WrapOperation(method = "performUseItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult handleBedrockPlacement(final ItemStack stack, final UseOnContext context, final Operation<InteractionResult> original) {
        if (!(context.getPlayer() instanceof LocalPlayer player) || context.getHand() != InteractionHand.MAIN_HAND
            || !(stack.getItem() instanceof BlockItem item) || !ProtocolTranslator.isBedrock()) {
            return original.call(stack, context);
        }
        if (!player.hasInfiniteMaterials() && context.getClickedFace() == Direction.UP
            && this.minecraft.options.keyJump.isDown() && player.getDeltaMovement().horizontalDistanceSqr() < 1E-6D) {
            final BlockPos above = context.getClickedPos().above();
            final var predictions = this.minecraft.level.getBlockStatePredictionHandler();
            final var tower = ((IBlockStatePredictionHandler) predictions).viaFabricPlus$tower();
            if ((above.equals(player.blockPosition().below()) || tower.retryAbove(above, player.position()))
                && BedrockBridge.towerCell(player.level().getBlockState(above))
                && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(player.level(), above)) {
                final BlockPos support = context.getClickedPos();
                if (predictions.isPredicting() && player.getDeltaMovement().y >= 0D
                    && player.level().getBlockState(support).isCollisionShapeFullBlock(player.level(), support)
                    && (tower.canPredict(support, player.tickCount)
                        || (tower.canStartPrediction(above) && this.viaFabricPlus$predictFirstFloor(player, item, support)))) {
                    final InteractionResult result = original.call(stack, context);
                    if (result instanceof InteractionResult.Success) {
                        if (player.level().getBlockState(above).is(item.getBlock())) {
                            tower.placed(above, player.tickCount, predictions.currentSequence());
                        }
                        this.viaFabricPlus$markBuildSwing();
                    }
                    return result;
                }
                tower.placed(above, player.tickCount, 0);
                this.viaFabricPlus$markBuildSwing();
                return InteractionResult.SUCCESS;
            }
        }
        final InteractionResult result = original.call(stack, context);
        if (result instanceof InteractionResult.Success) {
            this.viaFabricPlus$markBuildSwing();
        }
        return result;
    }

    @Unique
    private boolean viaFabricPlus$predictFirstFloor(final LocalPlayer player, final BlockItem item, final BlockPos support) {
        // A round trip before the first floor can put the next jump several
        // ticks behind the host. Use the normal local block and item prediction
        // for a vertical stack of ordinary solid blocks, including its rollback.
        return BedrockBridge.plainTowerBlock(item.getBlock()) && this.minecraft.options.keyUse.isDown()
            && (BedrockBridge.straightDown(player.getXRot(), player.getDeltaMovement())
                || player.horizontalCollision && player.getXRot() >= 75F)
            && player.mayBuild() && !player.isPassenger() && !player.getAbilities().flying
            && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.isFallFlying()
            && !BedrockBridge.mayHaveDenyBlock(player.level().getChunkAt(support), support);
    }

    @Unique
    private void viaFabricPlus$markBuildSwing() {
        // A host-only placement has no local block change. Track the
        // accepted item use independently of terrain and inventory prediction.
        final var predictions = this.minecraft.level.getBlockStatePredictionHandler();
        if (predictions.isPredicting()) {
            final int sequence = predictions.currentSequence();
            final var channel = this.connection.getConnection().channel;
            channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.BUILD_SWING_SEQUENCE).set(sequence));
        }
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
