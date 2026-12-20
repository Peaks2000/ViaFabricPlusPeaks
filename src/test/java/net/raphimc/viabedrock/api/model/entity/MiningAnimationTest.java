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
package net.raphimc.viabedrock.api.model.entity;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import net.raphimc.viabedrock.protocol.data.enums.Direction;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MiningAnimationTest {

    private final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
        new Class<?>[]{UserConnection.class}, (proxy, method, args) -> null);
    private final ClientPlayerEntity player = new ClientPlayerEntity(user, 1L, UUID.randomUUID(),
        new PlayerAbilities(1L, (byte) 0, (byte) 0, Map.of()));

    @Test
    void heldMiningRepeatsOncePerAnimationAndStopsOnRelease() {
        player.setBlockBreakingInfo(new ClientPlayerEntity.BlockBreakingInfo(new BlockPosition(0, 64, 0), Direction.UP));
        for (int tick = 1; tick <= 18; tick++) {
            player.age = tick;
            if (tick % 6 == 0) {
                assertTrue(player.repeatMiningSwing());
            }
            assertFalse(player.repeatMiningSwing());
        }
        player.setBlockBreakingInfo(null);
        player.age = 24;
        assertFalse(player.repeatMiningSwing());
    }
}
