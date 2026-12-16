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

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.raphimc.viabedrock.api.util.MathUtil;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Enchant_Type;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayerAuthInputData;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class BedrockMovementAndLeashTest {
    private final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
        new Class<?>[]{UserConnection.class}, (proxy, method, args) -> null);
    private final EntityTracker tracker = new EntityTracker(user);
    private final List<Integer> links = new ArrayList<>();
    private final Entity mob = new Entity(user, 42, 43, "minecraft:cow", 7, UUID.randomUUID(), EntityTypes26_4.COW) {
        @Override
        protected void sendLeashLink(int holderId) {
            links.add(holderId);
        }
    };

    @Test
    void leadWaitsForHolderAndFollowsReloadWithoutRepeatingPackets() {
        long holder = -4294967295L;
        metadata(ActorDataIds.LEASH_HOLDER, holder);
        metadata(ActorDataIds.RESERVED_0, 1L << ActorFlags.LEASHED.getValue());
        mob.updateLeash(tracker);
        Entity first = addHolder(holder, 12);
        mob.updateLeash(tracker);
        mob.updateLeash(tracker);
        tracker.removeEntity(first);
        mob.updateLeash(tracker);
        addHolder(holder, 13);
        mob.updateLeash(tracker);
        metadata(ActorDataIds.RESERVED_0, 0);
        mob.updateLeash(tracker);
        assertEquals(List.of(12, 0, 13, 0), links);
    }

    @Test
    void holderBeforeMobAndRetieToKnot() {
        addHolder(50, 12);
        addHolder(51, 13);
        metadata(ActorDataIds.RESERVED_0, 1L << ActorFlags.LEASHED.getValue());
        metadata(ActorDataIds.LEASH_HOLDER, 50);
        mob.updateLeash(tracker);
        metadata(ActorDataIds.LEASH_HOLDER, 51);
        mob.updateLeash(tracker);
        metadata(ActorDataIds.LEASH_HOLDER, -1);
        mob.updateLeash(tracker);
        assertEquals(List.of(12, 13, 0), links);
    }

    private Entity addHolder(long uid, int javaId) {
        return tracker.addEntity(new Entity(user, uid, javaId + 100L, "minecraft:leash_knot",
            javaId, UUID.randomUUID(), EntityTypes26_4.LEASH_KNOT));
    }

    private void metadata(ActorDataIds id, long value) {
        mob.entityData().put(id, new EntityData(id.getValue(), EntityDataTypesBedrock.LONG, value));
    }

    @Test
    void swiftSneakScalesStrafeButLeavesRawKeysAndOrdinaryCrouchingAlone() {
        assertEquals(0.3, ClientPlayerEntity.sneakingSpeed(null));
        assertEquals(0.3, ClientPlayerEntity.sneakingSpeed(new BedrockItem(1)));
        for (int level = 0; level <= 3; level++) {
            CompoundTag entry = new CompoundTag();
            entry.putShort("id", (short) Enchant_Type.SwiftSneak.getValue());
            entry.putShort("lvl", (short) level);
            ListTag<CompoundTag> ench = new ListTag<>(CompoundTag.class);
            ench.add(entry);
            CompoundTag tag = new CompoundTag();
            tag.put("ench", ench);
            float speed = (float) ClientPlayerEntity.sneakingSpeed(new BedrockItem(1, (short) 0, (byte) 1, tag));
            assertEquals(0.3 + level * 0.15, speed, 1e-6);
            assertEquals(speed, MathUtil.calculateMovementDirections(Set.of(PlayerAuthInputData.Left), speed).x());
            assertEquals(-speed, MathUtil.calculateMovementDirections(Set.of(PlayerAuthInputData.Right), speed).x());
            assertEquals(1F, MathUtil.calculateMovementDirections(Set.of(PlayerAuthInputData.Left), false).x());
        }
    }
}
