/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.raphimc.viabedrock.protocol.model.BoatPlacement;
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
