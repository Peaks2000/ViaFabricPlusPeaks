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

package com.viaversion.viafabricplus.screen.impl.protocol;

import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import com.viaversion.viafabricplus.screen.base.VFPScreen;
import com.viaversion.viafabricplus.screen.base.list.VFPListEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

public final class ProtocolSlot extends VFPListEntry {

    private static final SpriteId AUTO_DETECT_ICON = ProtocolVersionMetadata.sprite("item/spyglass");

    private static final int ICON_SIZE = 16;
    private static final int TEXT_OFFSET = SLOT_MARGIN + ICON_SIZE + SLOT_MARGIN;
    private static final int SELECTED_COLOR = VFPScreen.ACCENT_COLOR;
    private static final int SELECTED_BACKGROUND_COLOR = 0x4058A6FF; // ACCENT_COLOR at 25% opacity
    private static final int SUBTITLE_COLOR = 0xFFAAAAAA;

    private final ProtocolChoice choice;
    private final Component label;
    private final AbstractProtocolSelectionScreen screen;
    private final @Nullable ProtocolVersionMetadata metadata;
    private final SpriteId icon;

    public ProtocolSlot(final ProtocolChoice choice, final AbstractProtocolSelectionScreen screen) {
        this.choice = choice;
        this.label = choice.label();
        this.screen = screen;
        this.metadata = ProtocolVersionMetadata.of(choice.version());
        this.icon = resolveIcon(choice.version());
    }

    private static SpriteId resolveIcon(final ProtocolVersion protocolVersion) {
        // Auto Detect is no Minecraft version and therefore has no metadata to take an icon from
        if (protocolVersion == ProtocolTranslation.AUTO_DETECT_VERSION) {
            return AUTO_DETECT_ICON;
        }

        return ProtocolVersionMetadata.icon(protocolVersion);
    }

    @Override
    public @NonNull Component getNarration() {
        return this.label;
    }

    @Override
    public void mappedMouseClicked() {
        if (this.screen.selectable()) {
            this.choice.select(this.screen::select);
        }
    }

    @Override
    public void mappedRender(final GuiGraphicsExtractor context, final int entryWidth, final int entryHeight) {
        final boolean selectable = this.screen.selectable();
        final boolean selected = this.screen.selected(this.choice.version()) && this.choice.matchesTransport();
        if (selected && selectable) {
            context.fill(0, 0, entryWidth, entryHeight, SELECTED_BACKGROUND_COLOR);
        }

        context.blitSprite(GuiPipeline.TEXTURED, context.getSprite(this.icon), SLOT_MARGIN, (entryHeight - ICON_SIZE) / 2, ICON_SIZE, ICON_SIZE);

        final Font font = Minecraft.getInstance().font;
        final int nameColor = !selectable ? CommonColors.GRAY : selected ? SELECTED_COLOR : -1;
        final int centeredY = entryHeight / 2 - font.lineHeight / 2;

        if (this.metadata == null || this.choice.transport() != null) {
            context.text(font, this.label, TEXT_OFFSET, centeredY, nameColor);
            return;
        }

        final int subtitleColor = !selectable ? CommonColors.GRAY : SUBTITLE_COLOR;
        final Component releaseDate = this.metadata.formattedReleaseDate();
        final int releaseDateX = entryWidth - SLOT_MARGIN - font.width(releaseDate);
        context.text(font, releaseDate, releaseDateX, centeredY, subtitleColor);

        if (this.metadata.title() == null) {
            // Versions without an update name only have a single line of text to center
            context.text(font, this.label, TEXT_OFFSET, centeredY, nameColor);
            return;
        }

        context.text(font, this.label, TEXT_OFFSET, entryHeight / 2 - font.lineHeight - 1, nameColor);

        // Long update names are cut off instead of overlapping the release date
        context.enableScissor(TEXT_OFFSET, 0, releaseDateX - SLOT_MARGIN, entryHeight);
        context.text(font, this.metadata.title(), TEXT_OFFSET, entryHeight / 2 + 1, subtitleColor);
        context.disableScissor();
    }

}
