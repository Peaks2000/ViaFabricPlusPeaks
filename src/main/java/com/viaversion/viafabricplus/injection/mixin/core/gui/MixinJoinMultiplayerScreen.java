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

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.settings.impl.Orientation;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.screen.impl.bedrock.BedrockWorldsScreen;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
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

    @Shadow
    @Final
    private HeaderAndFooterLayout layout;

    @Unique
    private int viaFabricPlus$extraHeaderHeight;

    @Unique
    private int viaFabricPlus$extraFooterHeight;

    @Unique
    private Button viaFabricPlus$button;

    @Unique
    private Button viaFabricPlus$bedrockFriendsButton;

    @Unique
    private Button viaFabricPlus$portButton;

    @Unique
    private boolean viaFabricPlus$replacePort;

    @Shadow
    protected abstract void refreshServerList();

    public MixinJoinMultiplayerScreen(Component title) {
        super(title);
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
        final boolean titleOverlapsCorner = topCorner && this.width < this.font.width(this.title) + 2 * cornerWidth;
        final int headerHeight = titleOverlapsCorner ? 2 * cornerHeight + this.font.lineHeight : cornerHeight;
        final int extraHeaderHeight = topCorner ? Math.max(0, headerHeight - baseHeaderHeight) : 0;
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
                this.removeWidget(this.viaFabricPlus$portButton);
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
            final int port = ProtocolConstants.BEDROCK_DEFAULT_PORT;
            this.viaFabricPlus$replacePort = BedrockSettings.INSTANCE.replaceDefaultPort.getValue();
            this.viaFabricPlus$portButton = Button
                .builder(CommonComponents.optionStatus(Component.translatable("bedrock_settings.viafabricplus.port_short", port), this.viaFabricPlus$replacePort), _ -> {
                    BedrockSettings.INSTANCE.replaceDefaultPort.setValue(!this.viaFabricPlus$replacePort);
                    ViaFabricPlusImpl.impl().settings().save();
                    this.refreshServerList();
                })
                .tooltip(Tooltip.create(Component.translatable("bedrock_settings.viafabricplus.port_tooltip", port)))
                .size(VIAFABRICPLUS_CORNER_BUTTON_WIDTH, Button.DEFAULT_HEIGHT)
                .build();
            this.viaFabricPlus$portButton.setVisible(ProtocolTranslator.isBedrock(ProtocolTranslator.getSelectedVersion()));
        }
        if (!this.children().contains(this.viaFabricPlus$button)) {
            this.addRenderableWidget(this.viaFabricPlus$button);
            this.addRenderableWidget(this.viaFabricPlus$bedrockFriendsButton);
            this.addRenderableWidget(this.viaFabricPlus$portButton);
        }
        orientation.getPositioner().setPosition(this.viaFabricPlus$button, this.width, this.height);
        this.viaFabricPlus$portButton.setPosition(this.width - this.viaFabricPlus$button.getRight(), this.viaFabricPlus$button.getY());
        final boolean bottomCorner = orientation == Orientation.LEFT_BOTTOM || orientation == Orientation.RIGHT_BOTTOM;
        this.viaFabricPlus$bedrockFriendsButton.setPosition(this.viaFabricPlus$button.getX(),
            this.viaFabricPlus$button.getY() + (bottomCorner ? -VIAFABRICPLUS_CORNER_BUTTON_STEP : VIAFABRICPLUS_CORNER_BUTTON_STEP));
    }

    // Returning from the version or settings screen can reuse this list and its cached pings.
    @Inject(method = "tick", at = @At("TAIL"))
    private void refreshPortSelection(CallbackInfo ci) {
        if (this.viaFabricPlus$portButton == null) return;
        final boolean bedrock = ProtocolTranslator.isBedrock(ProtocolTranslator.getSelectedVersion());
        if (this.viaFabricPlus$portButton.isVisible() != bedrock
            || (bedrock && this.viaFabricPlus$replacePort != BedrockSettings.INSTANCE.replaceDefaultPort.getValue())) {
            this.refreshServerList();
        }
    }

}
