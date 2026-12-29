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
package net.raphimc.viabedrock.protocol.rewriter;

import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.resourcepack.definition.HudDefinitions;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class FormTextTest {

    private static InMemoryContent formPack() {
        final var pack = new InMemoryContent();
        pack.putString("ui/_ui_defs.json", """
            {"ui_defs":["ui/pages/games.json","ui/pages/shop.json"]}
            """);
        pack.putString("ui/pages/games.json", """
            {"heading":{"bindings":[
                {"binding_name":"#title_text","binding_name_override":"#payload"},
                {"source_property_name":"(#payload - '&game_selector')"}]},
             "entry":{"bindings":[
                {"binding_name":"#form_button_text","binding_name_override":"#payload"},
                {"source_property_name":"(not ((#payload - '&selector_featured') = #payload))"},
                {"source_property_name":"(#payload - '`' - '&selector_favourite_empty' - '&selector_favourite_selected')"}]}}
            """);
        pack.putString("ui/pages/shop.json", """
            {"heading":{"bindings":[{"source_property_name":"(#title_text - '!market')"}]},
             "row":{"bindings":[{"source_property_name":"(#form_button_text - '#discount')"}]}}
            """);
        return pack;
    }

    @Test void selectorLabelsKeepNamesAndCountsWithoutLayoutMarkers() {
        final var forms = new HudDefinitions(List.of(formPack())).forms();
        final var layout = forms.forTitle("&game_selector");
        assertNotNull(layout);
        assertEquals("Game Selector", layout.title("&game_selector"));
        assertEquals("§bGame Selector", layout.title("§b&game_selector"));
        assertEquals("§aGames", layout.title("§aGames&game_selector"));
        assertEquals("SkyWars · 1.5K", forms.button(layout, "````SkyWars&selector_featured````1.5K"));
        assertEquals("BedWars", forms.button(layout, "````BedWars&selector_favourite_empty`"));
        assertEquals("Add favourite", forms.button(layout, "&selector_favourite_empty"));
        assertEquals("Remove favourite", forms.button(layout, "&selector_favourite_selected"));
    }

    @Test void buttonFlagsWorkWithLocalizedTitlesAndStayWithinTheirOwnLayouts() {
        final var forms = new HudDefinitions(List.of(formPack())).forms();
        assertNull(forms.forTitle("Favourite"));
        assertEquals("Add favourite", forms.button(forms.forTitle("Favoritos"), "&selector_favourite_empty"));
        final var market = forms.forTitle("!market");
        assertEquals("Market", market.title("!market"));
        assertEquals("Buy", forms.button(market, "#discount Buy"));
        assertEquals("Buy&selector_featured", forms.button(market, "Buy&selector_featured"));
        assertEquals("Keep `code`", forms.button(market, "Keep `code`"));
        assertEquals("BedWars&selector_featured_v2", forms.button(null, "BedWars&selector_featured_v2"));
        assertNull(forms.forTitle("&selector_featured"));
        assertNull(forms.forTitle("&game_selector_next"));
    }

    @Test void plainFormsAndUnrelatedControlsKeepTheirText() {
        final var unrelated = new InMemoryContent();
        unrelated.putString("ui/server_form.json", """
            {"text":{"bindings":[{"source_property_name":"(#player_name - '&selector_featured')"}]}}
            """);
        unrelated.putString("ui/hud_screen.json", """
            {"label":{"bindings":[{"source_property_name":"(#title_text - '&game_selector')"}]}}
            """);
        final var forms = new HudDefinitions(List.of(unrelated)).forms();
        assertNull(forms.forTitle("&game_selector"));
        for (String label : List.of("R&D", "Use `code`", "a@b.net", "SkyWars&selector_featured", "&selector_favourite_selected")) {
            assertEquals(label, forms.button(null, label));
        }
    }

    @Test void brokenOverrideShadowsLowerPriorityDefinitions() {
        final var override = new InMemoryContent();
        override.putString("ui/pages/games.json", "{");
        final var forms = new HudDefinitions(List.of(override, formPack())).forms();
        assertNull(forms.forTitle("&game_selector"));
        assertEquals("&selector_featured", forms.button(null, "&selector_featured"));
        assertNotNull(forms.forTitle("!market"));
    }

    @Test void paddedButtonsKeepNamesAndCountsWithoutVisibleTabGlyphs() {
        assertEquals("§aSkyWars · §79436 playing", FormText.buttonLabel("§aSkyWars" + "\t".repeat(92) + "§79436 playing"));
        assertEquals("Game title\n617 playing", FormText.buttonLabel("\tGame title\n\t\t617 playing\t"));
        assertEquals("Play again", FormText.buttonLabel("Play\tagain"));
        assertEquals("§bA · B", FormText.buttonLabel("§bA · B"));
        assertEquals("", FormText.buttonLabel("\t\t"));
    }
}
