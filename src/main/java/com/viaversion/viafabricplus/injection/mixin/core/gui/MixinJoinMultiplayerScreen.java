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

package com.viaversion.viafabricplus.injection.mixin.core.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.settings.impl.Orientation;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.screen.impl.bedrock.BedrockWorldsScreen;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.FeaturedServers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class MixinJoinMultiplayerScreen extends Screen {

    @Unique
    private static final int VIAFABRICPLUS_CORNER_BUTTON_WIDTH = 98;

    @Unique
    private static final int VIAFABRICPLUS_CORNER_BUTTON_STEP = Button.DEFAULT_HEIGHT + 4;

    @Unique
    private static final int VIAFABRICPLUS_TAB_WIDTH = 100;

    @Shadow
    @Final
    private HeaderAndFooterLayout layout;

    @Shadow
    protected ServerSelectionList serverSelectionList;

    @Shadow
    private ServerList servers;

    @Shadow
    private Button editButton;

    @Shadow
    private Button deleteButton;

    @Unique
    private ServerList viaFabricPlus$featuredServers;

    @Unique
    private Button viaFabricPlus$serversTab;

    @Unique
    private Button viaFabricPlus$featuredTab;

    @Unique
    private int viaFabricPlus$extraHeaderHeight;

    @Unique
    private int viaFabricPlus$extraFooterHeight;

    @Unique
    private Button viaFabricPlus$button;

    @Unique
    private Button viaFabricPlus$bedrockFriendsButton;

    @Unique
    private boolean viaFabricPlus$replacePort;

    @Unique
    private boolean viaFabricPlus$bedrockSelected;

    @Shadow
    protected abstract void refreshServerList();

    public MixinJoinMultiplayerScreen(Component title) {
        super(title);
    }

    @WrapOperation(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addTitleHeader(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;)V"))
    private void addServerTabs(final HeaderAndFooterLayout instance, final Component title, final Font font, final Operation<Void> original) {
        final LinearLayout header = instance.addToHeader(LinearLayout.vertical().spacing(4));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(title, font));
        final LinearLayout tabs = header.addChild(LinearLayout.horizontal().spacing(4));
        this.viaFabricPlus$serversTab = tabs.addChild(Button
            .builder(Component.translatable("featured_servers.viafabricplus.servers"), _ -> this.viaFabricPlus$openTab(false))
            .width(VIAFABRICPLUS_TAB_WIDTH).build());
        this.viaFabricPlus$featuredTab = tabs.addChild(Button
            .builder(Component.translatable("featured_servers.viafabricplus.featured"), _ -> this.viaFabricPlus$openTab(true))
            .width(VIAFABRICPLUS_TAB_WIDTH).build());
        this.viaFabricPlus$updateTabs();
    }

    @WrapOperation(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/multiplayer/ServerSelectionList;updateOnlineServers(Lnet/minecraft/client/multiplayer/ServerList;)V"))
    private void showOpenTab(final ServerSelectionList instance, final ServerList servers, final Operation<Void> original) {
        this.viaFabricPlus$featuredServers = FeaturedServers.createList(this.minecraft);
        original.call(instance, FeaturedServers.isTabOpen() ? this.viaFabricPlus$featuredServers : servers);
    }

    @Unique
    private void viaFabricPlus$openTab(final boolean featured) {
        FeaturedServers.setTabOpen(featured);
        this.viaFabricPlus$updateTabs();
        this.serverSelectionList.setSelected(null);
        this.serverSelectionList.updateOnlineServers(featured ? this.viaFabricPlus$featuredServers : this.servers);
        this.serverSelectionList.setScrollAmount(0);
    }

    @Unique
    private void viaFabricPlus$updateTabs() {
        this.viaFabricPlus$serversTab.active = FeaturedServers.isTabOpen();
        this.viaFabricPlus$featuredTab.active = !FeaturedServers.isTabOpen();
    }

    @Inject(method = "onSelectedChange", at = @At("TAIL"))
    private void keepFeaturedServersFixed(final CallbackInfo ci) {
        if (FeaturedServers.isTabOpen()) {
            this.editButton.active = false;
            this.deleteButton.active = false;
        }
    }

    // A new server belongs to the player's own list, so show it there.
    @Inject(method = "addServerCallback", at = @At("HEAD"))
    private void showAddedServer(final boolean result, final CallbackInfo ci) {
        if (result && FeaturedServers.isTabOpen()) {
            this.viaFabricPlus$openTab(false);
        }
    }

    @Inject(method = "onClose", at = @At("HEAD"))
    private void resetTab(final CallbackInfo ci) {
        FeaturedServers.setTabOpen(false);
    }

    @Inject(method = "repositionElements", at = @At("HEAD"))
    private void reserveSpaceForCornerButtons(CallbackInfo ci) {
        final Orientation orientation = ViaFabricPlusImpl.impl().options().multiplayerScreenButtonOrientation().value();
        final boolean bottomCorner = orientation == Orientation.LEFT_BOTTOM || orientation == Orientation.RIGHT_BOTTOM;
        final boolean topCorner = orientation == Orientation.LEFT_TOP || orientation == Orientation.RIGHT_TOP;
        final int cornerWidth = VIAFABRICPLUS_CORNER_BUTTON_WIDTH + 5 + 4;
        // Vanilla centers the 308-pixel footer. Raise both rows when the corner buttons would overlap them.
        final int extraFooterHeight = bottomCorner && this.width < 308 + 2 * cornerWidth
            ? 44 + 2 * VIAFABRICPLUS_CORNER_BUTTON_STEP : 0;
        this.layout.setFooterHeight(this.layout.getFooterHeight() - this.viaFabricPlus$extraFooterHeight + extraFooterHeight);
        this.viaFabricPlus$extraFooterHeight = extraFooterHeight;

        final int baseHeaderHeight = this.layout.getHeaderHeight() - this.viaFabricPlus$extraHeaderHeight;
        final int cornerHeight = 5 + VIAFABRICPLUS_CORNER_BUTTON_STEP + Button.DEFAULT_HEIGHT + 4;
        // The title and the tabs below it are centered in the header together.
        // Narrow windows shrink the tabs to keep them between the corner buttons.
        final int tabWidth = topCorner ? Math.clamp((this.width - 2 * cornerWidth - 4) / 2, 50, VIAFABRICPLUS_TAB_WIDTH) : VIAFABRICPLUS_TAB_WIDTH;
        this.viaFabricPlus$serversTab.setWidth(tabWidth);
        this.viaFabricPlus$featuredTab.setWidth(tabWidth);
        final int contentWidth = Math.max(this.font.width(this.title), 2 * tabWidth + 4);
        final int contentHeight = this.font.lineHeight + 4 + Button.DEFAULT_HEIGHT;
        final boolean contentOverlapsCorner = topCorner && this.width < contentWidth + 2 * cornerWidth;
        final int headerHeight = contentOverlapsCorner ? 2 * cornerHeight + contentHeight
            : Math.max(topCorner ? cornerHeight : 0, contentHeight + 10);
        final int extraHeaderHeight = Math.max(0, headerHeight - baseHeaderHeight);
        this.layout.setHeaderHeight(baseHeaderHeight + extraHeaderHeight);
        this.viaFabricPlus$extraHeaderHeight = extraHeaderHeight;
    }

    @Inject(method = "repositionElements", at = @At("RETURN"))
    private void addCornerButtons(CallbackInfo ci) {
        final Orientation orientation = ViaFabricPlusImpl.impl().options().multiplayerScreenButtonOrientation().value();
        if (orientation == Orientation.NONE) {
            if (this.viaFabricPlus$button != null) {
                this.removeWidget(this.viaFabricPlus$button);
                this.removeWidget(this.viaFabricPlus$bedrockFriendsButton);
            }
            return;
        }
        if (this.viaFabricPlus$button == null) {
            this.viaFabricPlus$button = Button
                .builder(Component.nullToEmpty("ViaFabricPlus"), _ -> ViaFabricPlus.api().screens().openViaFabricPlusScreen(this))
                .size(VIAFABRICPLUS_CORNER_BUTTON_WIDTH, Button.DEFAULT_HEIGHT)
                .build();
            this.viaFabricPlus$bedrockFriendsButton = Button
                .builder(Component.translatable("bedrock_worlds.viafabricplus.friends_shortcut"), _ -> BedrockWorldsScreen.INSTANCE.open(this))
                .size(VIAFABRICPLUS_CORNER_BUTTON_WIDTH, Button.DEFAULT_HEIGHT)
                .build();
        }
        if (!this.children().contains(this.viaFabricPlus$button)) {
            this.addRenderableWidget(this.viaFabricPlus$button);
            this.addRenderableWidget(this.viaFabricPlus$bedrockFriendsButton);
        }
        orientation.getPositioner().setPosition(this.viaFabricPlus$button, this.width, this.height);
        final boolean bottomCorner = orientation == Orientation.LEFT_BOTTOM || orientation == Orientation.RIGHT_BOTTOM;
        this.viaFabricPlus$bedrockFriendsButton.setPosition(this.viaFabricPlus$button.getX(),
            this.viaFabricPlus$button.getY() + (bottomCorner ? -VIAFABRICPLUS_CORNER_BUTTON_STEP : VIAFABRICPLUS_CORNER_BUTTON_STEP));
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void rememberServerListOptions(CallbackInfo ci) {
        this.viaFabricPlus$replacePort = BedrockSettings.INSTANCE.replaceDefaultPort.getValue();
        this.viaFabricPlus$bedrockSelected = ProtocolTranslator.isBedrock(ProtocolTranslator.getSelectedVersion());
    }

    // Returning from settings can reuse cached pings, including for entries independently set to Bedrock.
    @Inject(method = "tick", at = @At("TAIL"))
    private void refreshPortSelection(CallbackInfo ci) {
        final boolean portChanged = this.viaFabricPlus$replacePort != BedrockSettings.INSTANCE.replaceDefaultPort.getValue();
        final boolean bedrock = ProtocolTranslator.isBedrock(ProtocolTranslator.getSelectedVersion());
        if (portChanged) ViaFabricPlusImpl.impl().settings().save();
        if (portChanged || this.viaFabricPlus$bedrockSelected != bedrock) {
            this.refreshServerList();
        }
    }

}
