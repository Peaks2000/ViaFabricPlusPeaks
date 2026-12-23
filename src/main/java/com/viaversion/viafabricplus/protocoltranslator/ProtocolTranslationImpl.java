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

package com.viaversion.viafabricplus.protocoltranslator;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.viaversion.viaaprilfools.ViaAprilFoolsPlatformImpl;
import com.viaversion.viabackwards.ViaBackwardsPlatformImpl;
import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.protocoltranslator.impl.command.ViaFabricPlusCommandHandler;
import com.viaversion.viafabricplus.protocoltranslator.impl.platform.ViaFabricPlusViaLegacyPlatform;
import com.viaversion.viafabricplus.protocoltranslator.impl.platform.ViaFabricPlusViaVersionPlatform;
import com.viaversion.viafabricplus.protocoltranslator.impl.viaversion.ViaFabricPlusPlatformLoader;
import com.viaversion.viafabricplus.protocoltranslator.protocol.ViaFabricPlusProtocol;
import com.viaversion.viaversion.ViaManagerImpl;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.platform.NoopInjector;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class ProtocolTranslationImpl implements ProtocolTranslation {

    public static final AttributeKey<Connection> MINECRAFT_CONNECTION_ATTRIBUTE_KEY = AttributeKey.newInstance("viafabricplus-minecraft-connection");
    public static final AttributeKey<ProtocolVersion> TARGET_VERSION_ATTRIBUTE_KEY = AttributeKey.newInstance("viafabricplus-target-version");

    public static final ProtocolVersion NATIVE_VERSION = ProtocolVersion.v26_4_1;

    private final List<BiConsumer<ProtocolVersion, ProtocolVersion>> changeVersionListeners = new ArrayList<>();

    // A forced server, auto-detection or a Bedrock wire route can temporarily change the target.
    private record Versions(ProtocolVersion selected, ProtocolVersion target) {

        private Versions {
            // A cancelled or unresolved join must never expose a null version to input handling.
            if (selected == null) selected = NATIVE_VERSION;
            if (target == null) target = selected;
        }
    }

    private volatile Versions versions = new Versions(NATIVE_VERSION, NATIVE_VERSION);

    public ProtocolVersion selectedVersion() {
        return this.versions.selected();
    }

    @Override
    public ProtocolVersion targetVersion() {
        return this.versions.target();
    }

    @Override
    public ProtocolVersion targetVersion(final Connection connection) {
        return ((IConnection) connection).viaFabricPlus$getTargetVersion();
    }

    @Override
    public ProtocolVersion targetVersion(final Channel channel) {
        return channel.attr(TARGET_VERSION_ATTRIBUTE_KEY).get();
    }

    @Override
    public synchronized void setTargetVersion(final ProtocolVersion targetVersion, final boolean revertOnDisconnect) {
        applyVersions(new Versions(revertOnDisconnect ? selectedVersion() : targetVersion, targetVersion));
    }

    private void applyVersions(final Versions next) {
        final ProtocolVersion oldVersion = targetVersion();
        // Even re-selecting the active version invalidates any pending disconnect callback.
        this.versions = next;
        if (oldVersion != next.target()) {
            for (final BiConsumer<ProtocolVersion, ProtocolVersion> listener : this.changeVersionListeners) {
                listener.accept(oldVersion, next.target());
            }
        }
    }

    public synchronized Runnable beginConnection(final ProtocolVersion targetVersion) {
        final Versions connection = new Versions(selectedVersion(), targetVersion);
        applyVersions(connection);
        return () -> restoreSelection(connection);
    }

    private synchronized void restoreSelection(final Versions connection) {
        // Compare by identity. A newer connection can have exactly the same pair of versions.
        if (this.versions == connection) {
            setTargetVersion(connection.selected());
        }
    }

    @Override
    public void addChangeProtocolVersionListener(final BiConsumer<ProtocolVersion, ProtocolVersion> listener) {
        this.changeVersionListeners.add(listener);
    }

    public static int loginProtocolVersion(final int nativeProtocol, final @Nullable ProtocolVersion serverVersion) {
        // Both peers include the handshake protocol in the 26.4 key exchange.
        if (nativeProtocol == ProtocolVersion.v26_4_1.getOriginalVersion() && ProtocolVersion.v26_4.equals(serverVersion)) {
            return serverVersion.getOriginalVersion();
        }
        return nativeProtocol;
    }

    @Override
    public @Nullable UserConnection userConnection() {
        final ClientPacketListener handler = Minecraft.getInstance().getConnection();
        if (handler != null) {
            return ((IConnection) handler.getConnection()).viaFabricPlus$getUserConnection();
        } else {
            return null;
        }
    }

    @Override
    public @Nullable UserConnection userConnection(final Connection connection) {
        return ((IConnection) connection).viaFabricPlus$getUserConnection();
    }

    @Override
    public @Nullable ProtocolVersion serverVersion(final ServerData serverData) {
        return ((IServerData) serverData).viaFabricPlus$forcedVersion();
    }

    @Override
    public void setServerVersion(final ServerData serverData, final ProtocolVersion version) {
        ((IServerData) serverData).viaFabricPlus$forceVersion(version);
    }

    public void injectionPreviousVersionHandler(final Channel channel) {
        final Versions connection = this.versions;
        if (connection.target() != connection.selected()) {
            channel.closeFuture().addListener(_ -> restoreSelection(connection));
        }
    }

    public CompletableFuture<Void> init(final Path path) {
        if (SharedConstants.getProtocolVersion() != NATIVE_VERSION.getOriginalVersion()) {
            throw new IllegalStateException("Native version is not the same as the current version");
        }

        // Register command callback for /viafabricplus
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _) -> {
            final ViaFabricPlusCommandHandler commandHandler = (ViaFabricPlusCommandHandler) Via.getManager().getCommandHandler();
            final RequiredArgumentBuilder<FabricClientCommandSource, String> executor = RequiredArgumentBuilder.<FabricClientCommandSource, String>argument("args", StringArgumentType.greedyString()).executes(commandHandler::execute).suggests(commandHandler::suggestion);

            dispatcher.register(LiteralArgumentBuilder.<FabricClientCommandSource>literal("viafabricplus").then(executor).executes(commandHandler::execute));
        });

        return CompletableFuture.runAsync(() -> {
            // Load ViaVersion and register all platforms and their components
            ViaManagerImpl.initAndLoad(
                new ViaFabricPlusViaVersionPlatform(path.toFile()),
                new NoopInjector(),
                new ViaFabricPlusCommandHandler(),
                new ViaFabricPlusPlatformLoader(),
                () -> {
                    new ViaBackwardsPlatformImpl();
                    new ViaFabricPlusViaLegacyPlatform();
                    new ViaAprilFoolsPlatformImpl();
                    new net.raphimc.viabedrock.ViaBedrockPlatformImpl();
                    com.viaversion.viafabricplus.util.bedrock.CompatibilityViaBedrockRuntime.initialize(path);
                }
            );
            ProtocolVersion.register(ProtocolTranslation.AUTO_DETECT_VERSION);
            ViaFabricPlusProtocol.INSTANCE.initialize();
        }, Util.backgroundExecutor());
    }

}
