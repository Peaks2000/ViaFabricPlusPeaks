/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.raphimc.viabedrock.protocol.model.BoatPlacement;
import net.raphimc.viabedrock.protocol.storage.BlockPlacementPredictionTracker;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MixinMultiPlayerGameMode {

    @Shadow @Final
    private ClientPacketListener connection;

    @Shadow @Final
    private Minecraft minecraft;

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
        final int sequence = predictions.currentSequence();
        final var channel = connection.channel;
        channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.DEFERRED_BREAK_SEQUENCE).set(sequence));
        cir.setReturnValue(true);
    }

    @Inject(method = "lambda$useItem$0", at = @At("RETURN"))
    private void captureBoatPlacement(final InteractionHand hand, final Player player,
                                      final MutableObject<InteractionResult> result, final int sequence,
                                      final CallbackInfoReturnable<Packet<?>> cir) {
        if (!result.getValue().consumesAction() || !this.viaFabricPlus$isBedrockBoat(player, hand)) {
            return;
        }
        if (player.pick(player.blockInteractionRange(), 1F, true) instanceof BlockHitResult hit
            && hit.getType() == HitResult.Type.BLOCK) {
            final var pos = hit.getBlockPos();
            final var click = hit.getLocation();
            final double[] snapshot = {sequence, pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().get3DDataValue(),
                click.x() - pos.getX(), click.y() - pos.getY(), click.z() - pos.getZ()};
            final var channel = this.connection.getConnection().channel;
            channel.eventLoop().execute(() -> channel.attr(BoatPlacement.HIT).set(snapshot));
        }
    }

    @Inject(method = "lambda$useItemOn$0", at = @At("RETURN"))
    private void skipBoatUseOnFallback(final MutableObject<InteractionResult> result, final LocalPlayer player,
                                       final InteractionHand hand, final BlockHitResult hit, final int sequence,
                                       final CallbackInfoReturnable<Packet<?>> cir) {
        if (result.getValue() == InteractionResult.PASS && this.viaFabricPlus$isBedrockBoat(player, hand)) {
            // Java may click the solid block behind water before BoatItem's fluid-aware use.
            final var channel = this.connection.getConnection().channel;
            channel.eventLoop().execute(() -> channel.attr(BoatPlacement.SKIP_USE_ON).set(sequence));
        }
    }

    @Unique
    private boolean viaFabricPlus$isBedrockBoat(final Player player, final InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).getItem() instanceof BoatItem
            && ProtocolTranslator.isBedrock(((IConnection) this.connection.getConnection()).viaFabricPlus$getTargetVersion());
    }

}
