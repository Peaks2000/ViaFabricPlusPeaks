/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2027 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2027 ViaVersion and contributors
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

package com.viaversion.viafabricplus.injection.mixin.core.integration;

import com.google.common.net.HostAndPort;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import com.viaversion.viafabricplus.features.global.ClassiCubeAccount;
import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.injection.access.core.bedrock.IEventLoopGroupHolder;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslationImpl;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.protocoltranslator.impl.provider.vialegacy.ViaFabricPlusClassicMPPassProvider;
import com.viaversion.viafabricplus.protocoltranslator.util.ProtocolVersionDetector;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.settings.impl.ClassiCubeSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockHttpSignaling;
import com.viaversion.viafabricplus.util.bedrock.BedrockProtocolCompatibility;
import com.viaversion.viafabricplus.util.bedrock.BedrockRakNetRetry;
import com.viaversion.viafabricplus.util.bedrock.BedrockSkinBridge;
import com.viaversion.viafabricplus.util.bedrock.BedrockTransport;
import com.viaversion.viafabricplus.util.bedrock.CompatibilityViaBedrockRuntime;
import com.viaversion.viafabricplus.util.bedrock.NetherNetInetSocketAddress;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import de.florianreuth.classic4j.model.classicube.account.CCAccount;
import io.netty.channel.ChannelFuture;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.netty.nethernet.NetworkSettingsHandshake;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$1")
public abstract class MixinConnectScreen_1 {

    @Shadow
    @Final
    ServerData val$server;

    @Final
    @Shadow
    ServerAddress val$hostAndPort;

    @Shadow
    @Final
    ConnectScreen this$0;

    @Shadow
    @Final
    TransferState val$transferState;

    @Unique
    private BedrockTransport viaFabricPlus$httpTransport;

    // A confirmed retry uses a fresh connection to the same server without a second signed offer.
    @WrapOperation(method = "run", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"))
    private void offerRakNetRetry(final Minecraft client, final Runnable showError, final Operation<Void> original,
                                  @Local(ordinal = 0) final Exception failure) {
        if (this.val$transferState != null || !CompatibilityViaBedrockRuntime.isCompatibility(this.viaFabricPlus$connectionVersion)
            || !BedrockHttpSignaling.canOfferRakNet(failure, this.val$hostAndPort.getHost(), this.val$hostAndPort.getPort(),
                this.viaFabricPlus$httpTransport)) {
            original.call(client, showError);
            return;
        }
        original.call(client, (Runnable) () -> {
            if (client.gui.screen() != this.this$0) return;
            final String address = HostAndPort.fromParts(this.val$hostAndPort.getHost(), this.val$hostAndPort.getPort()).toString();
            client.gui.setScreen(new ConfirmScreen(accept -> {
                if (!accept) {
                    client.gui.setScreen(this.this$0.parent);
                    return;
                }
                final ServerData entry = new BedrockRakNetRetry(address);
                ((IServerData) entry).viaFabricPlus$forceVersion(BedrockProtocolVersion.BEDROCK_LATEST);
                ConnectScreen.startConnecting(this.this$0.parent, client, this.val$hostAndPort, entry, false, null);
            }, Component.translatable("connect.failed"), Component.translatable("bedrock_settings.viafabricplus.retry_raknet", address)));
        });
    }

    @Unique
    private boolean viaFabricPlus$useClassiCubeAccount;

    @Unique
    private ProtocolVersion viaFabricPlus$connectionVersion;

    @WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Ljava/util/Optional;get()Ljava/lang/Object;", remap = false))
    private Object setServerInfoAndProtocolVersion(Optional<InetSocketAddress> instance, Operation<Object> original) throws Exception {
        final InetSocketAddress address = (InetSocketAddress) original.call(instance);
        final IServerData mixinServerInfo = (IServerData) this.val$server;

        ProtocolVersion targetVersion = mixinServerInfo.viaFabricPlus$effectiveVersion(ProtocolTranslator.getSelectedVersion());
        if (targetVersion == ProtocolTranslation.AUTO_DETECT_VERSION) {
            // If the server got already pinged, try to use that version if it's valid. Otherwise, perform auto-detect
            final boolean serverPinged = this.val$server.state() == ServerData.State.SUCCESSFUL || this.val$server.state() == ServerData.State.INCOMPATIBLE;
            if (serverPinged) {
                targetVersion = ProtocolVersion.getProtocol(this.val$server.protocol);
            }
            if (!serverPinged || !targetVersion.isKnown()) {
                this.this$0.updateStatus(Component.translatable("base.viafabricplus.detecting_server_version"));
                try {
                    targetVersion = ProtocolVersionDetector.get(this.val$hostAndPort, address, ProtocolTranslationImpl.NATIVE_VERSION);
                } catch (final IOException ignored) {
                    // Don't let this one through as not relevant
                }
            }
        }
        targetVersion = BedrockProtocolCompatibility.routeForConnection(targetVersion, mixinServerInfo.viaFabricPlus$bedrockWireProtocol());
        // Auto-detection may only identify Bedrock here. Never send a signed offer to a protected host.
        if (CompatibilityViaBedrockRuntime.isCompatibility(targetVersion)
            && CompatibilityViaBedrockRuntime.isProtectedServer(this.val$hostAndPort.getHost())) {
            throw new IOException(Component.translatable("bedrock_settings.viafabricplus.protected_host", this.val$hostAndPort.getHost()).getString());
        }
        // A forced transport may fail before a channel exists to restore the previous version.
        final BedrockTransport transport = BedrockRakNetRetry.transportFor(this.val$server, this.val$transferState != null,
            BedrockSettings.INSTANCE.serverTransport());
        final URI endpoint = CompatibilityViaBedrockRuntime.isCompatibility(targetVersion) && !(address instanceof NetherNetInetSocketAddress)
            ? BedrockHttpSignaling.serverEndpoint(address, transport) : null;
        this.viaFabricPlus$connectionVersion = targetVersion;
        if (ProtocolTranslator.isBedrock(targetVersion)) {
            BedrockSkinBridge.prepareClientSkin();
        }
        this.viaFabricPlus$useClassiCubeAccount = ClassiCubeSettings.INSTANCE.setSessionNameToClassiCubeNameInServerList.getValue() && ViaFabricPlusClassicMPPassProvider.classicubeMPPass != null;

        if (endpoint != null) {
            this.viaFabricPlus$httpTransport = transport;
            return new NetherNetInetSocketAddress(address, endpoint, this.val$transferState == null && transport == BedrockTransport.AUTO);
        }
        if (address instanceof NetherNetInetSocketAddress discoveryAddress && discoveryAddress.isDiscoveryAddress()) {
            return BedrockHttpSignaling.resolveLanAddress(discoveryAddress, mixinServerInfo.viaFabricPlus$bedrockWireProtocol());
        }
        return address;
    }

    @WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;connect(Ljava/net/InetSocketAddress;Lnet/minecraft/server/network/EventLoopGroupHolder;Lnet/minecraft/network/Connection;)Lio/netty/channel/ChannelFuture;"))
    private ChannelFuture resetProtocolVersionAfterDisconnect(InetSocketAddress address, EventLoopGroupHolder eventLoopGroupHolder, Connection connection, Operation<ChannelFuture> original) {
        return this.viaFabricPlus$connect(() -> original.call(address, eventLoopGroupHolder, connection));
    }

    @Unique
    private ChannelFuture viaFabricPlus$connect(final Supplier<ChannelFuture> connect) {
        // Resolution and cancellation can finish without ever creating a channel.
        final Runnable restore = ViaFabricPlusImpl.impl().protocolTranslation().beginConnection(this.viaFabricPlus$connectionVersion);
        try {
            final ChannelFuture future = connect.get();
            future.channel().closeFuture().addListener(_ -> restore.run());
            return future;
        } catch (Throwable e) {
            restore.run();
            throw e;
        }
    }

    @WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Lio/netty/channel/ChannelFuture;syncUninterruptibly()Lio/netty/channel/ChannelFuture;", remap = false))
    private ChannelFuture awaitTransport(final ChannelFuture first, final Operation<ChannelFuture> original,
                                         @Local final InetSocketAddress address, @Local final LocalRef<Connection> connection) {
        if (!(address instanceof NetherNetInetSocketAddress target) || target.rakNetFallback() == null
            || !(first.awaitUninterruptibly().cause() instanceof NetworkSettingsHandshake.EarlyClose)) {
            return original.call(first);
        }

        // Vanilla installs the login listener after this wait. Replace the entire failed
        // connection before that point so that no auth state or pipeline is reused.
        first.channel().close().awaitUninterruptibly();
        final ChannelFuture retry;
        synchronized (this.this$0) {
            if (this.this$0.aborted || this.this$0.channelFuture != first) return original.call(first);
            ViaFabricPlusImpl.impl().logger().info("NetherNet closed before network settings, trying RakNet on the same endpoint");
            final Connection next = new Connection(PacketFlow.CLIENTBOUND);
            next.setBandwidthLogger(Minecraft.getInstance().getDebugOverlay().getBandwidthLogger());
            final EventLoopGroupHolder group = EventLoopGroupHolder.remote(false);
            ((IEventLoopGroupHolder) group).viaFabricPlus$setConnecting(true);
            retry = this.viaFabricPlus$connect(() -> Connection.connect(target.rakNetFallback(), group, next));
            connection.set(next);
            this.this$0.channelFuture = retry;
        }
        return original.call(retry);
    }

    @Redirect(method = "run", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/User;getName()Ljava/lang/String;"))
    private String useClassiCubeUsername(User instance) {
        if (this.viaFabricPlus$useClassiCubeAccount && ClassiCubeAccount.get() != null) {
            return ClassiCubeAccount.get().username();
        }
        return instance.getName();
    }

}
