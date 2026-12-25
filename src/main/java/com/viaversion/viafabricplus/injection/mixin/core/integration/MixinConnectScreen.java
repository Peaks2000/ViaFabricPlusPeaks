/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.injection.mixin.core.integration;

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockProtocolCompatibility;
import com.viaversion.viafabricplus.util.bedrock.BedrockRealmPacks;
import com.viaversion.viafabricplus.util.bedrock.CompatibilityViaBedrockRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.raphimc.viabedrock.protocol.storage.ResourcePackDownloadTracker;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public abstract class MixinConnectScreen {

    @Shadow
    private volatile @Nullable Connection connection;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void showBedrockPackProgress(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
        final Connection current = this.connection;
        if (current == null || !current.isConnected()) return;
        final var user = ((IConnection) current).viaFabricPlus$getUserConnection();
        if (user == null || user.getChannel() == null) return;
        final var progress = ResourcePackDownloadTracker.progress(user.getChannel());
        if (progress == null) return;

        final Screen screen = (Screen) (Object) this;
        final int center = screen.width / 2;
        final int top = screen.height / 2 - 16;
        final int width = Math.clamp(screen.width - 24, 0, 200);
        final int left = center - width / 2;
        final Component text = progress.received() == progress.total()
            ? Component.translatable("bedrock_worlds.viafabricplus.preparing_packs")
            : Component.translatable("bedrock_worlds.viafabricplus.downloading_packs",
                100 * progress.received() / progress.total(), progress.received(), progress.total());
        graphics.centeredText(Minecraft.getInstance().font, text, center, top - 14, 0xFFFFFFFF);
        graphics.fill(left, top, left + width, top + 4, 0xFF404040);
        graphics.fill(left, top, left + (int) (width * progress.received() / progress.total()), top + 4, 0xFF80D060);
    }

    @Inject(method = "startConnecting", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen(Z)V"), cancellable = true)
    private static void confirmBedrockServer(final Screen parent, final Minecraft client, final ServerAddress address,
                                            final ServerData server, final boolean quickPlay,
                                            final @Nullable TransferState transfer, final CallbackInfo ci) {
        if (transfer != null && server instanceof BedrockRealmPacks.RealmEntry realm) realm.detachForTransfer();
        final IServerData data = (IServerData) server;
        final var version = data.viaFabricPlus$effectiveVersion(ProtocolTranslator.getSelectedVersion());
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
