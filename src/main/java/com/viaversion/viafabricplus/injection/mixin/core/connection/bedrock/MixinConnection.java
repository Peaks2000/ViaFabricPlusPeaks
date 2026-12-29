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

package com.viaversion.viafabricplus.injection.mixin.core.connection.bedrock;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.access.core.bedrock.IEventLoopGroupHolder;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.protocoltranslator.netty.RakNetPingEncapsulationCodec;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.util.bedrock.BedrockNetherNetIdentity;
import com.viaversion.viafabricplus.util.bedrock.BedrockHttpSignaling;
import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockJoinProgress;
import com.viaversion.viafabricplus.util.bedrock.BedrockNetherNetIdentitySignaling;
import com.viaversion.viafabricplus.util.bedrock.NetherNetInetSocketAddress;
import com.viaversion.viafabricplus.util.bedrock.NetherNetJsonRpcAddress;
import com.viaversion.viafabricplus.util.bedrock.NetherNetPortAllocator;
import com.viaversion.viafabricplus.util.bedrock.ViaFabricPlusNetherNetDiscoverySignaling;
import com.viaversion.viafabricplus.util.bedrock.ViaFabricPlusNetherNetXboxRpcSignaling;
import com.viaversion.viafabricplus.util.bedrock.WebRtcNativeLibrary;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import dev.kastle.netty.channel.nethernet.NetherNetChannelFactory;
import dev.kastle.netty.channel.nethernet.NetherNetClientChannel;
import dev.kastle.netty.channel.nethernet.config.NetherChannelOption;
import dev.kastle.netty.channel.nethernet.signaling.NetherNetClientSignaling;
import dev.kastle.netty.channel.nethernet.signaling.NetherNetXboxSignaling;
import dev.kastle.webrtc.PeerConnectionFactory;
import io.netty.bootstrap.AbstractBootstrap;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFactory;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.epoll.EpollDatagramChannel;
import io.netty.channel.epoll.EpollSocketChannel;
import io.netty.channel.kqueue.KQueueSocketChannel;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.HandlerNames;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.bedrock.model.MinecraftMultiplayerToken;
import net.raphimc.viabedrock.netty.PacketCodec;
import net.raphimc.viabedrock.netty.nethernet.NetworkSettingsHandshake;
import net.raphimc.viabedrock.netty.raknet.MessageCodec;
import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockRakNetStatusProtocol;
import org.cloudburstmc.netty.channel.raknet.RakChannelFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Connection.class, priority = 1001) // Apply after connection/MixinConnection
public abstract class MixinConnection extends SimpleChannelInboundHandler<Packet<?>> {

    private static final int NETHERNET_HANDSHAKE_TIMEOUT_MS = 20_000;

    @Override
    public void channelRegistered(ChannelHandlerContext ctx) throws Exception {
        super.channelRegistered(ctx);
        if (ProtocolTranslator.isBedrock(((IConnection) this).viaFabricPlus$getTargetVersion())) { // Call channelActive manually when the channel is registered
            this.channelActive(ctx);
        }
    }

    @WrapWithCondition(method = "channelActive", at = @At(value = "INVOKE", target = "Lio/netty/channel/SimpleChannelInboundHandler;channelActive(Lio/netty/channel/ChannelHandlerContext;)V", remap = false))
    private boolean dontCallChannelActiveTwice(SimpleChannelInboundHandler<Packet<?>> instance, ChannelHandlerContext channelHandlerContext) {
        return !ProtocolTranslator.isBedrock(((IConnection) this).viaFabricPlus$getTargetVersion());
    }

    @Inject(method = "connect", at = @At("HEAD"))
    private static void setTargetVersion(InetSocketAddress inetSocketAddress, EventLoopGroupHolder eventLoopGroupHolder, Connection connection, CallbackInfoReturnable<ChannelFuture> cir, @Local(argsOnly = true) LocalRef<EventLoopGroupHolder> eventLoopGroupHolderRef) {
        final ProtocolVersion targetVersion = ((IConnection) connection).viaFabricPlus$getTargetVersion();
        if (ProtocolTranslator.isBedrock(targetVersion) && (eventLoopGroupHolder.channelCls() == KQueueSocketChannel.class || inetSocketAddress instanceof NetherNetInetSocketAddress)) { // RakNet does not support KQueue, switch to NIO. NetherNet requires NIO
            final EventLoopGroupHolder newEventLoopGroupHolder = EventLoopGroupHolder.remote(false);
            ((IEventLoopGroupHolder) newEventLoopGroupHolder).viaFabricPlus$setConnecting(((IEventLoopGroupHolder) eventLoopGroupHolder).viaFabricPlus$isConnecting());
            eventLoopGroupHolderRef.set(newEventLoopGroupHolder);
        }
    }

    @WrapOperation(method = "connect", at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;channel(Ljava/lang/Class;)Lio/netty/bootstrap/AbstractBootstrap;", remap = false))
    private static AbstractBootstrap<?, ?> useRakNetChannelFactory(Bootstrap instance, Class<? extends Channel> channelTypeClass, Operation<AbstractBootstrap<Bootstrap, Channel>> original, @Local(argsOnly = true) InetSocketAddress address, @Local(argsOnly = true) Connection clientConnection) {
        if (ProtocolTranslator.isBedrock(((IConnection) clientConnection).viaFabricPlus$getTargetVersion())) {
            if (address instanceof NetherNetInetSocketAddress netherNetAddress) {
                if (netherNetAddress.httpEndpoint() != null) {
                    final BedrockAuthManager account = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
                    final BedrockNetherNetIdentity identity = account == null
                        ? BedrockNetherNetIdentity.createSelfSigned(Minecraft.getInstance().getUser().getName())
                        : BedrockNetherNetIdentity.createAuthenticated(account.getMinecraftMultiplayerToken().getUpToDateUnchecked(), account.getSessionKeyPair(), account.getDeviceId());
                    WebRtcNativeLibrary.ensureAvailable();
                    final BedrockHttpSignaling signaling =
                        new BedrockHttpSignaling(netherNetAddress.httpEndpoint(), identity);
                    return instance.channelFactory(() -> {
                        final NetherNetClientChannel channel = signaling.newChannel();
                        if (netherNetAddress.rakNetFallback() != null) channel.pipeline().addLast(new NetworkSettingsHandshake());
                        channel.attr(BedrockNetherNetIdentity.CHANNEL_ATTRIBUTE).set(identity);
                        channel.config().setOption(NetherChannelOption.NETHER_CLIENT_HANDSHAKE_TIMEOUT_MS, NETHERNET_HANDSHAKE_TIMEOUT_MS);
                        channel.config().setOption(NetherChannelOption.NETHER_CLIENT_MAX_HANDSHAKE_ATTEMPTS, 0);
                        return channel;
                    });
                }
                if (netherNetAddress.isDiscoveryAddress()) {
                    final BedrockNetherNetIdentity identity = BedrockNetherNetIdentity.createSelfSigned(Minecraft.getInstance().getUser().getName());
                    return instance.channelFactory(configuredNetherNetClientFactory(new ViaFabricPlusNetherNetDiscoverySignaling(), identity));
                }

                final BedrockAuthManager account = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
                final MinecraftMultiplayerToken multiplayerToken = account.getMinecraftMultiplayerToken().getUpToDateUnchecked();
                final BedrockNetherNetIdentity identity = BedrockNetherNetIdentity.createAuthenticated(
                    multiplayerToken,
                    account.getSessionKeyPair(),
                    account.getDeviceId()
                );
                final String authorizationHeader = account.getMinecraftSession().getUpToDateUnchecked().getAuthorizationHeader();
                if (netherNetAddress.getNetherNetAddress() instanceof NetherNetJsonRpcAddress jsonRpcAddress) {
                    return instance.channelFactory(configuredNetherNetClientFactory(
                        new ViaFabricPlusNetherNetXboxRpcSignaling(authorizationHeader, jsonRpcAddress.signalingId()),
                        identity
                    ));
                } else {
                    return instance.channelFactory(configuredNetherNetClientFactory(new NetherNetXboxSignaling(authorizationHeader), identity));
                }
            } else { // RakNet
                if (channelTypeClass == NioSocketChannel.class) {
                    channelTypeClass = NioDatagramChannel.class;
                } else if (channelTypeClass == EpollSocketChannel.class) {
                    channelTypeClass = EpollDatagramChannel.class;
                } else {
                    throw new IllegalStateException("Unsupported channel type for RakNet: " + channelTypeClass);
                }
                return instance.channelFactory(RakChannelFactory.client((Class<? extends DatagramChannel>) channelTypeClass));
            }
        } else {
            return original.call(instance, channelTypeClass);
        }
    }

    @WrapOperation(method = "connect", at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;connect(Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;", remap = false))
    private static ChannelFuture useRakNetPingHandlers(Bootstrap instance, InetAddress inetHost, int inetPort, Operation<ChannelFuture> original, @Local(argsOnly = true) InetSocketAddress address, @Local(argsOnly = true) Connection clientConnection, @Local(argsOnly = true) EventLoopGroupHolder eventLoopGroupHolder) {
        if (ProtocolTranslator.isBedrock(((IConnection) clientConnection).viaFabricPlus$getTargetVersion())) {
            if (address instanceof NetherNetInetSocketAddress netherNetAddress) {
                final ChannelFuture future = (netherNetAddress.isDiscoveryAddress() || netherNetAddress.httpEndpoint() != null)
                    ? original.call(instance, inetHost, inetPort)
                    : instance.connect(netherNetAddress.getNetherNetAddress());
                return future.addListener((ChannelFutureListener) f -> {
                    if (f.cause() instanceof NetworkSettingsHandshake.EarlyClose) return;
                    ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE.operationComplete(f);
                    if (f.isSuccess()) {
                        ViaFabricPlusImpl.impl().logger().info("NetherNet transport connected; starting Bedrock login");
                        f.channel().pipeline().remove(MessageCodec.NAME);
                        if (netherNetAddress.httpEndpoint() != null) {
                            f.channel().pipeline().addAfter(PacketCodec.NAME, "viafabricplus-join-progress", new BedrockJoinProgress());
                        }
                    } else {
                        ViaFabricPlusImpl.impl().logger().warn(
                            "NetherNet transport failed before Bedrock login: {}",
                            f.cause() != null ? f.cause().getMessage() : "connection cancelled"
                        );
                    }
                });
            } else if (!((IEventLoopGroupHolder) eventLoopGroupHolder).viaFabricPlus$isConnecting()) {
                // Bedrock edition / RakNet has different handlers for pinging a server
                return instance.register().syncUninterruptibly().channel().bind(new InetSocketAddress(0)).addListeners(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE, (ChannelFutureListener) f -> {
                    if (f.isSuccess()) {
                        f.channel().pipeline().replace(
                            MessageCodec.NAME,
                            RakNetPingEncapsulationCodec.NAME,
                            new RakNetPingEncapsulationCodec(new InetSocketAddress(inetHost, inetPort))
                        );
                        f.channel().pipeline().remove(PacketCodec.NAME);
                        f.channel().pipeline().remove(HandlerNames.SPLITTER);

                        UserConnection user = ((IConnection) clientConnection).viaFabricPlus$getUserConnection();
                        user.getProtocolInfo().getPipeline().add(BedrockRakNetStatusProtocol.INSTANCE);
                    }
                });
            }
        }
        return original.call(instance, inetHost, inetPort);
    }

    private static ChannelFactory<NetherNetClientChannel> configuredNetherNetClientFactory(final NetherNetClientSignaling signaling, final BedrockNetherNetIdentity identity) {
        WebRtcNativeLibrary.ensureAvailable();
        final NetherNetClientSignaling authenticatedSignaling = new BedrockNetherNetIdentitySignaling(signaling, identity);
        final ChannelFactory<NetherNetClientChannel> factory = NetherNetChannelFactory.client(new PeerConnectionFactory(), authenticatedSignaling);
        return () -> {
            final NetherNetClientChannel channel = factory.newChannel();
            channel.attr(BedrockNetherNetIdentity.CHANNEL_ATTRIBUTE).set(identity);
            channel.config().setOption(
                NetherChannelOption.NETHER_PORT_ALLOCATOR_CONFIG,
                NetherNetPortAllocator.includeAllLocalAdapters(channel.config().getOption(NetherChannelOption.NETHER_PORT_ALLOCATOR_CONFIG))
            );
            channel.config().setOption(NetherChannelOption.NETHER_CLIENT_HANDSHAKE_TIMEOUT_MS, NETHERNET_HANDSHAKE_TIMEOUT_MS);
            channel.config().setOption(NetherChannelOption.NETHER_CLIENT_MAX_HANDSHAKE_ATTEMPTS, 0);
            return channel;
        };
    }

}
