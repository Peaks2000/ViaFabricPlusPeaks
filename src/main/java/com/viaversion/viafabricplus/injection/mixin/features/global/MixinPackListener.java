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

package com.viaversion.viafabricplus.injection.mixin.features.global;

import com.viaversion.viafabricplus.features.global.JoinWithoutPack;
import com.viaversion.viafabricplus.injection.access.core.IPackListener;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockRealmPacks;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class MixinPackListener implements IPackListener {

    @Shadow
    @Final
    protected Connection connection;

    @Shadow
    @Final
    protected ServerData serverData;

    @Override
    public Connection viaFabricPlus$packConnection() {
        return this.connection;
    }

    @Inject(method = "handleResourcePackPush", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
    private void skipFurtherPacks(ClientboundResourcePackPushPacket packet, CallbackInfo ci) {
        if (JoinWithoutPack.isPretending(this.connection)) {
            JoinWithoutPack.pretendLoaded(this.connection, packet.id());
            ci.cancel();
        }
    }

    // ViaBedrock's prompt text refers to the "No" button, which is renamed for Bedrock
    @ModifyVariable(method = "addOrUpdatePackPrompt", at = @At("HEAD"), argsOnly = true)
    private Component replaceBedrockPrompt(Component prompt) {
        if (!ProtocolTranslator.isBedrock()) return prompt;
        if (serverData instanceof BedrockRealmPacks.RealmEntry realm && realm.isRealm()) {
            return Component.translatable("resource_pack.viafabricplus.bedrock_realm_prompt");
        }
        return Component.translatable("resource_pack.viafabricplus.bedrock_prompt");
    }

}
