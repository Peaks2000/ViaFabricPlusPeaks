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

package com.viaversion.viafabricplus.screen.impl.bedrock;

import com.viaversion.viafabricplus.screen.VFPList;
import com.viaversion.viafabricplus.screen.VFPListEntry;
import com.viaversion.viafabricplus.screen.VFPScreen;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockServerStatus;
import com.viaversion.viafabricplus.util.bedrock.FeaturedServers;
import com.viaversion.viafabricplus.util.network.ConnectionUtil;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.network.chat.Component;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import org.jspecify.annotations.NonNull;

public final class FeaturedServersScreen extends VFPScreen {

    public static final FeaturedServersScreen INSTANCE = new FeaturedServersScreen();

    private static final Component PINGING = Component.translatable("multiplayer.status.pinging");
    private static final Component UNREACHABLE = Component.translatable("multiplayer.status.no_connection");

    // Only used on the client thread
    private final Map<FeaturedServers.Server, Component> statuses = new HashMap<>();
    private int request;

    private FeaturedServersScreen() {
        super(Component.translatable("screen.viafabricplus.featured_servers"), true);
    }

    @Override
    public void open(final Screen prevScreen) {
        this.pingServers();
        super.open(prevScreen);
    }

    @Override
    protected void init() {
        super.init();
        this.setupDefaultSubtitle();
        final int entryHeight = (this.font.lineHeight + 2) * 3;
        this.addRenderableWidget(new SlotList(this.minecraft, this.width, this.height, 3 + 3 + entryHeight, -5, entryHeight));
        this.addRefreshButton(this::pingServers);
    }

    private void pingServers() {
        final int current = ++this.request;
        this.statuses.clear();
        for (final FeaturedServers.Server server : FeaturedServers.SERVERS) {
            Thread.startVirtualThread(() -> {
                final Component status = ping(server);
                Minecraft.getInstance().execute(() -> {
                    if (current == this.request) {
                        this.statuses.put(server, status);
                    }
                });
            });
        }
    }

    private static Component ping(final FeaturedServers.Server server) {
        try {
            final var address = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(server.address()))
                .orElseThrow(UnknownHostException::new);
            final ServerData data = new ServerData(server.name(), server.address(), ServerData.Type.OTHER);
            BedrockServerStatus.ping(data, address.asInetSocketAddress(), BedrockSettings.INSTANCE.serverTransport());
            return data.status;
        } catch (final IOException | RuntimeException e) {
            return UNREACHABLE;
        }
    }

    private final class SlotList extends VFPList {

        private SlotList(final Minecraft client, final int width, final int height, final int top, final int bottom, final int entryHeight) {
            super(client, width, height, top, bottom, entryHeight);
            FeaturedServers.SERVERS.forEach(server -> this.addEntry(new ServerSlot(server)));
        }

        @Override
        public int getRowWidth() {
            return Math.min(super.getRowWidth() + 140, this.width - 20);
        }

    }

    private final class ServerSlot extends VFPListEntry {

        private final FeaturedServers.Server server;

        private ServerSlot(final FeaturedServers.Server server) {
            this.server = server;
        }

        @Override
        public @NonNull Component getNarration() {
            return Component.literal(this.server.name());
        }

        @Override
        public void mappedMouseClicked(final double mouseX, final double mouseY, final int button) {
            ConnectionUtil.connect(this.server.name(), this.server.address(), BedrockProtocolVersion.BEDROCK_LATEST);
        }

        @Override
        public void mappedRender(final GuiGraphicsExtractor context, final int x, final int y, final int entryWidth, final int entryHeight, final int mouseX, final int mouseY, final boolean hovered, final float tickDelta) {
            final Font font = Minecraft.getInstance().font;
            final int nameY = entryHeight / 2 - font.lineHeight - 1;
            context.text(font, this.server.name(), SLOT_MARGIN, nameY, -1);
            context.text(font, this.server.address(), SLOT_MARGIN, entryHeight / 2 + 1, 0xFFAAAAAA);
            final Component status = FeaturedServersScreen.this.statuses.getOrDefault(this.server, PINGING);
            context.text(font, status, entryWidth - font.width(status) - SLOT_MARGIN, nameY, -1);
            final Component banRisk = this.server.banRisk().component();
            context.text(font, banRisk, entryWidth - font.width(banRisk) - SLOT_MARGIN, entryHeight / 2 + 1, -1);
        }

    }

}
