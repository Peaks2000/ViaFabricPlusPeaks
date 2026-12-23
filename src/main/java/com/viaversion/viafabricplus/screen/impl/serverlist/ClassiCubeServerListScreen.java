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

package com.viaversion.viafabricplus.screen.impl.serverlist;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.features.global.ClassiCubeAccount;
import com.viaversion.viafabricplus.features.rendering.ShaderDisabler.ConnectionType;
import com.viaversion.viafabricplus.protocoltranslator.impl.provider.vialegacy.ViaFabricPlusClassicMPPassProvider;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.screen.base.VFPTabbedScreen;
import com.viaversion.viafabricplus.screen.base.list.VFPListEntry;
import com.viaversion.viafabricplus.screen.base.list.VFPTextEntry;
import com.viaversion.viafabricplus.screen.impl.classic4j.ClassiCubeServerListSupport;
import com.viaversion.viafabricplus.settings.impl.ClassiCubeSettings;
import com.viaversion.viafabricplus.util.network.ConnectionUtil;
import de.florianreuth.classic4j.ClassiCubeHandler;
import de.florianreuth.classic4j.api.LoginProcessHandler;
import de.florianreuth.classic4j.model.classicube.account.CCAccount;
import de.florianreuth.classic4j.model.classicube.server.CCServerInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.raphimc.vialegacy.api.LegacyProtocolVersion;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

public final class ClassiCubeServerListScreen extends VFPTabbedScreen<ClassiCubeServerListScreen.ServerTab> {

    public static final Component TITLE = Component.nullToEmpty("ClassiCube");
    private static final int ROW_WIDTH = 360;

    private static @Nullable List<CCServerInfo> serverList;
    private static boolean loading;

    // Servers joined by their address or play link are added to the saved servers
    private final ManualConnectScreen manualConnectScreen = new ManualConnectScreen(Component.translatable("classicube.viafabricplus.play_link_hint"), false,
        (address, _) -> joinSaved(address, address));

    public ClassiCubeServerListScreen() {
        super(TITLE, true);
    }

    public static boolean loggedIn() {
        return ClassiCubeAccount.get() != null;
    }

    @Override
    protected void init() {
        // Started before the tabs are built, so they can show the state of the request
        if (loggedIn() && serverList == null) {
            this.load();
        }

        super.init();

        this.addFooter(Button.builder(Component.translatable("base.viafabricplus.refresh"), _ -> {
            serverList = null;
            this.load();
            this.rebuildWidgets();
        }).build(), Button.builder(ManualConnectScreen.TITLE, _ -> this.manualConnectScreen.open(this)).build(), Button.builder(Component.translatable("base.viafabricplus.logout"), _ -> {
            ClassiCubeAccount.set(null);
            serverList = null;
            this.onClose();
        }).build());
    }

    @Override
    protected List<ServerTab> tabs() {
        return List.of(ServerTab.values());
    }

    @Override
    protected Component tabTitle(final ServerTab tab) {
        return tab.title;
    }

    @Override
    protected int entryHeight() {
        return (this.font.lineHeight + 2) * 3; // title is 2
    }

    @Override
    protected int rowWidth(final int screenWidth) {
        return Math.min(ROW_WIDTH, screenWidth - 20);
    }

    @Override
    protected List<VFPListEntry> entries(final ServerTab tab) {
        if (tab == ServerTab.SAVED) {
            final List<VFPListEntry> servers = this.savedServers("");
            return servers.isEmpty() ? List.of(new VFPTextEntry(Component.translatable("classicube.viafabricplus.no_saved_servers"))) : servers;
        }

        if (serverList == null) { // The servers are either still loading or the request failed
            return List.of(new VFPTextEntry(loading
                ? Component.translatable("classicube.viafabricplus.loading")
                : Component.translatable("base.viafabricplus.something_went_wrong")));
        }

        return serverList.stream().<VFPListEntry>map(ServerSlot::new).toList();
    }

    @Override
    protected List<VFPListEntry> results(final String query) {
        final List<VFPListEntry> results = new ArrayList<>(this.savedServers(query));
        if (serverList != null) {
            serverList.stream().filter(server -> matches(server, query)).map(ServerSlot::new).forEach(results::add);
        }
        return results;
    }

    private List<VFPListEntry> savedServers(final String query) {
        return SaveManager.INSTANCE.getClassiCubeServerSave().getServers().stream()
            .filter(address -> ClassiCubeServerListSupport.matchesSavedQuery(address, query))
            .<VFPListEntry>map(SavedServerSlot::new)
            .toList();
    }

    private static boolean matches(final CCServerInfo server, final String query) {
        return server.name().toLowerCase(Locale.ROOT).contains(query) || server.software().toLowerCase(Locale.ROOT).contains(query) || server.ip().toLowerCase(Locale.ROOT).contains(query);
    }

    private static void joinSaved(final String target, final @Nullable String saveAddress) {
        com.viaversion.viafabricplus.screen.impl.classic4j.ClassiCubeServerListScreen.join(target, saveAddress, throwable -> {
            ViaFabricPlusImpl.impl().logger().error("Error while joining a ClassiCube server!", throwable);
            showToast(Component.translatable("base.viafabricplus.something_went_wrong"));
        });
    }

    // Guarded against the screen being rebuilt while the request is still running, which would send it again
    private void load() {
        if (loading) {
            return;
        }

        loading = true;
        if (ClassiCubeAccount.authenticated()) {
            this.requestServers();
            return;
        }

        // Without a session the API omits the addresses of the servers, so a restored account logs in again first
        ClassiCubeAccount.authenticate(null, new LoginProcessHandler() {

            @Override
            public void handleSuccessfulLogin(final CCAccount account) {
                requestServers();
            }

            @Override
            public void handleMfa(final CCAccount account) {
                loading = false;
                showToast(Component.translatable("classic4j_library.viafabricplus.error.logincode"));
                ViaFabricPlusImpl.impl().screens().classiCubeMFAScreen().open(prevScreen);
            }

            @Override
            public void handleException(final Throwable throwable) {
                fail(throwable);
            }
        });
    }

    private void requestServers() {
        ClassiCubeHandler.requestServerList(ClassiCubeAccount.get(), response -> {
            serverList = new ArrayList<>(response.servers());
            loading = false;
            Minecraft.getInstance().execute(this::rebuildWidgets);
        }, this::fail);
    }

    private void fail(final Throwable throwable) {
        loading = false;
        ViaFabricPlusImpl.impl().logger().error("Error while loading ClassiCube servers!", throwable);
        showToast(Component.translatable("base.viafabricplus.something_went_wrong"));
        Minecraft.getInstance().execute(this::rebuildWidgets); // Replaces the loading text of the list
    }

    public static class ServerSlot extends VFPListEntry {

        private static final int ICON_SIZE = 24;
        private static final int TEXT_OFFSET = SLOT_MARGIN + ICON_SIZE + SLOT_MARGIN;

        private final CCServerInfo classiCubeServerInfo;

        public ServerSlot(CCServerInfo classiCubeServerInfo) {
            this.classiCubeServerInfo = classiCubeServerInfo;
        }

        @Override
        public @NonNull Component getNarration() {
            return Component.nullToEmpty(classiCubeServerInfo.name());
        }

        @Override
        public void mappedMouseClicked() {
            ViaFabricPlusClassicMPPassProvider.classicubeMPPass = classiCubeServerInfo.mpPass();
            ConnectionUtil.connect(classiCubeServerInfo.name(), classiCubeServerInfo.ip() + ":" + classiCubeServerInfo.port(),
                ClassiCubeSettings.INSTANCE.automaticallySelectCPEInClassiCubeServerList.getValue() ? LegacyProtocolVersion.c0_30cpe : null, ConnectionType.CLASSICUBE);
        }

        @Override
        public void mappedRender(GuiGraphicsExtractor context, int entryWidth, int entryHeight) {
            context.blit(GuiPipeline.TEXTURED, FaviconTexture.MISSING_LOCATION, SLOT_MARGIN, (entryHeight - ICON_SIZE) / 2, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

            final Font font = Minecraft.getInstance().font;
            final int nameY = entryHeight / 2 - font.lineHeight - 1;
            final int softwareY = entryHeight / 2 + 1;

            final String players = classiCubeServerInfo.players() + "/" + classiCubeServerInfo.maxPlayers();
            final int playersX = entryWidth - font.width(players) - SLOT_MARGIN;
            context.text(font, players, playersX, nameY, -1);

            // Long names and software names are cut off instead of overlapping the player count
            context.enableScissor(TEXT_OFFSET, 0, playersX - SLOT_MARGIN, entryHeight);
            context.text(font, classiCubeServerInfo.name(), TEXT_OFFSET, nameY, -1);
            // The software name carries its own colors
            context.text(font, classiCubeServerInfo.software().replace('&', ChatFormatting.PREFIX_CODE), TEXT_OFFSET, softwareY, -1);
            context.disableScissor();
        }
    }

    private final class SavedServerSlot extends VFPListEntry {

        private static final int DETAILS_COLOR = 0xFFAAAAAA;

        private final String address;

        private SavedServerSlot(final String address) {
            this.address = address;
        }

        @Override
        public @NonNull Component getNarration() {
            return Component.literal(this.address);
        }

        @Override
        public boolean mouseClicked(final MouseButtonEvent click, final boolean doubled) {
            if (click.isLeftMouse() && click.hasShiftDown()) {
                SaveManager.INSTANCE.getClassiCubeServerSave().removeServer(this.address);
                ClassiCubeServerListScreen.this.rebuildWidgets();
                return true;
            }
            return super.mouseClicked(click, doubled);
        }

        @Override
        public void mappedMouseClicked() {
            joinSaved(this.address, null);
        }

        @Override
        public void mappedRender(final GuiGraphicsExtractor context, final int entryWidth, final int entryHeight) {
            final Font font = Minecraft.getInstance().font;

            context.enableScissor(SLOT_MARGIN, 0, entryWidth - SLOT_MARGIN, entryHeight);
            context.text(font, this.address, SLOT_MARGIN, entryHeight / 2 - font.lineHeight - 1, -1);
            context.text(font, Component.translatable("classicube.viafabricplus.delete_hint"), SLOT_MARGIN, entryHeight / 2 + 1, DETAILS_COLOR);
            context.disableScissor();
        }

    }

    public enum ServerTab {

        LISTED(Component.translatable("classicube.viafabricplus.featured_servers")),
        SAVED(Component.translatable("classicube.viafabricplus.my_servers"));

        private final Component title;

        ServerTab(final Component title) {
            this.title = title;
        }

    }

}
