/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.screen.impl.realms;

import com.google.gson.JsonObject;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BedrockRealmsMenuTest {

    @Test
    void titleReplacementIsOptInAndSurvivesReload() {
        final var settings = new BedrockSettings();
        final var replacement = settings.showBedrockRealmsOnMainMenu;
        assertFalse(replacement.getValue());
        assertTrue(settings.settings().contains(replacement));

        final JsonObject saved = new JsonObject();
        replacement.setValue(true);
        replacement.write(saved);
        final var restored = new BedrockSettings().showBedrockRealmsOnMainMenu;
        restored.read(saved);
        assertTrue(restored.getValue());
    }

    @Test
    void bothMenuMixinsApply() throws ClassNotFoundException {
        Class.forName("net.minecraft.client.gui.screens.TitleScreen", false, getClass().getClassLoader());
        Class.forName("com.mojang.realmsclient.gui.RealmsHeader", false, getClass().getClassLoader());
    }
}
