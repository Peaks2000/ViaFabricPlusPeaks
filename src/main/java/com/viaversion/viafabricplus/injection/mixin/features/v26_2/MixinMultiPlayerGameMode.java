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

package com.viaversion.viafabricplus.injection.mixin.features.v26_2;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.raphimc.viabedrock.protocol.storage.BlockPlacementPredictionTracker;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MultiPlayerGameMode.class)
public abstract class MixinMultiPlayerGameMode {

    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapOperation(method = "startPrediction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/prediction/PredictiveAction;predict(I)Lnet/minecraft/network/protocol/Packet;"))
    private Packet<?> recordBedrockUse(final PredictiveAction action, final int sequence, final Operation<Packet<?>> original,
                                       @Local final BlockStatePredictionHandler predictions) {
        final LocalPlayer player = this.minecraft.player;
        final boolean wasUsingItem = player != null && player.isUsingItem();
        final Packet<?> packet = original.call(action, sequence);
        if (packet instanceof ServerboundUseItemPacket use && use.hand() == InteractionHand.MAIN_HAND
            && use.sequence() == sequence && predictions.isPredicting() && player != null) {
            final BlockPos target = ((IBlockStatePredictionHandler) predictions).viaFabricPlus$firstChangedBlock(sequence);
            if (target != null) {
                final var state = player.level().getBlockState(target);
                final var listener = this.minecraft.getConnection();
                if ((state.is(Blocks.WATER) || state.is(Blocks.LAVA)) && listener != null
                    && ProtocolTranslator.isBedrock(((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion())) {
                    final var channel = listener.getConnection().channel;
                    final int[] hint = {sequence, target.getX(), target.getY(), target.getZ()};
                    channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.BUCKET_POUR).set(hint));
                }
            }
        }
        if (packet instanceof ServerboundUseItemOnPacket use && use.hand() == InteractionHand.MAIN_HAND
            && use.sequence() == sequence && predictions.isPredicting()) {
            final var listener = this.minecraft.getConnection();
            if (listener != null && ProtocolTranslator.isBedrock(((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion())) {
                final var channel = listener.getConnection().channel;
                final BlockPos target = ((IBlockStatePredictionHandler) predictions).viaFabricPlus$firstChangedBlock(sequence);
                if (target != null) {
                    // Preserve the state Java actually placed, including orientation. The next
                    // click can use it as support before the first Bedrock update arrives.
                    if (player != null) {
                        final int state = Block.getId(player.level().getBlockState(target));
                        final int[] hint = {sequence, target.getX(), target.getY(), target.getZ(), state};
                        channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.PLACED_STATE).set(hint));
                    }
                    return packet;
                }
                // Plantable food can start eating inside Java's block interaction. Bedrock needs
                // a single item use instead. A successful planting keeps its original block packet.
                if (player != null && !wasUsingItem && player.isUsingItem() && player.getUsedItemHand() == use.hand()
                    && player.getUseItem().getUseAnimation() == ItemUseAnimation.EAT) {
                    return new ServerboundUseItemPacket(use.hand(), sequence, player.getYRot(), player.getXRot());
                }
                // A chest interaction has no placement to wait for. Queue the hint before its
                // packet on the same channel, without acknowledging any earlier predictions.
                channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.UNCHANGED_USE_SEQUENCE).set(sequence));
            }
        }
        return packet;
    }

    @WrapOperation(method = {"lambda$startDestroyBlock$0", "lambda$startDestroyBlock$1"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;destroyBlock(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean recordInstantBedrockBreak(final MultiPlayerGameMode gameMode, final BlockPos pos,
                                              final Operation<Boolean> original, @Local(argsOnly = true) final int sequence) {
        final boolean destroyed = original.call(gameMode, pos);
        final var listener = this.minecraft.getConnection();
        if (destroyed && listener != null && ProtocolTranslator.isBedrock(((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion())) {
            final var channel = listener.getConnection().channel;
            // The START packet is queued on the same event loop immediately after prediction.
            channel.eventLoop().execute(() -> channel.attr(BlockPlacementPredictionTracker.INSTANT_BREAK_SEQUENCE).set(sequence));
        }
        return destroyed;
    }

    @WrapWithCondition(method = "lambda$startDestroyBlock$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addBreakingBlockEffects(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)V"))
    private boolean dontAddStartBreakingEffects(ClientLevel instance, BlockPos pos, Direction direction, boolean playSound) {
        // 26.2 only spawned breaking effects while continuing to destroy, see MixinMinecraft
        return ViaFabricPlus.api().targetVersion().newerThanOrEqualTo(ProtocolVersion.v26_3);
    }

    @WrapWithCondition(method = "attack", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;destroyDelay:I"))
    private boolean dontDelayDestroyingAfterAttacking(MultiPlayerGameMode instance, int value) {
        return ViaFabricPlus.api().targetVersion().newerThanOrEqualTo(ProtocolVersion.v26_3);
    }

    @WrapWithCondition(method = "performUseItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private boolean dontPredictTransformedItems(LocalPlayer instance, InteractionHand hand, ItemStack itemStack) {
        // 26.3 predicts the item the interaction transformed the held one into, 26.2 waited for the server
        return ViaFabricPlus.api().targetVersion().newerThanOrEqualTo(ProtocolVersion.v26_3);
    }

}
