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
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JoinRespawnTest {

    private final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
        new Class<?>[]{UserConnection.class}, (proxy, method, args) -> null);
    private final ClientPlayerEntity player = new ClientPlayerEntity(user, 1L, UUID.randomUUID(),
        new PlayerAbilities(1L, (byte) 0, (byte) 0, Map.of()));

    @Test
    void savedDeathSurvivesInitializationUntilFirstLiveHealth() {
        health(0F);
        player.setInitiallySpawned();
        health(0F);
        assertTrue(player.isDeadOnJoin());
        health(3F);
        assertFalse(player.isDeadOnJoin());
        health(0F);
        assertFalse(player.isDeadOnJoin());
    }

    @Test
    void normalDeathDoesNotTriggerJoinRecovery() {
        health(20F);
        player.setInitiallySpawned();
        health(0F);
        assertFalse(player.isDeadOnJoin());
    }

    @Test
    void onlyOneRequestUntilHealthIsRestored() {
        health(20F);
        player.setInitiallySpawned();
        health(0F);
        assertTrue(player.beginRespawnRequest());
        health(0F);
        assertFalse(player.beginRespawnRequest());
        health(20F);
        health(0F);
        assertTrue(player.beginRespawnRequest());
    }

    @Test
    void onlyImplicitDeathTransfersOmitTheLoadingScreenPair() {
        assertFalse(new ClientPlayerEntity.DimensionChangeInfo(null, true).usesLoadingScreen());
        assertTrue(new ClientPlayerEntity.DimensionChangeInfo(0L, true).usesLoadingScreen());
        assertTrue(new ClientPlayerEntity.DimensionChangeInfo(1L, false).usesLoadingScreen());
        assertTrue(new ClientPlayerEntity.DimensionChangeInfo(null).usesLoadingScreen());
    }

    private void health(float value) {
        player.setHealth(value);
        player.trackJoinHealth(value);
    }
}
