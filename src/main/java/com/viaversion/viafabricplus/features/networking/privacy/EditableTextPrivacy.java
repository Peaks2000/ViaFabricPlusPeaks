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

package com.viaversion.viafabricplus.features.networking.privacy;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.locale.Language;
import com.viaversion.viafabricplus.settings.impl.PrivacySettings;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.TranslatableContents;

public final class EditableTextPrivacy {

    private EditableTextPrivacy() {
    }

    public static String getEditableText(final Component component) {
        if (!PrivacySettings.INSTANCE.privacyMode.isActive()) {
            return component.getString();
        }
        final StringBuilder text = new StringBuilder();
        appendServerText(component, text);
        return text.toString();
    }

    /**
     * Minecraft's own English item and block names. They are read from the game files, so mods and resource packs cannot
     * change them and every client answers the same, without filling rename boxes with translation keys.
     */
    private static final class VanillaNames {
        private static final Map<String, String> NAMES = load();

        private static Map<String, String> load() {
            final Map<String, String> names = new HashMap<>();
            try (InputStream stream = Language.class.getResourceAsStream("/assets/minecraft/lang/en_us.json")) {
                if (stream != null) {
                    final JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                    json.entrySet().stream()
                        .filter(entry -> entry.getKey().startsWith("item.minecraft.") || entry.getKey().startsWith("block.minecraft."))
                        .forEach(entry -> names.put(entry.getKey(), entry.getValue().getAsString()));
                }
            } catch (IOException ignored) {
            }
            return names;
        }
    }

    private static void appendServerText(final Component component, final StringBuilder text) {
        // Editable text is returned to the server, so resolving local resources here exposes installed mods and bindings.
        switch (component.getContents()) {
            case TranslatableContents translation -> text.append(translation.getFallback() != null ? translation.getFallback()
                : VanillaNames.NAMES.getOrDefault(translation.getKey(), translation.getKey()));
            case KeybindContents keybind -> text.append(keybind.getName());
            case ObjectContents object -> {
                if (object.fallback().isPresent()) {
                    appendServerText(object.fallback().get(), text);
                } else {
                    text.append(object.contents().defaultFallback());
                }
            }
            default -> component.getContents().visitUnbounded(value -> {
                text.append(value);
                return Optional.empty();
            });
        }
        for (Component sibling : component.getSiblings()) {
            appendServerText(sibling, text);
        }
    }
}
