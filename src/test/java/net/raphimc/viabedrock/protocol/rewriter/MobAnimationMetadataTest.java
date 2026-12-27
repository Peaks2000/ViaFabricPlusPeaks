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

import com.viaversion.nbt.io.NBTIO;
import com.viaversion.nbt.limiter.TagLimiter;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import java.io.DataInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.data.generated.java.EntityDataFields;
import net.raphimc.viabedrock.protocol.data.generated.java.RegistryKeys;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

final class MobAnimationMetadataTest {
    private static final List<String> FIELDS = List.of(EntityDataFields.SHARED_FLAGS, EntityDataFields.SILENT,
        EntityDataFields.NO_GRAVITY, EntityDataFields.MOB_FLAGS, EntityDataFields.IS_POWERED,
        EntityDataFields.IS_IGNITED, EntityDataFields.SWELL_DIR, EntityDataFields.LIVING_ENTITY_FLAGS,
        EntityDataFields.SHEARED, EntityDataFields.CUSTOM_NAME, EntityDataFields.CUSTOM_NAME_VISIBLE,
        EntityDataFields.WIDTH, EntityDataFields.HEIGHT, EntityDataFields.VARIANT, EntityDataFields.ATTACHED_TO_TARGET);
    private final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
        new Class<?>[]{UserConnection.class}, (proxy, method, args) -> null);
    private Field mappingField;
    private Object previousMapping;

    @BeforeEach void installMetadataIndices() throws Exception {
        Class.forName("com.viaversion.viaversion.api.minecraft.data.StructuredDataKey");
        mappingField = BedrockProtocol.MAPPINGS.getClass().getDeclaredField("javaEntityDataFields");
        mappingField.setAccessible(true);
        previousMapping = mappingField.get(BedrockProtocol.MAPPINGS);
        final Map<EntityTypes26_4, List<String>> fields = new EnumMap<>(EntityTypes26_4.class);
        for (EntityTypes26_4 type : EntityTypes26_4.values()) {
            fields.put(type, FIELDS);
        }
        mappingField.set(BedrockProtocol.MAPPINGS, fields);
    }

    @AfterEach void restoreMetadataIndices() throws Exception {
        mappingField.set(BedrockProtocol.MAPPINGS, previousMapping);
    }

    @Test void vanillaBabiesUseTheirJavaDimensionsOnlyOnce() {
        for (final var type : List.of(EntityTypes26_4.COW, EntityTypes26_4.PIG, EntityTypes26_4.CHICKEN,
                EntityTypes26_4.ZOMBIE, EntityTypes26_4.PIGLIN, EntityTypes26_4.ZOGLIN)) {
            assertEquals(1F, EntityMetadataRewriter.javaMobScale(type, true, 0.5F));
            assertEquals(0.5F, EntityMetadataRewriter.javaMobScale(type, false, 0.5F));
            assertEquals(0.75F, EntityMetadataRewriter.javaMobScale(type, true, 0.75F));
        }
        assertEquals(0.5F, EntityMetadataRewriter.javaMobScale(EntityTypes26_4.ARMOR_STAND, true, 0.5F));
        assertEquals(0F, EntityMetadataRewriter.javaMobScale(EntityTypes26_4.ARMOR_STAND, false, 0F));
    }

    @Test void creeperSwellingCanStartCancelAndRestart() {
        final Entity creeper = entity(EntityTypes26_4.CREEPER);
        for (boolean swelling : new boolean[]{true, false, true, false}) {
            final List<EntityData> output = flags(creeper, swelling ? Set.of(ActorFlags.IGNITED, ActorFlags.CHARGED) : Set.of(ActorFlags.CHARGED));
            assertEquals(swelling ? 1 : -1, value(output, EntityDataFields.SWELL_DIR));
            assertEquals(false, value(output, EntityDataFields.IS_IGNITED));
            assertEquals(true, value(output, EntityDataFields.IS_POWERED));
        }
    }

    @Test void skeletonAimingPreservesNoAiAndClearsWhenTargetIsLost() {
        for (EntityTypes26_4 type : List.of(EntityTypes26_4.SKELETON, EntityTypes26_4.STRAY, EntityTypes26_4.BOGGED, EntityTypes26_4.WITHER_SKELETON)) {
            final Entity skeleton = entity(type);
            assertEquals((byte) 5, value(flags(skeleton, Set.of(ActorFlags.NOAI, ActorFlags.FACING_TARGET_TO_RANGE_ATTACK)), EntityDataFields.MOB_FLAGS));
            assertEquals((byte) 1, value(flags(skeleton, Set.of(ActorFlags.NOAI)), EntityDataFields.MOB_FLAGS));
        }
    }

    @Test void catsUseTheJavaVariantSerializerAndRegistryOrder() throws Exception {
        final CompoundTag registries;
        try (var resource = BedrockProtocol.class.getResourceAsStream("/assets/viabedrock/data/java/registries.nbt");
             var input = new DataInputStream(new GZIPInputStream(Objects.requireNonNull(resource)))) {
            registries = NBTIO.readTag(input, TagLimiter.noop(), true, CompoundTag.class);
        }
        final var registryField = BedrockProtocol.MAPPINGS.getClass().getDeclaredField("javaRegistries");
        registryField.setAccessible(true);
        final Object previous = registryField.get(BedrockProtocol.MAPPINGS);
        registryField.set(BedrockProtocol.MAPPINGS, registries);
        try {
            final List<String> variants = new ArrayList<>(registries.getCompoundTag(RegistryKeys.CAT_VARIANT).keySet());
            final Entity cat = entity(EntityTypes26_4.CAT);
            final List<String> expected = List.of("white", "black", "red", "siamese", "british_shorthair", "calico",
                "persian", "ragdoll", "tabby", "all_black", "jellie");
            for (int i = 0; i < expected.size(); i++) {
                final List<EntityData> output = new ArrayList<>();
                EntityMetadataRewriter.rewrite(user, cat, ActorDataIds.VARIANT,
                    new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, i), output);
                assertEquals(1, output.size());
                final EntityData variant = output.getFirst();
                assertSame(VersionedTypes.V26_4.entityDataTypes().catVariantType, variant.dataType());
                assertEquals("minecraft:" + expected.get(i), variants.get(variant.<Integer>value()));
            }
            final List<EntityData> output = new ArrayList<>();
            EntityMetadataRewriter.rewrite(user, cat, ActorDataIds.VARIANT,
                new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, -1), output);
            assertTrue(output.isEmpty());
        } finally {
            registryField.set(BedrockProtocol.MAPPINGS, previous);
        }
    }

    @Test void skeletonBowUseStartsAndStopsForBothItemUseAndChargingFlags() {
        final Entity skeleton = entity(EntityTypes26_4.SKELETON);
        for (ActorFlags charging : List.of(ActorFlags.USINGITEM, ActorFlags.CHARGING)) {
            assertEquals((byte) 1, value(flags(skeleton, Set.of(charging)), EntityDataFields.LIVING_ENTITY_FLAGS));
            assertEquals((byte) 0, value(flags(skeleton, Set.of()), EntityDataFields.LIVING_ENTITY_FLAGS));
        }
    }

    @Test void remoteLivingEntitiesUseTheActiveHandFromTheThirdFlagWord() {
        final Entity player = entity(EntityTypes26_4.PLAYER);
        assertEquals((byte) 1, value(flags(player, Set.of(ActorFlags.USINGITEM)), EntityDataFields.LIVING_ENTITY_FLAGS));
        assertEquals((byte) 3, value(flags(player, Set.of(ActorFlags.USINGITEM, ActorFlags.USING_OFFHAND_ITEM)), EntityDataFields.LIVING_ENTITY_FLAGS));
        assertEquals((byte) 0, value(flags(player, Set.of(ActorFlags.USING_OFFHAND_ITEM)), EntityDataFields.LIVING_ENTITY_FLAGS));
        assertTrue(flags(entity(EntityTypes26_4.MINECART), Set.of(ActorFlags.USINGITEM)).stream()
            .noneMatch(data -> data.id() == FIELDS.indexOf(EntityDataFields.LIVING_ENTITY_FLAGS)));
    }

    @Test void customEntityUsesServerHitboxAndName() {
        final Entity npc = entity(EntityTypes26_4.INTERACTION);
        final List<EntityData> output = new ArrayList<>();
        EntityMetadataRewriter.rewrite(user, npc, ActorDataIds.RESERVED_053,
            new EntityData(53, EntityDataTypesBedrock.FLOAT, 0.75F), output);
        EntityMetadataRewriter.rewrite(user, npc, ActorDataIds.RESERVED_054,
            new EntityData(54, EntityDataTypesBedrock.FLOAT, 2.0F), output);
        EntityMetadataRewriter.rewrite(user, npc, ActorDataIds.RESERVED_054,
            new EntityData(54, EntityDataTypesBedrock.FLOAT, Float.NaN), output);
        EntityMetadataRewriter.rewrite(user, npc, ActorDataIds.NAME,
            new EntityData(4, EntityDataTypesBedrock.STRING, "SkyWars"), output);
        assertEquals(0.75F, value(output, EntityDataFields.WIDTH));
        assertEquals(2.0F, value(output, EntityDataFields.HEIGHT));
        assertEquals(3, output.size());
        assertNotNull(value(output, EntityDataFields.CUSTOM_NAME));
        final EntityData visibility = new EntityData(81, EntityDataTypesBedrock.BYTE, (byte) 1);
        npc.entityData().put(ActorDataIds.NAMETAG_ALWAYS_SHOW, visibility);
        EntityMetadataRewriter.rewrite(user, npc, ActorDataIds.NAMETAG_ALWAYS_SHOW, visibility, output);
        assertEquals(true, value(output, EntityDataFields.CUSTOM_NAME_VISIBLE));
    }

    @Test void zeroScaleArmorStandHidesOnlyTheModel() {
        final Entity stand = entity(EntityTypes26_4.ARMOR_STAND);
        assertEquals((byte) 0, value(flags(stand, Set.of()), EntityDataFields.SHARED_FLAGS));
        final EntityData zero = new EntityData(38, EntityDataTypesBedrock.FLOAT, 0F);
        stand.entityData().put(ActorDataIds.RESERVED_038, zero);
        final List<EntityData> output = new ArrayList<>();
        EntityMetadataRewriter.rewrite(user, stand, ActorDataIds.RESERVED_038, zero, output);
        assertEquals((byte) 32, value(output, EntityDataFields.SHARED_FLAGS));
        final EntityData name = new EntityData(4, EntityDataTypesBedrock.STRING, "EggWars");
        stand.entityData().put(ActorDataIds.NAME, name);
        final List<EntityData> named = flags(stand, Set.of(ActorFlags.ALWAYS_SHOW_NAME));
        assertEquals((byte) 32, value(named, EntityDataFields.SHARED_FLAGS));
        assertEquals(true, value(named, EntityDataFields.CUSTOM_NAME_VISIBLE));

        stand.entityData().put(ActorDataIds.RESERVED_038, new EntityData(38, EntityDataTypesBedrock.FLOAT, 1F));
        assertEquals((byte) 0, value(flags(stand, Set.of()), EntityDataFields.SHARED_FLAGS));
        assertEquals((byte) 32, value(flags(stand, Set.of(ActorFlags.INVISIBLE)), EntityDataFields.SHARED_FLAGS));
        stand.entityData().remove(ActorDataIds.NAME);
        assertEquals(false, value(flags(stand, Set.of(ActorFlags.ALWAYS_SHOW_NAME)), EntityDataFields.CUSTOM_NAME_VISIBLE));
    }

    @Test void zeroScaleMobStaysHiddenUntilScaleReturnsEvenWhenFlagsChange() {
        final Entity mob = entity(EntityTypes26_4.CREEPER);
        final EntityData zero = new EntityData(38, EntityDataTypesBedrock.FLOAT, 0F);
        mob.entityData().put(ActorDataIds.RESERVED_038, zero);
        final List<EntityData> output = new ArrayList<>();
        EntityMetadataRewriter.rewrite(user, mob, ActorDataIds.RESERVED_038, zero, output);
        assertEquals((byte) 32, value(output, EntityDataFields.SHARED_FLAGS));
        assertEquals((byte) 33, value(flags(mob, Set.of(ActorFlags.ONFIRE)), EntityDataFields.SHARED_FLAGS));
        mob.entityData().put(ActorDataIds.RESERVED_038, new EntityData(38, EntityDataTypesBedrock.FLOAT, 1F));
        assertEquals((byte) 0, value(flags(mob, Set.of()), EntityDataFields.SHARED_FLAGS));
        assertEquals((byte) 32, value(flags(mob, Set.of(ActorFlags.INVISIBLE)), EntityDataFields.SHARED_FLAGS));
    }

    @Test void boostRocketsUseTheTrackedPlayersJavaId() {
        final EntityTracker tracker = new EntityTracker(user);
        final UserConnection connection = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
            new Class<?>[]{UserConnection.class}, (proxy, method, args) -> method.getName().equals("get") && args[0] == EntityTracker.class ? tracker : null);
        final Entity rocket = entity(EntityTypes26_4.FIREWORK_ROCKET);
        final long playerId = 0x1_0000_0050L;
        tracker.addEntity(new Entity(connection, playerId, 80, "minecraft:player", 42, UUID.randomUUID(), EntityTypes26_4.PLAYER));
        final List<EntityData> output = new ArrayList<>();
        final ActorDataIds field = ActorDataIds.CUSTOM_DISPLAY;
        tracker.addEntity(entity(EntityTypes26_4.MINECART));
        final EntityData boost = new EntityData(field.getValue(), EntityDataTypesBedrock.LONG, playerId);
        EntityMetadataRewriter.rewrite(connection, rocket, field, boost, output);
        assertEquals(1, output.size());
        assertEquals(42, value(output, EntityDataFields.ATTACHED_TO_TARGET));
        assertSame(VersionedTypes.V26_4.entityDataTypes().optionalVarIntType, output.getFirst().dataType());

        // Free rockets, unknown actors, runtime IDs and non-player entities must stay detached.
        for (long id : new long[]{-1L, 81L, 80L, 1L}) {
            output.clear();
            EntityMetadataRewriter.rewrite(connection, rocket, field, new EntityData(field.getValue(), EntityDataTypesBedrock.LONG, id), output);
            assertEquals(1, output.size());
            assertNull(output.getFirst().getValue());
        }
        output.clear();
        EntityMetadataRewriter.rewrite(connection, entity(EntityTypes26_4.MINECART), field, boost, output);
        EntityMetadataRewriter.rewrite(connection, rocket, field, new EntityData(field.getValue(), EntityDataTypesBedrock.BYTE, (byte) 1), output);
        assertTrue(output.isEmpty());
    }

    private Entity entity(final EntityTypes26_4 type) {
        return new Entity(user, 1, 2, "minecraft:test", 3, UUID.randomUUID(), type);
    }

    private List<EntityData> flags(final Entity entity, final Set<ActorFlags> flags) {
        BigInteger mask = BigInteger.ZERO;
        for (ActorFlags flag : flags) {
            mask = mask.setBit(flag.getValue());
        }
        final EntityData low = new EntityData(ActorDataIds.RESERVED_0.getValue(), EntityDataTypesBedrock.LONG, mask.longValue());
        final EntityData high = new EntityData(ActorDataIds.RESERVED_092.getValue(), EntityDataTypesBedrock.LONG, mask.shiftRight(64).longValue());
        entity.entityData().put(ActorDataIds.RESERVED_0, low);
        entity.entityData().put(ActorDataIds.RESERVED_092, high);
        entity.entityData().put(ActorDataIds.RESERVED_139, new EntityData(ActorDataIds.RESERVED_139.getValue(), EntityDataTypesBedrock.LONG, mask.shiftRight(128).longValue()));
        final List<EntityData> output = new ArrayList<>();
        EntityMetadataRewriter.rewrite(user, entity, ActorDataIds.RESERVED_0, low, output);
        return output;
    }

    private Object value(final List<EntityData> output, final String field) {
        return output.stream().filter(data -> data.id() == FIELDS.indexOf(field)).findFirst().orElseThrow().value();
    }
}
