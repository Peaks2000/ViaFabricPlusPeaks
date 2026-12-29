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

import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import java.util.Locale;
import java.util.UUID;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.model.Position2f;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.storage.MovementPredictionTracker;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HorseRidingTest {

    @Test
    void onlyTamedAndSaddledHorseTypesSupportClientPrediction() {
        for (final EntityTypes26_4 type : new EntityTypes26_4[]{EntityTypes26_4.HORSE, EntityTypes26_4.DONKEY, EntityTypes26_4.MULE,
                EntityTypes26_4.SKELETON_HORSE, EntityTypes26_4.ZOMBIE_HORSE}) {
            assertFalse(entity(type, false, false).isClientPredictedVehicle(), type.name());
            assertFalse(entity(type, true, false).isClientPredictedVehicle(), type.name());
            assertFalse(entity(type, false, true).isClientPredictedVehicle(), type.name());
            assertTrue(entity(type, false, true).isSaddled(), type.name());
            assertTrue(entity(type, true, true).isClientPredictedVehicle(), type.name());
        }
        assertFalse(entity(EntityTypes26_4.LLAMA, true, true).isClientPredictedVehicle());
        assertFalse(entity(EntityTypes26_4.TRADER_LLAMA, true, true).isClientPredictedVehicle());
        assertTrue(entity(EntityTypes26_4.OAK_BOAT, false, false).isClientPredictedVehicle());
    }

    @Test
    void javaCanShowASaddleWithoutPredictingMovement() {
        for (final EntityTypes26_4 type : new EntityTypes26_4[]{EntityTypes26_4.CAMEL, EntityTypes26_4.CAMEL_HUSK, EntityTypes26_4.STRIDER}) {
            final Entity mount = entity(type, true, true);
            assertTrue(mount.isSaddled(), type.name());
            assertFalse(mount.isClientPredictedVehicle(), type.name());
        }
    }

    @Test
    void horseCorrectionSurvivesAnIdleTickButCannotBeAppliedTwice() {
        final var tracker = new MovementPredictionTracker();
        final var start = new Position3f(4, 64, 1);
        final var corrected = new Position3f(3.5F, 64, 1);
        recordHorse(tracker, 10, start);
        tracker.expireVehiclePredictions(11, 20);
        assertNull(tracker.replayHorse(11, corrected, true, start, true));
        assertEquals(corrected, tracker.replayHorse(10, corrected, true, start, true).position());
        assertNull(tracker.replayHorse(10, start, true, corrected, true));
    }

    @Test
    void idleTicksCountTowardTheInclusiveRewindWindow() {
        final var start = new Position3f(4, 64, 1);
        final var tracker = new MovementPredictionTracker();
        recordHorse(tracker, 10, start);
        tracker.expireVehiclePredictions(30, 20);
        assertEquals(start, tracker.replayHorse(10, start, true, start, true).position());
        tracker.reset(31);
        recordHorse(tracker, 32, start);
        tracker.expireVehiclePredictions(53, 20);
        assertNull(tracker.replayHorse(32, start, true, start, true));
        recordHorse(tracker, 54, start);
        tracker.expireVehiclePredictions(55, 0);
        assertNull(tracker.replayHorse(54, start, true, start, true));
    }

    @Test
    void correctingAStoppedHorsePreservesNewerRiderMovement() {
        final var tracker = new MovementPredictionTracker();
        recordHorse(tracker, 10, new Position3f(4, 64, 1));
        tracker.expireVehiclePredictions(11, 20);
        recordHorse(tracker, 12, new Position3f(6, 64, 1));
        final var first = tracker.replayHorse(10, new Position3f(3.5F, 64, 1), true, new Position3f(8, 65, 1), false);
        assertEquals(new Position3f(7.5F, 65, 1), first.position());
        assertFalse(first.onGround());
        final var second = tracker.replayHorse(12, new Position3f(5, 64, 1), true, first.position(), false);
        assertEquals(new Position3f(7, 65, 1), second.position());
        assertFalse(second.onGround());
    }

    private static void recordHorse(final MovementPredictionTracker tracker, final long tick, final Position3f position) {
        tracker.recordVehicle(tick, position, tracker.movementSinceLastSnapshot(position), true, 20,
            new MovementPredictionTracker.VehicleMotion(Position3f.ZERO, new Position2f(3, 15)));
    }

    @Test
    void onlyBoatsTurnTheirHeadingBetweenEditions() {
        final Entity horse = entity(EntityTypes26_4.HORSE, true, true);
        assertEquals(100F, horse.bedrockYaw(100F));
        assertEquals(100F, horse.javaYaw(horse.bedrockYaw(100F)));
        final Entity boat = entity(EntityTypes26_4.OAK_BOAT, false, false);
        assertEquals(-170F, boat.bedrockYaw(100F));
        assertEquals(100F, boat.javaYaw(boat.bedrockYaw(100F)));
    }

    private static Entity entity(final EntityTypes26_4 type, final boolean tamed, final boolean saddled) {
        final String bedrockType = type == EntityTypes26_4.OAK_BOAT ? "minecraft:boat" : "minecraft:" + type.name().toLowerCase(Locale.ROOT);
        final long flags = (tamed ? 1L << ActorFlags.TAMED.getValue() : 0L) | (saddled ? 1L << ActorFlags.SADDLED.getValue() : 0L);
        final Entity entity = new Entity(null, 1, 1, bedrockType, 1, UUID.randomUUID(), type);
        entity.entityData().put(ActorDataIds.RESERVED_0,
            new EntityData(0, EntityDataTypesBedrock.LONG, flags));
        return entity;
    }

}
