/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.injection.mixin.core.integration;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockProtocolCompatibility;
import com.viaversion.viafabricplus.util.bedrock.CompatibilityViaBedrockRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public abstract class MixinConnectScreen {

    @Inject(method = "startConnecting", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen(Z)V"), cancellable = true)
    private static void confirmBedrockServer(final Screen parent, final Minecraft client, final ServerAddress address,
                                            final ServerData server, final boolean quickPlay,
                                            final @Nullable TransferState transfer, final CallbackInfo ci) {
        final IServerData data = (IServerData) server;
        final var forced = data.viaFabricPlus$forcedVersion();
        final var version = forced != null && !data.viaFabricPlus$passedDirectConnectScreen() ? forced : ViaFabricPlus.api().targetVersion();
        if (!CompatibilityViaBedrockRuntime.isBedrock(version)
            || BedrockProtocolCompatibility.isSupported(data.viaFabricPlus$bedrockWireProtocol())
            || !CompatibilityViaBedrockRuntime.isProtectedServer(address.getHost())) {
            return;
        }
        ci.cancel();
        BedrockSettings.confirmDisableProtection(parent, address.getHost(),
            () -> ConnectScreen.startConnecting(parent, client, address, server, quickPlay, transfer));
    }
}
