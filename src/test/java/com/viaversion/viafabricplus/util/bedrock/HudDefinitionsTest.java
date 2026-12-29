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

import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.resourcepack.definition.HudDefinitions;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class HudDefinitionsTest {
    private static InMemoryContent pack() {
        final var pack = new InMemoryContent();
        pack.putString("ui/_ui_defs.json", """
            {"ui_defs":["ui/overlays/panel.json","ui/widgets.json"]}
            """);
        pack.putString("ui/hud_screen.json", """
            {"hud_title_text":{"ignored":"(not (($title_text - 'ui;') = $title_text))",
              "bindings":[{"binding_name":"#hud_title_text_string","binding_name_override":"#t"},
                {"source_property_name":"(not (('%.4s' * #t) = 'cmd:'))","target_property_name":"#visible"}]}}
            """);
        pack.putString("ui/widgets.json", """
            {"namespace":"widgets","small":{"$update_string":"('[' + $field + ']')"},
             "data":{"$source_property_name":"('%.4s' * #hud_subtitle_text_string = 'hud;')"},
             "title":{"bindings":[{"source_property_name":"(#text - 'ui;msg;good;' - 'ui;msg;')","target_property_name":"#text"}]}}
            """);
        pack.putString("ui/overlays/panel.json", """
            {"namespace":"sky","prompt@widgets.small":{"$field":"quest"},
             "root":{"bindings":[{"binding_name":"#objective_sidebar_name","binding_name_override":"#board"},
                 {"source_property_name":"(#enabled and not ((#board - 'sky:panel') = #board))"}]},
             "coins_list":{"bindings":[{"binding_name":"#player_name_sidebar","binding_name_override":"#val"},
                 {"source_property_name":"(not ((#val - '[cash]') = #val))"}]},
             "air_time_row":{"bindings":[{"binding_name":"#player_name_sidebar","binding_name_override":"#v"},
                 {"source_property_name":"(not ((#v - '~f~') = #v))"},
                 {"source_property_name":"(#has and not (#e = '@Notimeremaining'))","target_property_name":"#visible"}]},
             "head_list":{"bindings":[{"binding_name":"#player_name_sidebar","binding_name_override":"#h"},
                 {"source_property_name":"(not ((#h - '~h~') = #h))"}]}}
            """);
        return pack;
    }

    @Test
    void distinguishesCommandsFromTitlesAndPanelText() {
        final var hud = new HudDefinitions(List.of(pack()));
        assertNull(hud.title("§r§0ui;act;k"));
        assertNull(hud.title("cmd:show"));
        assertTrue(hud.isSubtitleData("§ehud;flag"));
        assertFalse(hud.isSubtitleData("Normal subtitle"));
        assertEquals(new HudDefinitions.Title("hud;flag", false), hud.title("hud;flag"));
        assertEquals(new HudDefinitions.Title("Welcome", false), hud.title("ui;msg;good;Welcome"));
        assertEquals(new HudDefinitions.Title("Pick a job • Open actions", true), hud.title("§r[quest]Pick a job\nOpen actions"));
        assertEquals(new HudDefinitions.Title("Pick a job • Open actions", true), hud.title("ui;msg;Pick a job\uE311Open actions"));
        assertEquals(new HudDefinitions.Title("§aWinner", false), hud.title("§aWinner"));
        assertEquals(new HudDefinitions.Title("Hi [quest]", false), hud.title("Hi [quest]"));
    }

    @Test
    void respectsFormattedSelectorsAndHidesUnboundData() {
        final var hud = new HudDefinitions(List.of(pack()));
        assertNull(hud.sidebar("list", "sky:panel"));
        assertNull(hud.sidebar("sidebar", "Leaderboard"));
        final var board = hud.sidebar("sidebar", "§asky:panel");
        assertNotNull(board);
        assertEquals("§aSky", board.heading());
        assertEquals("§7Coins: §f$10K", board.line("§r§0§e[cash]§a$10K"));
        assertEquals("§7Air time: §f2m", board.line("\u200b~f~2m"));
        for (String hidden : new String[]{"§r§a§b~h~123", "~s~server", "~r~1", "~w~", "[cash]", "~f~No time remaining"}) {
            assertNull(board.line(hidden));
        }
    }

    @Test
    void unsupportedOrUnreferencedUiDoesNotChangeNormalJavaText() {
        final var pack = pack();
        pack.putString("ui/_ui_defs.json", "invalid");
        pack.putString("ui/hud_screen.json", "{}");
        final var hud = new HudDefinitions(List.of(pack));
        for (String text : new String[]{"ui;act;k", "cmd:show", "[quest]Tip", "Hello\nWorld", "§bVictory"}) {
            assertEquals(new HudDefinitions.Title(text, false), hud.title(text));
        }
        assertNull(hud.sidebar("sidebar", "sky:panel"));
        assertNull(new HudDefinitions(List.of()).sidebar("sidebar", "sky:panel"));
    }
}
