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

import net.minecraft.world.entity.player.Input;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class BedrockTerrainTest {

    @Test
    public void shoreDelayOnlyDefersJumpAndLeavesThePhysicalKeyHeld() {
        final Input held = new Input(true, false, false, true, true, true, true);
        assertEquals(new Input(true, false, false, true, false, true, true), BedrockTerrain.withoutJump(held));
        assertTrue(held.jump());
        assertEquals(Input.EMPTY, BedrockTerrain.withoutJump(Input.EMPTY));
    }

    @Test
    public void pendingTerrainPreservesSneakWithoutChangingHeldMovement() {
        for (boolean shift : new boolean[]{false, true}) {
            final Input held = new Input(true, false, true, false, true, shift, true);
            final Input waiting = BedrockTerrain.stationaryInput(held);
            assertEquals(new Input(false, false, false, false, false, shift, false), waiting);
            assertEquals(waiting, BedrockTerrain.stationaryInput(waiting));
            assertTrue(held.forward() && held.left() && held.jump() && held.sprint());
        }
    }

}
