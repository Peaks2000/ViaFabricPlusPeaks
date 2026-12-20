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
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayerAuthInputData;
import net.raphimc.viabedrock.protocol.data.enums.java.Relative;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import net.raphimc.viabedrock.protocol.model.Position3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void onlyTheLocalPlayersWinScreenCompletesBedrockCreditsOnce() {
        health(20F);
        player.setInitiallySpawned();
        assertFalse(player.startEndCredits(2L));
        assertFalse(player.finishEndCredits());
        assertTrue(player.startEndCredits(1L));
        assertFalse(player.startEndCredits(1L));
        assertTrue(player.finishEndCredits());
        health(20F);
        assertFalse(player.finishEndCredits());
        assertFalse(player.beginRespawnRequest());
        assertFalse(player.startEndCredits(1L));
        player.setDimensionChangeInfo(new ClientPlayerEntity.DimensionChangeInfo(2L));
        assertTrue(player.beginRespawnRequest());
    }

    @Test
    void deathAndDimensionChangesClearUnfinishedCredits() {
        health(20F);
        player.setInitiallySpawned();
        assertTrue(player.startEndCredits(1L));
        player.setDimensionChangeInfo(new ClientPlayerEntity.DimensionChangeInfo(1L));
        assertFalse(player.finishEndCredits());
        player.setDimensionChangeInfo(null);
        assertTrue(player.startEndCredits(1L));
        health(0F);
        assertFalse(player.finishEndCredits());
        assertFalse(player.startEndCredits(1L));
        assertTrue(player.beginRespawnRequest());
        assertFalse(player.beginRespawnRequest());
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

    @Test
    void sprintingDoesNotMoveTheTeleportAcknowledgementPastItsDestination() {
        player.setInitiallySpawned();
        final var destination = new Position3f(10F, 64F, 42F);
        final var step = new Position3f(10F, 64F, 42.28F);
        player.setPosition(destination);
        final var packet = new PacketWrapperImpl(-1, null, user);
        player.writePlayerPositionPacketToClient(packet, Relative.NONE, false);
        final int id = packet.get(Types.VAR_INT, 0);
        final var localResync = new PacketWrapperImpl(-1, null, user);
        player.writePlayerPositionPacketToClient(localResync, Relative.NONE, true);
        player.confirmTeleport(localResync.get(Types.VAR_INT, 0));
        player.confirmTeleport(id + 1);
        assertFalse(player.authInputData().contains(PlayerAuthInputData.HandledTeleport));
        player.confirmTeleport(id);
        player.setPosition(step);
        assertEquals(destination, player.authInputPosition());
        assertEquals(step, player.position());
        player.authInputData().clear();
        player.confirmTeleport(id);
        assertEquals(step, player.authInputPosition());
        assertFalse(player.authInputData().contains(PlayerAuthInputData.HandledTeleport));
    }

    @Test
    void movesQueuedBeforeTeleportConfirmationDoNotReplayTheTeleportTwice() {
        player.setInitiallySpawned();
        final var destination = new Position3f(103.5F, 202.62001F, 111.5F);
        player.setPosition(destination);
        final var packet = new PacketWrapperImpl(-1, null, user);
        player.writePlayerPositionPacketToClient(packet, Relative.NONE, false);
        final int id = packet.get(Types.VAR_INT, 0);

        // An airborne move sent just before Java processed the teleport arrived
        // after the host switched to the new floor. The next rewind must use that floor.
        player.updatePlayerPosition(125.979515, 210.12129, 95.5, (short) 0);
        assertEquals(destination, player.position());
        final var local = new PacketWrapperImpl(-1, null, user);
        player.writePlayerPositionPacketToClient(local, Relative.NONE, true);
        player.confirmTeleport(local.get(Types.VAR_INT, 0));
        player.updatePlayerPosition(126, 210, 95.5, 45F, 0F, (short) 0);
        assertEquals(destination, player.authInputPosition());

        player.confirmTeleport(id);
        player.updatePlayerPosition(103.75, 201, 111.5, (short) 0);
        assertEquals(103.75F, player.position().x());
        assertEquals(destination, player.authInputPosition());
        player.authInputData().clear();
        assertEquals(player.position(), player.authInputPosition());
    }

    private void health(float value) {
        player.setHealth(value);
        player.trackJoinHealth(value);
    }
}
