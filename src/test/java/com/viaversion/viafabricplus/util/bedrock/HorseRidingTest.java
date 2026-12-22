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
import java.util.UUID;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HorseRidingTest {

    @Test
    void onlySaddledHorsesAreSteeredByTheClient() {
        for (final EntityTypes26_4 type : new EntityTypes26_4[]{EntityTypes26_4.HORSE, EntityTypes26_4.DONKEY, EntityTypes26_4.MULE, EntityTypes26_4.CAMEL}) {
            assertFalse(entity("minecraft:horse", type, false).isClientPredictedVehicle(), type.name());
            assertTrue(entity("minecraft:horse", type, true).isClientPredictedVehicle(), type.name());
        }
        assertFalse(entity("minecraft:llama", EntityTypes26_4.LLAMA, true).isClientPredictedVehicle());
        assertFalse(entity("minecraft:trader_llama", EntityTypes26_4.TRADER_LLAMA, true).isClientPredictedVehicle());
        // Java shows a strider's saddle, but Bedrock moves it on the server.
        assertTrue(entity("minecraft:strider", EntityTypes26_4.STRIDER, true).isSaddled());
        assertFalse(entity("minecraft:strider", EntityTypes26_4.STRIDER, true).isClientPredictedVehicle());
        assertTrue(entity("minecraft:boat", EntityTypes26_4.OAK_BOAT, false).isClientPredictedVehicle());
    }

    @Test
    void onlyBoatsTurnTheirHeadingBetweenEditions() {
        final Entity horse = entity("minecraft:horse", EntityTypes26_4.HORSE, true);
        assertEquals(100F, horse.bedrockYaw(100F));
        assertEquals(100F, horse.javaYaw(horse.bedrockYaw(100F)));
        final Entity boat = entity("minecraft:boat", EntityTypes26_4.OAK_BOAT, false);
        assertEquals(-170F, boat.bedrockYaw(100F));
        assertEquals(100F, boat.javaYaw(boat.bedrockYaw(100F)));
    }

    private static Entity entity(final String bedrockType, final EntityTypes26_4 type, final boolean saddled) {
        final Entity entity = new Entity(null, 1, 1, bedrockType, 1, UUID.randomUUID(), type);
        entity.entityData().put(ActorDataIds.RESERVED_0,
            new EntityData(0, EntityDataTypesBedrock.LONG, saddled ? 1L << ActorFlags.SADDLED.getValue() : 0L));
        return entity;
    }

}
