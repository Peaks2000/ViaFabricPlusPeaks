/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viaversion.api.configuration.Config;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.protocol.SpecialProtocolVersion;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelPipeline;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.security.KeyPair;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.HandlerNames;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;

/**
 * Loads the ViaBedrockPeaks JAR for ordinary servers in a child-first class loader.
 * The LAN/friends route uses the same translator build with separate packet tables,
 * mappings, providers, static state, and authentication.
 */
public final class CompatibilityViaBedrockRuntime {

    private static final String EMBEDDED_JAR = "/viafabricplus/compatibility/ViaBedrock-compatibility-1.26.70.jar";
    private static final String ISOLATED_PIPELINE_PROVIDER = "com.viaversion.viafabricplus.protocoltranslator.impl.provider.viabedrock.ViaFabricPlusNettyPipelineProvider";
    private static final String ISOLATED_SKIN_PROVIDER = "com.viaversion.viafabricplus.protocoltranslator.impl.provider.viabedrock.ViaFabricPlusSkinProvider";
    private static final String VIA_BEDROCK_PACKAGE = "net.raphimc.viabedrock.";
    private static final String VIA_BEDROCK_ASSETS = "assets/viabedrock";
    private static final int ROUTE_PROTOCOL_VERSION = 1001;
    private static final String ROUTE_PROTOCOL_NAME = "Bedrock 1.26.70 (isolated servers)";
    private static final int WIRE_PROTOCOL_VERSION = 2259;

    private static ProtocolVersion compatibilityVersion;
    private static final String DISABLE_PROTECTION = "disable-server-blacklist";
    private static Config serverConfig;
    private static volatile boolean protectionEnabled = true;
    private static ChildFirstClassLoader classLoader;

    private CompatibilityViaBedrockRuntime() {
    }

    public static synchronized void initialize(final Path dataFolder) {
        if (compatibilityVersion != null) {
            return;
        }

        try {
            final Path runtimeFolder = dataFolder.resolve("compatibility-viabedrock");
            final Path runtimeJar = runtimeFolder.resolve("ViaBedrock-compatibility-1.26.70.jar");
            Files.createDirectories(runtimeFolder);
            try (InputStream input = CompatibilityViaBedrockRuntime.class.getResourceAsStream(EMBEDDED_JAR)) {
                if (input == null) {
                    throw new IOException("Missing embedded compatibility ViaBedrock runtime " + EMBEDDED_JAR);
                }
                Files.copy(input, runtimeJar, StandardCopyOption.REPLACE_EXISTING);
            }

            classLoader = new ChildFirstClassLoader(runtimeJar.toUri().toURL(), CompatibilityViaBedrockRuntime.class.getClassLoader());
            final Thread thread = Thread.currentThread();
            final ClassLoader previousContextLoader = thread.getContextClassLoader();
            try {
                thread.setContextClassLoader(classLoader);
                compatibilityVersion = isolatedRouteVersion();
                ProtocolVersion.register(compatibilityVersion);
                classLoader.loadClass("net.raphimc.viabedrock.ViaBedrockPlatformImpl")
                    .getConstructor(ProtocolVersion.class, int.class)
                    .newInstance(compatibilityVersion, WIRE_PROTOCOL_VERSION);
                serverConfig = (Config) classLoader.loadClass("net.raphimc.viabedrock.ViaBedrock").getMethod("getConfig").invoke(null);
                protectionEnabled = !Boolean.TRUE.equals(serverConfig.getValues().get(DISABLE_PROTECTION));
                registerIsolatedProvider("NettyPipelineProvider", ISOLATED_PIPELINE_PROVIDER);
                registerIsolatedProvider("SkinProvider", ISOLATED_SKIN_PROVIDER);
            } finally {
                thread.setContextClassLoader(previousContextLoader);
            }
            ViaFabricPlusImpl.impl().logger().info("Registered isolated compatibility ViaBedrock route {}", compatibilityVersion.getName());
        } catch (ReflectiveOperationException | IOException e) {
            throw new IllegalStateException("Failed to initialize the isolated compatibility ViaBedrock runtime", e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerIsolatedProvider(final String type, final String implementation) throws ReflectiveOperationException {
        final Class providerType = classLoader.loadClass("net.raphimc.viabedrock.protocol.provider." + type);
        final com.viaversion.viaversion.api.platform.providers.Provider provider =
            (com.viaversion.viaversion.api.platform.providers.Provider) classLoader.loadClass(implementation).getConstructor().newInstance();
        com.viaversion.viaversion.api.Via.getManager().getProviders().use(providerType, provider);
    }

    static void clearMemoryPackCache() throws ReflectiveOperationException {
        if (classLoader == null) return;
        final String base = "net.raphimc.viabedrock.protocol.provider.";
        final Class<?> memory = classLoader.loadClass(base + "impl.InMemoryResourcePackProvider");
        final var type = classLoader.loadClass(base + "ResourcePackProvider")
            .asSubclass(com.viaversion.viaversion.api.platform.providers.Provider.class);
        if (com.viaversion.viaversion.api.Via.getManager().getProviders().get(type).getClass() == memory) {
            registerIsolatedProvider("ResourcePackProvider", memory.getName());
        }
    }

    public static ProtocolVersion compatibilityVersion() {
        if (compatibilityVersion == null) {
            throw new IllegalStateException("Compatibility ViaBedrock runtime has not been initialized");
        }
        return compatibilityVersion;
    }

    public static boolean isCompatibility(final ProtocolVersion version) {
        return version != null && version.getVersion() == ROUTE_PROTOCOL_VERSION
                && ROUTE_PROTOCOL_NAME.equals(version.getName());
    }

    public static boolean isBedrock(final ProtocolVersion version) {
        return BedrockProtocolVersion.BEDROCK_LATEST.equals(version) || isCompatibility(version);
    }

    public static boolean serverProtectionEnabled() {
        return protectionEnabled;
    }

    public static boolean setServerProtection(final boolean enabled) {
        if (serverConfig == null) return false;
        // Use ViaBedrock's existing setting, so the login handler and the UI agree after a restart.
        try {
            serverConfig.set(DISABLE_PROTECTION, !enabled);
            serverConfig.save();
            serverConfig.reload();
            protectionEnabled = !Boolean.TRUE.equals(serverConfig.getValues().get(DISABLE_PROTECTION));
            return protectionEnabled == enabled;
        } catch (RuntimeException e) {
            protectionEnabled = true;
            ViaFabricPlusImpl.impl().logger().warn("Could not update Bedrock server protection", e);
            return false;
        }
    }

    public static boolean isProtectedServer(final String hostname) {
        return isProtectedServer(hostname, serverProtectionEnabled());
    }

    static boolean isProtectedServer(final String hostname, final boolean enabled) {
        if (!enabled) return false;
        final String host = hostname.endsWith(".") ? hostname.substring(0, hostname.length() - 1) : hostname;
        // The current Hive entry and its regional endpoints use a different domain from the
        // legacy RakNet names in ViaBedrock. Prompt before sending a signed NetherNet offer.
        final String normalized = host.toLowerCase(Locale.ROOT);
        return net.raphimc.viabedrock.api.util.ServerBlacklist.isBlacklisted(normalized)
            || FeaturedServers.contains(normalized)
            || normalized.equals("nethernet.playhive.com") || normalized.endsWith(".nethernet.playhive.com")
            || normalized.equals("hivebedrock.cloud") || normalized.endsWith(".hivebedrock.cloud");
    }

    static int routeProtocolVersion() {
        return ROUTE_PROTOCOL_VERSION;
    }

    static int wireProtocolVersion() {
        return WIRE_PROTOCOL_VERSION;
    }

    static ProtocolVersion isolatedRouteVersion() {
        return new SpecialProtocolVersion(ROUTE_PROTOCOL_VERSION, ROUTE_PROTOCOL_NAME, ProtocolVersion.v26_4_1) {
            @Override
            public ProtocolVersion getBaseProtocolVersion() {
                return null;
            }
        };
    }

    public static void installCompatibilityPipeline(final ChannelPipeline pipeline) {
        if (classLoader == null) {
            throw new IllegalStateException("Compatibility ViaBedrock runtime has not been initialized");
        }

        final ChannelHandler disconnect = newHandler("net.raphimc.viabedrock.netty.DisconnectHandler");
        final ChannelHandler message = newHandler("net.raphimc.viabedrock.netty.raknet.MessageCodec");
        final ChannelHandler batchLength = newHandler("net.raphimc.viabedrock.netty.BatchLengthCodec");
        final ChannelHandler packet = newHandler("net.raphimc.viabedrock.netty.PacketCodec");
        pipeline.addBefore(HandlerNames.SPLITTER, handlerName(disconnect), disconnect);
        pipeline.addBefore(HandlerNames.SPLITTER, handlerName(message), message);
        pipeline.replace(HandlerNames.SPLITTER, HandlerNames.SPLITTER, batchLength);
        pipeline.remove(HandlerNames.PREPENDER);
        pipeline.addBefore(ViaDecodeHandler.NAME, handlerName(packet), packet);
    }

    public static void putAuthData(final UserConnection connection, final String multiplayerToken, final KeyPair sessionKeyPair, final UUID deviceId) {
        if (classLoader == null) {
            throw new IllegalStateException("Compatibility ViaBedrock runtime has not been initialized");
        }
        try {
            final Class<?> authDataClass = classLoader.loadClass("net.raphimc.viabedrock.protocol.storage.AuthData");
            final Object authData = authDataClass.getConstructor(String.class, KeyPair.class, UUID.class)
                .newInstance(multiplayerToken, sessionKeyPair, deviceId);
            connection.put((StorableObject) authData);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create compatibility ViaBedrock auth data", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static void sendOpenInventory(final UserConnection connection) {
        if (classLoader == null) {
            throw new IllegalStateException("Compatibility ViaBedrock runtime has not been initialized");
        }

        try {
            final Class<?> entityTrackerClass = classLoader.loadClass("net.raphimc.viabedrock.protocol.storage.EntityTracker");
            final Object entityTracker = connection.getStoredObjects().get(entityTrackerClass);
            if (entityTracker == null) {
                return;
            }
            final Object clientPlayer = entityTrackerClass.getMethod("getClientPlayer").invoke(entityTracker);
            if (clientPlayer == null) {
                return;
            }
            final long runtimeId = ((Number) clientPlayer.getClass().getMethod("runtimeId").invoke(clientPlayer)).longValue();

            final PacketType interactPacket = (PacketType) classLoader.loadClass("net.raphimc.viabedrock.protocol.ServerboundBedrockPackets")
                .getField("INTERACT").get(null);
            final Object openInventoryAction = classLoader.loadClass("net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InteractPacketPayload_Action")
                .getField("OpenInventory").get(null);
            final short actionValue = ((Number) openInventoryAction.getClass().getMethod("getValue").invoke(openInventoryAction)).shortValue();
            final Class<?> bedrockTypes = classLoader.loadClass("net.raphimc.viabedrock.protocol.types.BedrockTypes");
            final Type<Long> unsignedVarLong = (Type<Long>) bedrockTypes.getField("UNSIGNED_VAR_LONG").get(null);
            final Type<Object> optionalPosition = (Type<Object>) bedrockTypes.getField("OPTIONAL_POSITION_3F").get(null);
            final Class<? extends Protocol> protocolClass = (Class<? extends Protocol>) classLoader.loadClass("net.raphimc.viabedrock.protocol.BedrockProtocol");

            final PacketWrapper interact = PacketWrapper.create(interactPacket, connection);
            interact.write(Types.UNSIGNED_BYTE, actionValue);
            interact.write(unsignedVarLong, runtimeId);
            interact.write(optionalPosition, null);
            interact.sendToServer(protocolClass);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ViaFabricPlusImpl.impl().logger().warn("Could not send compatibility ViaBedrock inventory interaction", e);
        }
    }

    private static ChannelHandler newHandler(final String name) {
        try {
            final Class<?> handlerClass = classLoader.loadClass(name);
            final Constructor<?> constructor = handlerClass.getConstructor();
            return (ChannelHandler) constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create compatibility ViaBedrock handler " + name, e);
        }
    }

    private static String handlerName(final ChannelHandler handler) {
        try {
            final Field name = handler.getClass().getField("NAME");
            return (String) name.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Compatibility ViaBedrock handler has no NAME: " + handler.getClass().getName(), e);
        }
    }

    private static final class ChildFirstClassLoader extends URLClassLoader {

        private ChildFirstClassLoader(final URL jar, final ClassLoader parent) {
            super(new URL[]{jar}, parent);
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null && (name.equals(ISOLATED_PIPELINE_PROVIDER) || name.equals(ISOLATED_SKIN_PROVIDER))) {
                    try (InputStream input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                        if (input == null) {
                            throw new ClassNotFoundException(name);
                        }
                        final byte[] bytes = input.readAllBytes();
                        loaded = defineClass(name, bytes, 0, bytes.length);
                    } catch (IOException e) {
                        throw new ClassNotFoundException(name, e);
                    }
                }
                if (loaded == null && name.startsWith(VIA_BEDROCK_PACKAGE)) {
                    try {
                        loaded = findClass(name);
                    } catch (ClassNotFoundException ignored) {
                    }
                }
                if (loaded == null) {
                    loaded = super.loadClass(name, false);
                }
                if (resolve) {
                    resolveClass(loaded);
                }
                return loaded;
            }
        }

        @Override
        public URL getResource(final String name) {
            if (name.startsWith(VIA_BEDROCK_ASSETS)) {
                final URL resource = findResource(name);
                if (resource != null) {
                    return resource;
                }
            }
            return super.getResource(name);
        }

        @Override
        public Enumeration<URL> getResources(final String name) throws IOException {
            if (!name.startsWith(VIA_BEDROCK_ASSETS)) {
                return super.getResources(name);
            }
            final Set<URL> resources = new LinkedHashSet<>();
            resources.addAll(Collections.list(findResources(name)));
            resources.addAll(Collections.list(getParent().getResources(name)));
            return Collections.enumeration(resources);
        }

    }

}
