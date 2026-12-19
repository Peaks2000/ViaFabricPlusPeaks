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

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viaversion.api.connection.StorableObject;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.raphimc.viabedrock.protocol.types.primitive.ImageType;

/** Receives only the renderable fields of ViaProxyPeaks Bedrock appearances. */
public record ProxySkinPayload(byte[] bytes) implements CustomPacketPayload {
    private static final Type<ProxySkinPayload> ID = new Type<>(Identifier.parse("peaks:bedrock_skin_v1"));
    static final int CHUNK = 512 * 1024;
    static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final ImageType IMAGE = new ImageType(2048);

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(ID, CustomPacketPayload.codec(
            (payload, buf) -> buf.writeBytes(payload.bytes), buf -> {
                final int length = buf.readableBytes();
                if (length <= 24 || length > CHUNK + 24) {
                    buf.skipBytes(length);
                    return new ProxySkinPayload(new byte[0]);
                }
                final byte[] data = new byte[length];
                buf.readBytes(data);
                return new ProxySkinPayload(data);
            }));
        ClientPlayNetworking.registerGlobalReceiver(ID, (payload, context) -> {
            final var network = context.packetContext().get(PacketContext.CONNECTION);
            if (network == null || !network.isConnected()) return;
            final IConnection access = (IConnection) network;
            if (CompatibilityViaBedrockRuntime.isBedrock(access.viaFabricPlus$getTargetVersion())) return;
            final var connection = access.viaFabricPlus$getUserConnection();
            if (connection == null) return;
            Assembler assembler = connection.get(Assembler.class);
            if (assembler == null) {
                assembler = new Assembler();
                connection.put(assembler);
            }
            final Appearance complete = assembler.accept(payload.bytes);
            if (complete != null) BedrockSkinBridge.installProxySkin(connection, complete.player, complete.skin);
        });
    }

    @Override
    public Type<ProxySkinPayload> type() {
        return ID;
    }

    record Appearance(UUID player, BedrockSkinAppearance skin) { }

    // The sender never interleaves appearances. Hold at most one partial skin per connection.
    static final class Assembler implements StorableObject {
        private UUID player;
        private byte[] body;
        private int offset;

        Appearance accept(final byte[] data) {
            final ByteBuf packet = Unpooled.wrappedBuffer(data);
            try {
                final UUID id = new UUID(packet.readLong(), packet.readLong());
                final int size = packet.readInt();
                final int start = packet.readInt();
                if (size <= 0 || size > MAX_BYTES || start < 0 || start >= size
                    || packet.readableBytes() != Math.min(CHUNK, size - start)) return discard();
                if (start == 0) {
                    player = id;
                    body = new byte[size];
                    offset = 0;
                }
                if (body == null || !id.equals(player) || body.length != size || start != offset) return discard();
                final int length = packet.readableBytes();
                packet.readBytes(body, offset, length);
                offset += length;
                if (offset < size) return null;
                final ByteBuf input = Unpooled.wrappedBuffer(body);
                body = null;
                try {
                    return new Appearance(id, decode(input));
                } finally {
                    input.release();
                }
            } catch (RuntimeException malformed) {
                return discard();
            } finally {
                packet.release();
            }
        }

        private Appearance discard() {
            body = null;
            return null;
        }
    }

    private static BedrockSkinAppearance decode(final ByteBuf input) {
        final String arms = input.readBoolean() ? "slim" : "wide";
        final boolean persona = input.readBoolean(), premium = input.readBoolean();
        final String patch = string(input, 65536), geometry = string(input, 1048576);
        final var skin = IMAGE.read(input);
        final var cape = IMAGE.read(input);
        final int count = input.readUnsignedByte();
        if (count > 16) throw new IllegalArgumentException("Too many skin animations");
        final var animations = new ArrayList<BedrockSkinAppearance.Animation>(count);
        for (int i = 0; i < count; i++) {
            final int type = input.readInt();
            final float frames = input.readFloat();
            final int expression = input.readInt();
            animations.add(new BedrockSkinAppearance.Animation(IMAGE.read(input), type, frames, expression));
        }
        if (input.isReadable()) throw new IllegalArgumentException("Trailing skin data");
        return new BedrockSkinAppearance(skin, cape, patch, geometry, arms, persona, premium, animations);
    }

    private static String string(final ByteBuf input, final int limit) {
        final int length = input.readInt();
        if (length < 0 || length > limit || length > input.readableBytes()) throw new IllegalArgumentException("Invalid skin metadata");
        return input.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }
}
