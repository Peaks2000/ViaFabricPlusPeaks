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

import net.raphimc.viabedrock.api.model.scoreboard.MinevilleHud;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class MinevilleHudTest {
    @Test
    void distinguishesDataFromActualTitles() {
        assertNull(MinevilleHud.title("mv;act;k"));
        assertNull(MinevilleHud.title("mv;act;0"));
        assertEquals("§aWelcome", MinevilleHud.title("mv;title;g;Welcome"));
        assertEquals("Winner", MinevilleHud.title("Winner"));
    }

    @Test
    void keepsOnlyPlayerFacingEarthSidebarFields() {
        assertTrue(MinevilleHud.isEarthSidebar("sidebar", "earth:hud:h3"));
        assertFalse(MinevilleHud.isEarthSidebar("list", "earth:hud:h3"));
        assertFalse(MinevilleHud.isEarthSidebar("sidebar", "Leaderboard"));
        assertEquals("§7Balance: §a$10K", MinevilleHud.sidebarLine("~m~$10K"));
        assertEquals("§7Job: §fNo active job", MinevilleHud.sidebarLine("~j~No active job"));
        assertEquals("§7Flight: §f2m", MinevilleHud.sidebarLine("~f~2m"));
        assertEquals("§ePlayer", MinevilleHud.sidebarLine("~n~Player"));
        assertEquals("Welcome", MinevilleHud.sidebarLine("Welcome"));
        for (String hidden : new String[]{"~h~123", "~s~server", "~r~1", "~w~", "~x~", "~f~No time remaining", "~c~None", "~u~Spend today: fill 25"}) {
            assertNull(MinevilleHud.sidebarLine(hidden));
        }
    }
}
