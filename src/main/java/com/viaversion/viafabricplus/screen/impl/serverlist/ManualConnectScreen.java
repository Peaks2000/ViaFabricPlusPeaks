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

package com.viaversion.viafabricplus.screen.impl.serverlist;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.screen.base.VFPPopup;
import com.viaversion.viafabricplus.screen.impl.PerServerVersionScreen;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

/**
 * Joins a server which isn't part of the server list the popup was opened from.
 */
public final class ManualConnectScreen extends VFPPopup {

    public static final Component TITLE = Component.translatable("base.viafabricplus.manual_ip");

    private static final int BODY_WIDTH = 260;
    private static final int MAX_ADDRESS_LENGTH = 2_048; // Play links are longer than normal addresses
    private static final int MARGIN = 4;

    private final Component hint;
    private final boolean versionSelection;
    private final BiConsumer<String, @Nullable ProtocolVersion> connect;

    private String address = "";
    private @Nullable ProtocolVersion version;

    private Button joinButton;

    /**
     * @param hint             the hint shown while the address field is empty
     * @param versionSelection whether the version of the server can be selected
     * @param connect          called with the address and the version, which is null if the target version should be used
     */
    public ManualConnectScreen(final Component hint, final boolean versionSelection, final BiConsumer<String, @Nullable ProtocolVersion> connect) {
        super(TITLE, BODY_WIDTH, (versionSelection ? 3 : 2) * (Button.DEFAULT_HEIGHT + MARGIN) + MARGIN);
        this.hint = hint;
        this.versionSelection = versionSelection;
        this.connect = connect;
    }

    @Override
    protected void initBody(final ScreenRectangle body) {
        final int x = body.left() + MARGIN;
        final int width = body.width() - 2 * MARGIN;
        int y = body.top() + MARGIN;

        final EditBox addressField = this.addRenderableWidget(new EditBox(this.font, x, y, width, Button.DEFAULT_HEIGHT, this.hint));
        addressField.setMaxLength(MAX_ADDRESS_LENGTH);
        addressField.setHint(this.hint);
        addressField.setValue(this.address);
        y += Button.DEFAULT_HEIGHT + MARGIN;

        if (this.versionSelection) {
            final ProtocolVersion shownVersion = this.version == null ? ViaFabricPlus.api().targetVersion() : this.version;
            this.addRenderableWidget(Button.builder(Component.translatable("base.viafabricplus.server_version", shownVersion.getName()), _ ->
                setScreen(new PerServerVersionScreen(this, selectedVersion -> {
                    this.version = selectedVersion;
                    this.open(this.prevScreen);
                }, () -> this.version))
            ).pos(x, y).size(width, Button.DEFAULT_HEIGHT).build());
            y += Button.DEFAULT_HEIGHT + MARGIN;
        }

        this.joinButton = this.addRenderableWidget(Button.builder(Component.translatable("classicube.viafabricplus.join_by_link"), _ -> this.join())
            .pos(x, y).size(width, Button.DEFAULT_HEIGHT).build());

        addressField.setResponder(text -> {
            this.address = text.trim();
            this.joinButton.active = !this.address.isEmpty();
        });
        this.joinButton.active = !this.address.isEmpty();
        this.setInitialFocus(addressField);
    }

    private void join() {
        if (!this.address.isEmpty()) {
            this.connect.accept(this.address, this.version);
        }
    }

    @Override
    public boolean keyPressed(final @NonNull KeyEvent event) {
        if (event.isConfirmation() && this.getFocused() instanceof EditBox) {
            this.join();
            return true;
        }
        return super.keyPressed(event);
    }

}
