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
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.mixin.features.bedrock.entity.MixinMultiPlayerGameMode;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.injection.access.v26_2.ILivingEntity;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft {

    @WrapWithCondition(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean dontSendPunch(ClientPacketListener instance, Packet<?> packet) {
        // 26.2 and older clients sent the swing packet from LocalPlayer#swing instead
        return ViaFabricPlus.api().targetVersion().newerThanOrEqualTo(ProtocolVersion.v26_3);
    }

    @WrapOperation(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean captureMiningCooldown(final MultiPlayerGameMode gameMode, final BlockPos pos, final Direction direction,
                                          final Operation<Boolean> original, @Share("miningCooldown") final LocalBooleanRef cooldown) {
        // A positive delay returns true even though no mining happens. Capture it before the tick decrements it.
        cooldown.set(((MixinMultiPlayerGameMode) gameMode).viaFabricPlus$getDestroyDelay() > 0);
        return original.call(gameMode, pos, direction);
    }

    @WrapWithCondition(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean sendMiningPunch(final ClientPacketListener listener, final Packet<?> packet,
                                    @Share("miningCooldown") final LocalBooleanRef cooldown) {
        final var version = ((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion();
        if (!ProtocolTranslator.isBedrock(version)) {
            return true;
        }
        // A cooldown tick does not mine a block, in either Survival or Creative.
        // Keep punches from active mining for worlds that still use CrackBlock.
        return !cooldown.get();
    }

    @WrapOperation(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
    private boolean dontSendSwing(LocalPlayer instance, InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity, Operation<Boolean> original) {
        // The punch packet sent right after becomes the swing packet in VV, which also uses it to emulate the block breaking effects
        if (ProtocolTranslator.isBedrock(ViaFabricPlus.api().targetVersion())) {
            return original.call(instance, hand, animation, sendToSwingingEntity);
        }
        ((ILivingEntity) instance).viaFabricPlus$setSkipSwingPacket(true);
        try {
            return original.call(instance, hand, animation, sendToSwingingEntity);
        } finally {
            ((ILivingEntity) instance).viaFabricPlus$setSkipSwingPacket(false);
        }
    }

}
