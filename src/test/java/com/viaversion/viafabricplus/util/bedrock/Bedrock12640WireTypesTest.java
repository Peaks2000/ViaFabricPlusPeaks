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

import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.nbt.tag.ListTag;
import net.raphimc.viabedrock.api.model.container.AnvilCombine;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantments;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.IntTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.VillagerData;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.data.StructuredData;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectOpenHashMap;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.phys.Vec3;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.api.chunk.datapalette.BedrockBiomeArray;
import net.raphimc.viabedrock.api.chunk.light.LightEngine;
import net.raphimc.viabedrock.api.chunk.section.BedrockChunkSectionImpl;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.api.model.container.ChestContainer;
import net.raphimc.viabedrock.api.model.container.Container;
import net.raphimc.viabedrock.api.model.container.CraftingTableContainer;
import net.raphimc.viabedrock.api.model.container.EnchantingContainer;
import net.raphimc.viabedrock.api.model.container.FurnaceContainer;
import net.raphimc.viabedrock.api.model.container.MerchantContainer;
import net.raphimc.viabedrock.api.model.container.player.HudContainer;
import net.raphimc.viabedrock.api.model.container.player.OffhandContainer;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.api.model.entity.LivingEntity;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.util.MathUtil;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.data.enums.DyeColor;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.LevelEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.DataItemType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemStackNetResult;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayerAuthInputData;
import net.raphimc.viabedrock.protocol.data.enums.java.InputFlag;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.GameMode;
import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.EnchantOption;
import net.raphimc.viabedrock.protocol.model.BedrockTradeOffer;
import net.raphimc.viabedrock.protocol.model.CommandOriginData;
import net.raphimc.viabedrock.protocol.model.EntityAttribute;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.model.GameRule;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.model.FluidItemHit;
import net.raphimc.viabedrock.protocol.model.PlayerFluidInput;
import net.raphimc.viabedrock.protocol.model.Position2f;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.model.SkinData;
import net.raphimc.viabedrock.protocol.packet.WorldEffectPackets;
import net.raphimc.viabedrock.protocol.packet.ClientPlayerPackets;
import net.raphimc.viabedrock.protocol.packet.EntityPackets;
import net.raphimc.viabedrock.protocol.packet.InventoryPackets;
import net.raphimc.viabedrock.protocol.rewriter.EntityMetadataRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ResourcePackRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.CustomEntityResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.blockentity.BedBlockEntityRewriter;
import net.raphimc.viabedrock.protocol.rewriter.blockentity.BrewingStandBlockEntityRewriter;
import net.raphimc.viabedrock.protocol.rewriter.blockentity.ShulkerBoxBlockEntityRewriter;
import net.raphimc.viabedrock.protocol.storage.BlockPlacementPredictionTracker;
import net.raphimc.viabedrock.protocol.storage.BreakingTracker;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryRequestTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.storage.MovementPredictionTracker;
import net.raphimc.viabedrock.protocol.storage.CreativeContentStorage;
import net.raphimc.viabedrock.protocol.storage.CreativeMoveTracker;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.PlayerChatDuplicateTracker;
import net.raphimc.viabedrock.protocol.storage.ResourcePackLoadStateTracker;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataType;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import net.raphimc.viabedrock.protocol.types.inventory.InventoryStackRequestType;
import net.raphimc.viabedrock.protocol.types.item.BedrockItemType;
import net.raphimc.viabedrock.protocol.util.BoundedDiagnosticLimiter;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public final class Bedrock12640WireTypesTest {

    @Test
    public void flightSnapshotKeepsPostDragVelocityWhenNoFluidIsPresent() {
        final var input = PlayerFluidInput.decode(new float[]{0, 0, 0.16725F, 0.050625F, -0.075F, 0, 0, 1});
        assertEquals(new Position3f(0.16725F, 0.050625F, -0.075F), input.velocity());
    }

    @Test
    public void multiBlockTraitsUseTheNetworkPartCountAndIntegerPaletteStates() {
        for (int count : new int[]{0, 2, 3, 4, 127}) {
            final CompoundTag trait = new CompoundTag();
            trait.putString("name", "minecraft:multi_block");
            final CompoundTag enabled = new CompoundTag();
            enabled.putByte("multi_block", (byte) 1);
            trait.put("enabled_states", enabled);
            if (count > 0) trait.putByte("part_count", (byte) count);
            final Map<String, Set<Tag>> properties = new java.util.LinkedHashMap<>();
            properties.put("custom:variant", Set.of(new IntTag(3)));
            BlockStateRewriter.addMultiBlockTrait(trait, properties);
            assertEquals(Set.of(new IntTag(3)), properties.get("custom:variant"));
            assertEquals(List.of(new IntTag(0), new IntTag(1), new IntTag(2), new IntTag(3))
                .subList(0, Math.max(2, Math.min(4, count))), List.copyOf(properties.get("minecraft:multi_block_part")));
        }
    }

    @Test
    public void slowResourcePacksStayAliveWhileChunksArriveAndTimeOutOnStalls() {
        final long second = 1_000_000_000L;
        final var transfer = new ResourcePackLoadStateTracker.TransferTimeout(0);
        assertEquals(0L, transfer.remaining(90 * second));
        for (int time = 4; time <= 180; time += 4) {
            assertTrue(transfer.remaining(time * second) > 0);
            transfer.progress(time * second);
        }
        assertEquals(second, transfer.remaining(269 * second));
        assertEquals(0L, transfer.remaining(270 * second));
        assertTrue(transfer.remaining(276 * second) < -5 * second);
    }

    @Test
    public void resourcePackTransferHasAnOverallLimitEvenWithFrequentProgress() {
        final long second = 1_000_000_000L;
        final var transfer = new ResourcePackLoadStateTracker.TransferTimeout(0);
        for (int time = 1; time < 900; time++) {
            transfer.progress(time * second);
        }
        assertEquals(0L, transfer.remaining(900 * second));
    }

    @Test
    public void replayRequiresAnAlignedFloorInTheSameColumn() {
        final var host = new Position3f(101.5F, 202.62F, 101.5F);
        final var falling = new Position3f(101.5F, 181F, 101.5F);
        assertTrue(MovementPredictionTracker.replaysThroughFloor(falling, falling, host, 1.62F));
        assertFalse(MovementPredictionTracker.replaysThroughFloor(falling, host, host, 1.62F));
        assertFalse(MovementPredictionTracker.replaysThroughFloor(falling, falling.add(1F, 0F, 0F), host, 1.62F));
        assertFalse(MovementPredictionTracker.replaysThroughFloor(falling, falling, host.add(0F, 0.3F, 0F), 1.62F));
    }

    @Test
    public void groundedRecoveryTargetsNearbyFallThroughWithoutPullingBackLedgeTravel() {
        final var authoritative = new Position3f(105.25F, 202.62F, 108.5F);
        assertTrue(MovementPredictionTracker.isBelowAuthoritativeGround(
            new Position3f(104.95F, 198.62F, 108.5F), new Position3f(105.4F, 202.62F, 108.5F), authoritative));
        assertTrue(MovementPredictionTracker.isBelowAuthoritativeGround(
            new Position3f(104.95F, 202.91F, 108.5F), new Position3f(105.4F, 202.30F, 108.5F), authoritative));
        assertFalse(MovementPredictionTracker.isBelowAuthoritativeGround(
            new Position3f(107.00F, 198.62F, 108.5F), new Position3f(107.00F, 200F, 108.5F), authoritative));
        assertFalse(MovementPredictionTracker.isBelowAuthoritativeGround(
            new Position3f(105.25F, 202.60F, 108.5F), new Position3f(105.25F, 202.60F, 108.5F), authoritative));
    }

    @Test
    public void flatBiomeTableLeavesTheBorderAndBlockEntitiesAligned() {
        for (boolean wide : new boolean[]{false, true}) {
            final ByteBuf data = Unpooled.buffer();
            try {
                for (int i = 0; i < 256; i++) {
                    if (wide) data.writeShortLE(256 + i);
                    else data.writeByte(i);
                }
                data.writeByte(0).writeByte(10);
                final var table = BedrockBiomeArray.read(data, wide);
                final var copy = table.copy();
                table.setIdAt(255, 1);
                assertEquals(wide ? 511 : 255, copy.idAt(255));
                assertEquals(0, data.readUnsignedByte());
                assertEquals(10, data.readUnsignedByte());
                assertFalse(data.isReadable());
            } finally {
                data.release();
            }
        }
    }

    @Test
    public void sprintJumpReplaysAnAirborneHitOnlyOnce() {
        final var before = new Position3f(143.26255F, 243.37319F, 98.5F);
        final var after = new Position3f(143.20013F, 243.72319F, 98.5F);
        final var host = new Position3f(142.87045F, 243.39001F, 98.5F);
        final var velocity = new Position3f(-0.056807F, 0.2646F, 0F);
        for (boolean hit : new boolean[]{false, true}) {
            final var tracker = new MovementPredictionTracker();
            tracker.record(494L, before, Position3f.ZERO, false, false, false, 20);
            if (hit) tracker.noteExternalMotion(493L, 494L);
            tracker.record(495L, after, after.subtract(before), false, false, false, 20);
            final var result = tracker.replay(494L, host, velocity, false, 495L, after, false, false, false, false);
            final var expected = hit ? host : host.add(after.subtract(before));
            assertEquals(expected.x(), result.position().x(), 0.0001F);
            assertEquals(expected.y(), result.position().y(), 0.0001F);
        }
    }

    @Test
    public void aLateHitCanInvalidateAPredictedLanding() {
        final var tracker = new MovementPredictionTracker();
        final var falling = new Position3f(142.12343F, 242.7413F, 98.5F);
        final var landed = new Position3f(142.37582F, 242.62F, 98.5F);
        final var host = new Position3f(141.77151F, 243.34828F, 98.5F);
        tracker.record(547L, falling, Position3f.ZERO, false, false, false, 20);
        tracker.record(548L, landed, landed.subtract(falling), true, false, false, 20);
        tracker.noteExternalMotion(546L, 548L);
        final var result = tracker.replay(547L, host, new Position3f(-0.09336F, 0.14998F, 0F),
            false, 548L, landed, true, false, false, false);
        assertFalse(result.onGround());
        assertEquals(host, result.position());
        assertTrue(tracker.takeExternalMotionCorrection(547L, 548L));

        final var next = new Position3f(141.78494F, 243.05923F, 98.5F);
        tracker.record(553L, host, Position3f.ZERO, false, false, false, 20);
        tracker.record(554L, next, next.subtract(host), false, false, false, 20);
        final var followUp = tracker.replay(553L, next, new Position3f(0.0583F, -0.3146F, 0F),
            false, 554L, next, false, false, false, false);
        assertEquals(next, followUp.position());
        assertFalse(tracker.takeExternalMotionCorrection(553L, 554L));
    }

    @Test
    public void delayedKnockbackDoesNotRepeatTheFirstAirborneDisplacement() {
        final var ground = new Position3f(117.745F, 202.62F, 107.701F);
        final var airborne = new Position3f(117.502F, 203.02F, 107.701F);
        final var host = new Position3f(116.961F, 203.33F, 107.701F);
        final var velocity = new Position3f(-0.0995F, 0.2257F, 0F);
        for (boolean impulse : new boolean[]{false, true}) {
            final var tracker = new MovementPredictionTracker();
            if (impulse) {
                tracker.noteExternalMotion(1188L, 1190L);
            }
            tracker.record(1190L, ground, Position3f.ZERO, true, false, false, 20);
            tracker.record(1191L, airborne, airborne.subtract(ground), false, false, false, 20);

            final var result = tracker.replay(1190L, host, velocity, false, 1191L, airborne, false, false, false, false);
            assertEquals(impulse ? host.x() : host.x() + airborne.x() - ground.x(), result.position().x(), 0.0001F);
            assertEquals(airborne.y(), result.position().y());
            assertEquals(impulse, tracker.takeExternalMotionCorrection(1190L, 1191L));
            final var repeat = tracker.replay(1190L, host, velocity, false, 1191L, result.position(), false, false, false, false);
            assertEquals(result.position(), repeat.position());
        }
    }

    @Test
    public void waterHitDoesNotReplayTheSameImpulseTwice() {
        final var before = new Position3f(94.5F, 202.62F, 103.07252F);
        final var current = new Position3f(94.31718F, 203.33498F, 102.50026F);
        final var host = new Position3f(94.31798F, 203.33163F, 102.31043F);
        final var velocity = new Position3f(-0.06434F, 0.2443F, -0.19188F);
        for (boolean impulse : new boolean[]{false, true}) {
            final var tracker = new MovementPredictionTracker();
            tracker.record(187L, before, Position3f.ZERO, true, false, true, 20);
            if (impulse) {
                tracker.noteExternalMotion(185L, 187L, true);
            }
            tracker.record(189L, current, current.subtract(before), false, false, true, 20);
            final var result = tracker.replay(187L, host, velocity, false, 189L, current, false, false, false, true);
            assertEquals(impulse, result.waterImpulse());
            assertEquals(impulse ? host.z() : host.z() + current.z() - before.z(), result.position().z(), 0.0001F);
            assertEquals(impulse ? host.y() : current.y(), result.position().y(), 0.0001F);
            assertEquals(impulse, tracker.takeExternalMotionCorrection(187L, 189L));
            final var repeat = tracker.replay(187L, host, velocity, false, 189L, result.position(), false, false, false, true);
            assertFalse(repeat.waterImpulse());
            assertEquals(result.position(), repeat.position());
        }
    }

    @Test
    public void surfaceImpulseRequiresAlignedMotionWithoutWallOrLanding() {
        final var before = new Position3f(121.405F, 205.933F, 108.518F);
        final var current = new Position3f(121.245F, 206.382F, 108.161F);
        final var host = new Position3f(121.184F, 205.298F, 107.508F);
        for (int scenario = 0; scenario < 6; scenario++) {
            final var tracker = new MovementPredictionTracker();
            tracker.recordWaterContact(722L);
            assertTrue(tracker.recentlyInWater(725L));
            assertFalse(tracker.recentlyInWater(726L));
            tracker.noteExternalMotion(scenario == 4 ? 720L : 722L, 725L, scenario != 5);
            tracker.record(727L, before, Position3f.ZERO, false, false, false, 20);
            final var velocity = new Position3f(-0.06F, 0F, scenario == 3 ? 0.107F : -0.107F);
            final var result = tracker.replay(727L, host, velocity, false, 729L, current, scenario == 1, scenario == 2, false, false);
            assertEquals(scenario == 0, result.waterImpulse());
            tracker.reset(725L);
            assertFalse(tracker.recentlyInWater(725L));
        }
    }

    @Test
    public void knockbackVelocityReconcilesOnceWithARecentPostImpulseCorrection() {
        final var tracker = new MovementPredictionTracker();
        tracker.noteExternalMotion(100L, 101L);
        assertFalse(tracker.takeExternalMotionCorrection(99L, 102L));
        assertFalse(tracker.takeExternalMotionCorrection(100L, 102L));
        assertTrue(tracker.takeExternalMotionCorrection(101L, 102L));
        assertFalse(tracker.takeExternalMotionCorrection(102L, 103L));

        tracker.noteExternalMotion(110L, 111L);
        assertFalse(tracker.takeExternalMotionCorrection(119L, 120L));

        tracker.noteExternalMotion(121L, 122L);
        tracker.reset(123L);
        assertFalse(tracker.takeExternalMotionCorrection(124L, 125L));
    }

    @Test
    public void delayedLadderCorrectionKeepsTheNewerExitHeight() {
        final var tracker = new MovementPredictionTracker();
        final var lastClimbing = new Position3f(0F, 218F, 0F);
        final var exited = new Position3f(0F, 220F, 0F);
        final var host = new Position3f(0F, 218F, 0F);
        final var climbingVelocity = new Position3f(0F, 0.2F, 0F);
        tracker.recordClimbing(100L);
        tracker.record(100L, lastClimbing, Position3f.ZERO, false, false, true, 20);
        tracker.record(104L, exited, Position3f.ZERO, false, false, false, 20);
        tracker.record(105L, exited, Position3f.ZERO, false, false, false, 20);

        final var late = tracker.replay(104L, host, climbingVelocity, false, 105L, exited,
            false, false, false, false);
        assertEquals(220F, late.position().y());
        final var current = tracker.replay(105L, host, climbingVelocity, false, 105L, exited,
            false, false, false, false);
        assertEquals(218F, current.position().y());

        tracker.record(107L, exited, Position3f.ZERO, false, false, false, 20);
        tracker.record(108L, exited, Position3f.ZERO, false, false, false, 20);
        final var afterTransition = tracker.replay(107L, host, climbingVelocity, false, 108L, exited,
            false, false, false, false);
        assertEquals(218F, afterTransition.position().y());
    }

    @Test
    public void theLadderExitGuardDoesNotDelaySwimmingOrFallingCorrections() {
        final var tracker = new MovementPredictionTracker();
        final var position = new Position3f(0F, 220F, 0F);
        final var host = new Position3f(0F, 218F, 0F);
        tracker.record(100L, position, Position3f.ZERO, false, false, true, 20);
        tracker.record(104L, position, Position3f.ZERO, false, false, false, 20);
        tracker.record(105L, position, Position3f.ZERO, false, false, false, 20);
        final var swimExit = tracker.replay(104L, host, new Position3f(0F, 0.2F, 0F), false,
            105L, position, false, false, false, false);
        assertEquals(218F, swimExit.position().y());

        tracker.recordClimbing(100L);
        tracker.record(104L, position, Position3f.ZERO, false, false, false, 20);
        tracker.record(105L, position, Position3f.ZERO, false, false, false, 20);
        final var fall = tracker.replay(104L, host, new Position3f(0F, -0.2F, 0F), false,
            105L, position, false, false, false, false);
        assertEquals(218F, fall.position().y());
    }

    @Test
    public void doorEchoMatchesEitherHalfOnceAndExpires() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var lower = new BlockPosition(-3, 64, 9);
        final var upper = new BlockPosition(-3, 65, 9);
        tracker.rememberDoor(upper, -1, 1L);
        assertFalse(tracker.consumeDoor(new BlockPosition(-4, 64, 9), 2L));
        assertTrue(tracker.consumeDoor(lower, 3L));
        assertFalse(tracker.consumeDoor(upper, 4L));
        tracker.rememberDoor(lower, 1, 5L);
        assertFalse(tracker.consumeDoor(upper, 105L));
        tracker.rememberDoor(lower, 1, 110L);
        tracker.clearPredictionsForDimensionChange();
        assertFalse(tracker.consumeDoor(lower, 111L));
    }

    @Test
    public void chunkRefreshOnlyMasksOutstandingBreaksInThatChunk() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var first = new BlockPosition(-1, 70, 16);
        final var second = new BlockPosition(-2, 70, 16);
        final var distant = new BlockPosition(0, 70, 16);
        tracker.trackBreaking(1, first, 1L);
        tracker.trackBreaking(2, second, 1L);
        tracker.trackBreaking(3, distant, 2L);

        assertEquals(Set.of(first, second), tracker.pendingBreaksInChunk(-1, 1));
        assertEquals(Set.of(distant), tracker.pendingBreaksInChunk(0, 1));
        assertFalse(tracker.confirm(first, false));
        assertEquals(Set.of(first, second), tracker.pendingBreaksInChunk(-1, 1));
        assertTrue(tracker.confirm(first, true));
        assertEquals(Set.of(second), tracker.pendingBreaksInChunk(-1, 1));

        assertEquals(List.of(second), tracker.expire(101L).resyncPositions());
        assertTrue(tracker.pendingBreaksInChunk(-1, 1).isEmpty());
        assertEquals(Set.of(distant), tracker.pendingBreaksInChunk(0, 1));
    }

    @Test
    public void replayElytraVelocityWithThePositionAfterABoost() {
        // A LAN dive after a rocket. The host corrected tick 798 two ticks later.
        final var tracker = new MovementPredictionTracker();
        final var predicted = new Position3f(0F, -0.143F, 1.591F);
        final var server = new Position3f(0F, 0.10855217F, 1.3786626F);
        final var latest = new Position3f(0F, -0.153F, 1.588F);
        tracker.record(798, Position3f.ZERO, predicted, false, false, false, 8, predicted);
        tracker.record(799, Position3f.ZERO, predicted, false, false, false, 8, predicted);
        tracker.record(800, Position3f.ZERO, latest, false, false, false, 8, latest);
        final var corrected = tracker.replayGlideVelocity(798, server);
        assertEquals(0.09855217F, corrected.y(), 0.00001F);
        assertEquals(1.3756626F, corrected.z(), 0.00001F);
        assertEquals(corrected, tracker.replayGlideVelocity(798, server));
        assertEquals(server, tracker.replayGlideVelocity(800, server));
    }

    @Test
    public void glideCorrectionsCannotCrossLandingsWallsOrMissingHistory() {
        final var velocity = new Position3f(0F, -0.15F, 1.9F);
        for (int barrier = 0; barrier < 4; barrier++) {
            final var tracker = new MovementPredictionTracker();
            tracker.record(1, Position3f.ZERO, velocity, false, false, false, 8, velocity);
            if (barrier != 3) {
                tracker.record(2, Position3f.ZERO, velocity, barrier == 0, barrier == 1, false, 8, barrier == 2 ? null : velocity);
            }
            tracker.record(3, Position3f.ZERO, velocity, false, false, false, 8, velocity);
            assertNull(tracker.replayGlideVelocity(1, Position3f.ZERO));
            assertNull(tracker.replayGlideVelocity(0, velocity));
            assertEquals(velocity, tracker.replayGlideVelocity(3, velocity));
        }
    }

    @Test
    public void aLateRocketDoesNotApplyTheSameAccelerationTwice() {
        final var before = new Position3f(0F, 0F, 0.5F);
        final var boost = new Position3f(0F, 0F, 1.5F);
        for (final float speed : new float[]{0.5F, 1.25F, 1.5F, 1.75F}) {
            final var tracker = new MovementPredictionTracker();
            final var later = new Position3f(0.25F, -0.125F, speed);
            tracker.record(10, Position3f.ZERO, before, false, false, false, 8, before);
            tracker.record(11, Position3f.ZERO, later, false, false, false, 8, later);
            assertEquals(new Position3f(0.25F, -0.125F, Math.max(speed, boost.z())),
                tracker.replayGlideVelocity(10, boost));
        }
    }

    @Test
    public void replaysBoatVelocityAndHeadingWithoutLosingNewerSteering() {
        final var predictions = new MovementPredictionTracker();
        predictions.recordVehicle(10, Position3f.ZERO, Position3f.ZERO, false, 8,
            new MovementPredictionTracker.VehicleMotion(new Position3f(0.3F, 0, 0), new Position2f(0, 177)));
        predictions.recordVehicle(11, Position3f.ZERO, Position3f.ZERO, false, 8,
            new MovementPredictionTracker.VehicleMotion(new Position3f(0.25F, 0, -0.1F), new Position2f(0, -175)));

        final var authoritative = new MovementPredictionTracker.VehicleMotion(
            new Position3f(0.2F, 0, 0.05F), new Position2f(0, -179));
        final var motion = predictions.replayVehicleMotion(10, authoritative);
        assertEquals(0.15F, motion.velocity().x(), 0.00001F);
        assertEquals(-0.05F, motion.velocity().z(), 0.00001F);
        assertEquals(-171F, motion.rotation().y(), 0.00001F);
        assertEquals(motion, predictions.replayVehicleMotion(10, authoritative));
    }

    @Test
    public void java264EntityMovementConsumesEntirePositionPath() throws Exception {
        final var packet = new PacketWrapperImpl(ClientboundPackets26_4.ENTITY_POSITION_SYNC, null, null);
        PacketFactory.writeJavaEntityPosition(packet, 17, 1.25, 43, -2.5, 90, 12, -27, true);
        final var bytes = Unpooled.buffer();
        try {
            packet.writeToBuffer(bytes);
            assertEquals(ClientboundPackets26_4.ENTITY_POSITION_SYNC.getId(), Types.VAR_INT.readPrimitive(bytes));
            final var decoded = ClientboundEntityPositionSyncPacket.STREAM_CODEC.decode(new FriendlyByteBuf(bytes));
            assertEquals(17, decoded.id());
            final var stepped = (PositionPath.Stepped) decoded.position();
            assertEquals(1, stepped.steps().size());
            assertEquals(new Vec3(1.25, 43, -2.5), stepped.steps().getFirst().position());
            assertFalse(stepped.startImmediately());
            assertEquals(90F, decoded.yRot());
            assertEquals(12F, decoded.xRot());
            assertEquals(-27F, decoded.yHeadRot());
            assertTrue(decoded.onGround());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }

    @Test
    public void writesJava264RespawnWithoutTheRemovedDebugFlag() throws Exception {
        final var packet = new PacketWrapperImpl(ClientboundPackets26_4.RESPAWN, null, null);
        PacketFactory.writeJavaSpawnInfo(packet, Dimension.values()[0], GameMode.values()[0], true);
        packet.write(Types.BYTE, (byte) 3);
        final var bytes = Unpooled.buffer();
        try {
            packet.writeToBuffer(bytes);
            assertEquals(ClientboundPackets26_4.RESPAWN.getId(), Types.VAR_INT.readPrimitive(bytes));
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertEquals("minecraft:overworld", Types.STRING.read(bytes));
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertTrue(bytes.readBoolean());
            assertFalse(bytes.readBoolean());
            assertEquals(0, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(64, Types.VAR_INT.readPrimitive(bytes));
            assertEquals(3, bytes.readUnsignedByte());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }

    @Test
    public void eatingCannotSetClimbingOrSleepFlags() {
        final Entity player = new Entity(null, 1, 2, "minecraft:player", 3, null, null);
        player.entityData().put(ActorDataIds.RESERVED_0, new EntityData(0, EntityDataTypesBedrock.LONG, Long.MIN_VALUE));
        assertEquals(Set.of(ActorFlags.EATING), player.entityFlags());
        player.entityData().put(ActorDataIds.RESERVED_092, new EntityData(92, EntityDataTypesBedrock.LONG, Long.MIN_VALUE | 1L));
        assertEquals(Set.of(ActorFlags.EATING, ActorFlags.LAYING_DOWN, ActorFlags.USES_LEGACY_FRICTION), player.entityFlags());
        player.entityData().remove(ActorDataIds.RESERVED_0);
        assertEquals(Set.of(ActorFlags.LAYING_DOWN, ActorFlags.USES_LEGACY_FRICTION), player.entityFlags());
    }

    @Test
    public void directActorFlagChecksMatchBothWireWords() {
        final Entity player = new Entity(null, 1, 2, "minecraft:player", 3, null, null);
        for (final ActorFlags flag : ActorFlags.values()) {
            final int bit = flag.getValue();
            if (bit < 0 || bit >= 128) {
                continue;
            }
            final ActorDataIds id = bit < 64 ? ActorDataIds.RESERVED_0 : ActorDataIds.RESERVED_092;
            player.entityData().clear();
            player.entityData().put(id, new EntityData(id.getValue(), EntityDataTypesBedrock.LONG, 1L << (bit % 64)));
            assertEquals(Set.of(flag), player.entityFlags());
            for (final ActorFlags other : ActorFlags.values()) {
                assertEquals(flag == other, player.hasEntityFlag(other));
            }
        }
    }

    @Test
    public void fallingBlockSpawnUsesItsBedrockVariantState() {
        final EntityData variant = new EntityData(
            ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, 123_456
        );

        assertEquals(123_456, EntityPackets.bedrockFallingBlockState(
            "minecraft:falling_block", new EntityData[]{variant}
        ));
        assertEquals(-1, EntityPackets.bedrockFallingBlockState(
            "minecraft:zombie", new EntityData[]{variant}
        ));
    }

    @Test
    public void visibleExtraLayerFluidReplacesAirButWaterlogsSolids() {
        assertEquals(42, ChunkTracker.visibleLayerBlockState(0, 42, 0));
        assertEquals(7, ChunkTracker.visibleLayerBlockState(7, 42, 0));
        assertEquals(0, ChunkTracker.visibleLayerBlockState(0, 0, 0));
    }

    @Test
    public void allPlayersSleepingAdvancesClientHostedWorldsToDawn() {
        assertTrue(WorldEffectPackets.advancesJavaTimeToDawn(LevelEvent.AllPlayersSleeping));
        assertFalse(WorldEffectPackets.advancesJavaTimeToDawn(LevelEvent.SleepingPlayers));
    }

    @Test
    public void emptyPendingChunkSectionReadsAsAirInsteadOfDisconnecting() {
        assertFalse(ChunkTracker.hasBlockPalette(new BedrockChunkSectionImpl()));
        assertFalse(ChunkTracker.hasBlockPalette(null));
    }

    @Test
    public void isolatedServerRouteKeepsItsRouteIdentityOffTheBedrockWire() {
        assertEquals(2168, new BedrockProtocol(2168).wireProtocolVersion(1001));
        assertEquals(2169, new BedrockProtocol().wireProtocolVersion(2169));
    }

    @Test
    public void brewingStandWithoutAnItemsListStillOpensSafely() {
        final CompoundTag bedrockTag = new CompoundTag();
        final CompoundTag javaTag = new BrewingStandBlockEntityRewriter()
                .toJava(null, new BedrockBlockEntity(bedrockTag)).tag();

        assertTrue(javaTag.getListTag("Items", CompoundTag.class).isEmpty());
    }

    @Test
    public void creatorPlayerSkinConsumesTheProtocol2168Layout() {
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.STRING.write(buffer, "creator-skin");
            BedrockTypes.STRING.write(buffer, "{\"geometry\":{\"default\":\"geometry.humanoid.customSlim\"}}");
            BedrockTypes.IMAGE.write(buffer, new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB));

            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1); // animations
            BedrockTypes.IMAGE.write(buffer, null);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 2); // animation type
            buffer.writeFloatLE(3.5F);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1); // expression type

            BedrockTypes.IMAGE.write(buffer, null); // cape
            BedrockTypes.STRING.write(buffer, "geometry-data");
            BedrockTypes.STRING.write(buffer, "1.21.0");
            BedrockTypes.STRING.write(buffer, "animation-data");
            BedrockTypes.STRING.write(buffer, "cape-id");
            BedrockTypes.STRING.write(buffer, "full-skin-id");
            buffer.writeByte(0); // slim arm size
            buffer.writeIntLE(0x78123456);

            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1); // persona pieces
            BedrockTypes.STRING.write(buffer, "piece-id");
            buffer.writeIntLE(14); // hair
            BedrockTypes.UUID.write(buffer, UUID.fromString("01234567-89ab-cdef-0123-456789abcdef"));
            buffer.writeBoolean(false);
            BedrockTypes.STRING.write(buffer, "product-id");

            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1); // persona tints
            BedrockTypes.STRING.write(buffer, "persona_hair");
            buffer.writeIntLE(0x12010203);
            buffer.writeIntLE(0xFF040506);
            buffer.writeIntLE(0xFF070809);
            buffer.writeIntLE(0xFF0A0B0C);

            buffer.writeBoolean(true); // premium
            buffer.writeBoolean(true); // persona
            buffer.writeBoolean(false); // cape on classic
            buffer.writeBoolean(false); // primary user
            buffer.writeBoolean(true); // overriding appearance
            BedrockTypes.STRING.write(buffer, "true"); // trusted
            BedrockTypes.STRING.write(buffer, "profile-hash");
            BedrockTypes.STRING.write(buffer, "new-skin-name"); // next PLAYER_SKIN field

            final SkinData skin = BedrockTypes.SKIN.read(buffer);
            assertEquals("creator-skin", skin.skinId());
            assertEquals(128, skin.skinData().getWidth());
            assertEquals(1, skin.animations().size());
            assertEquals(2, skin.animations().getFirst().type());
            assertEquals("Slim", skin.armSize());
            assertEquals("#78123456", skin.skinColor());
            assertEquals("#12010203", skin.tintColors().getFirst().colors().getFirst());
            assertEquals("Hair", skin.personaPieces().getFirst().type());
            assertEquals("persona_hair", skin.tintColors().getFirst().type());
            assertTrue(skin.persona());
            assertTrue(skin.overridingPlayerAppearance());
            assertEquals("new-skin-name", BedrockTypes.STRING.read(buffer));
            assertEquals(0, buffer.readableBytes());
            buffer.clear();
            BedrockTypes.SKIN.write(buffer, skin);
            BedrockTypes.STRING.write(buffer, "after-reencoded-skin");
            final SkinData rewritten = BedrockTypes.SKIN.read(buffer);
            assertEquals(skin.skinColor(), rewritten.skinColor());
            assertEquals(skin.personaPieces(), rewritten.personaPieces());
            assertEquals(skin.tintColors(), rewritten.tintColors());
            assertEquals("after-reencoded-skin", BedrockTypes.STRING.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void repeatedWorldDiagnosticsAreBoundedPerConnection() {
        final BoundedDiagnosticLimiter limiter = new BoundedDiagnosticLimiter(2);

        assertTrue(limiter.shouldLog(11L));
        assertFalse(limiter.shouldLog(11L));
        assertTrue(limiter.shouldLog(12L));
        assertTrue(limiter.isFull());
        assertFalse(limiter.shouldLog(13L));
    }

    @Test
    public void immediateIdenticalPlayerChatCopiesAreSuppressedNarrowly() {
        final PlayerChatDuplicateTracker tracker = new PlayerChatDuplicateTracker(100L);

        assertFalse(tracker.shouldSuppress("Alex", "hello", false, 1_000L));
        assertTrue(tracker.shouldSuppress("Alex", "hello", false, 1_050L));
        assertFalse(tracker.shouldSuppress("Alex", "hello", false, 1_101L));
        assertFalse(tracker.shouldSuppress("Steve", "hello", false, 1_110L));
        assertFalse(tracker.shouldSuppress("Steve", "different", false, 1_120L));
        assertFalse(tracker.shouldSuppress("Steve", "hello", false, 1_130L));
        assertFalse(tracker.shouldSuppress("Steve", "hello", true, 1_140L));
    }

    @Test
    public void remotePlayerRespawnRestoresHealthFromTheDeadSnapshot() {
        final EntityAttribute deadHealth = new EntityAttribute("minecraft:health", 0F, 0F, 40F);
        final EntityAttribute restoredHealth = LivingEntity.respawnHealthAttribute(deadHealth);

        assertEquals(0F, deadHealth.currentValue());
        assertEquals(40F, restoredHealth.currentValue());
    }

    @Test
    public void unchangedUseStillWaitsForEarlierBridgeAndBreakPredictions() {
        final var tracker = new BlockPlacementPredictionTracker();
        final BlockPosition support = new BlockPosition(3, 80, 2);
        final BlockPosition bridge = new BlockPosition(4, 80, 2);
        assertEquals(1, tracker.requestAcknowledgement(1));
        tracker.trackPlacement(2, support, bridge, 712, 10);
        assertEquals(-1, tracker.requestAcknowledgement(3));
        tracker.trackBreaking(4, support, 11);
        assertEquals(-1, tracker.requestAcknowledgement(5));
        assertTrue(tracker.confirm(bridge, false));
        assertEquals(3, tracker.pollAcknowledgement());
        assertFalse(tracker.confirm(support, false));
        assertEquals(-1, tracker.pollAcknowledgement());
        assertTrue(tracker.confirm(support, true));
        assertEquals(5, tracker.pollAcknowledgement());
    }

    @Test
    public void centerLightingMatchesFullRegionIncludingNeighborLightAndOverrides() {
        final int[][][] region = new int[9][2][4096];
        final byte[] emission = {0, 15, 0};
        final byte[] opacity = {0, 0, 15};
        region[3][0][15] = 1;
        region[4][1][16] = 2;
        region[5][1][0] = LightEngine.lightOverride(12, 2);
        region[6] = null;
        for (boolean sky : new boolean[]{true, false}) {
            final var full = LightEngine.computeRegionLight(region, 2, sky, emission, opacity)[4];
            final var center = LightEngine.computeCenterLight(region, 2, sky, emission, opacity);
            assertEquals(14, center.blockLight(1)[0] & 15);
            for (int i = 0; i < full.skyLightLength(); i++) {
                assertArrayEquals(full.blockLight(i), center.blockLight(i));
                assertArrayEquals(full.skyLight(i), center.skyLight(i));
            }
        }
    }

    @Test
    public void lightBuffersDoNotLeakBetweenChunksOrChangeEarlierPackets() {
        final byte[] emission = {0, 15, 0};
        final byte[] opacity = {0, 0, 15};
        final int[][][] region = new int[9][][];
        region[4] = new int[1][4096];
        region[4][0][0] = 1;
        final var first = LightEngine.computeCenterLight(region, 1, true, emission, opacity);
        final byte[] original = first.blockLight(1).clone();
        assertEquals(0xEF, original[0] & 0xFF);

        for (int i = 0; i < 4; i++) {
            java.util.Arrays.fill(region[4][0], 2);
            final var dark = LightEngine.computeCenterLight(region, 1, true, emission, opacity);
            assertNull(dark.skyLight(1));
            assertNull(dark.blockLight(1));

            java.util.Arrays.fill(region[4][0], 0);
            region[4][0][4095] = 1;
            final var other = LightEngine.computeCenterLight(region, 1, false, emission, opacity);
            assertNull(other.skyLight(1));
            assertEquals(0xFE, other.blockLight(1)[2047] & 0xFF);
            assertArrayEquals(original, first.blockLight(1));
        }
    }

    @Test
    public void uniformLightingSectionsMatchExpandedBlockStates() {
        final byte[] emission = {0, 0};
        final byte[] opacity = {0, 15};
        final int[][] compact = {{1}, {LightEngine.lightOverride(9, 2)}, {0}};
        final int[][] expanded = new int[compact.length][4096];
        for (int i = 0; i < compact.length; i++) {
            java.util.Arrays.fill(expanded[i], compact[i][0]);
        }
        for (boolean sky : new boolean[]{true, false}) {
            final var expected = LightEngine.computeIsolatedLight(expanded, expanded.length, sky, emission, opacity);
            final var actual = LightEngine.computeIsolatedLight(compact, compact.length, sky, emission, opacity);
            for (int i = 0; i < expected.skyLightLength(); i++) {
                assertArrayEquals(expected.blockLight(i), actual.blockLight(i));
                assertArrayEquals(expected.skyLight(i), actual.skyLight(i));
            }
        }
    }

    @Test
    public void initialLightMatchesARegionWithOpaqueMissingNeighbors() {
        final int[][][] region = new int[9][][];
        final int[][] chunk = region[4] = new int[24][4096];
        final byte[] emission = {0, 0, 15};
        final byte[] opacity = {0, 15, 0};
        chunk[0][0] = 2;
        chunk[3] = null;
        chunk[10][4095] = LightEngine.lightOverride(11, 1);
        java.util.Arrays.fill(chunk[11], 1);
        chunk[11][255] = 0;
        for (boolean sky : new boolean[]{true, false}) {
            final var full = LightEngine.computeRegionLight(region, 24, sky, emission, opacity)[4];
            final var single = LightEngine.computeIsolatedLight(chunk, 24, sky, emission, opacity);
            for (int i = 0; i < full.skyLightLength(); i++) {
                assertArrayEquals(full.blockLight(i), single.blockLight(i));
                assertArrayEquals(full.skyLight(i), single.skyLight(i));
            }
        }
    }

    @Test
    public void clearSectionsAboveTheRoofDoNotLeakLightThroughMissingSections() {
        final int[][][] region = new int[9][][];
        region[4] = new int[24][4096];
        final byte[] emission = {0, 0, 15};
        final byte[] opacity = {0, 15, 0};
        region[4][20][0] = 2;
        for (boolean missing : new boolean[]{true, false}) {
            region[4][12] = missing ? null : new int[4096];
            if (!missing) {
                java.util.Arrays.fill(region[4][12], 1);
            }
            final var center = LightEngine.computeCenterLight(region, 24, true, emission, opacity);
            assertNull(center.skyLight(12));
            assertNull(center.skyLight(13));
            assertEquals(15, center.skyLight(14)[0] & 15);
            assertEquals(15, center.skyLight(24)[0] & 15);
            assertEquals(15, center.blockLight(21)[0] & 15);
            assertEquals(14, (center.blockLight(21)[0] >>> 4) & 15);
            assertNull(center.blockLight(12));
        }
    }

    @Test
    public void blockEditRelightsEveryNeighborWithinFourteenSteps() {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        final int nearestX = Math.clamp(x, 16 * dx, 16 * dx + 15);
                        final int nearestZ = Math.clamp(z, 16 * dz, 16 * dz + 15);
                        assertEquals(Math.abs(nearestX - x) + Math.abs(nearestZ - z) <= 14,
                            ChunkTracker.lightCanReachChunk(x, z, dx, dz));
                    }
                }
            }
        }
    }

    @Test
    public void earlyClicksOpenOnceAndDrainInOrderOnlyForThePlayerMenu() {
        final var tracker = new InventoryTracker(null);
        final var clicks = new java.util.ArrayList<Integer>();
        assertEquals(InventoryTracker.OpeningClick.OPEN, tracker.queueOpeningClick(menu -> clicks.add(1)));
        assertEquals(InventoryTracker.OpeningClick.QUEUED, tracker.queueOpeningClick(menu -> clicks.add(2)));
        assertTrue(clicks.isEmpty());
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        assertEquals(List.of(1, 2), clicks);

        tracker.queueOpeningClick(menu -> clicks.add(3));
        tracker.cancelOpeningClicks();
        tracker.queueOpeningClick(menu -> clicks.add(4));
        tracker.setCurrentContainer(new SlotChangeCountingContainer());
        tracker.setCurrentContainerClosed(false);
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        assertEquals(List.of(1, 2), clicks);
    }

    @Test
    public void creativeCloseBeforeBedrockOpenWaitsForTheLastSlotAndRunsOnce() {
        final var tracker = new InventoryTracker(null);
        final var events = new java.util.ArrayList<String>();
        assertFalse(tracker.deferOpeningClose(menu -> fail("No menu requested")));
        assertEquals(InventoryTracker.OpeningClick.OPEN, tracker.queueCreativeClick(menu -> events.add("stone")));
        assertEquals(InventoryTracker.OpeningClick.QUEUED, tracker.queueCreativeClick(menu -> events.add("diamond")));
        assertTrue(tracker.deferOpeningClose(menu -> events.add("close")));
        assertTrue(events.isEmpty());
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        assertEquals(List.of("stone", "diamond", "close"), events);
    }

    @Test
    public void cancelledCreativeMenuCannotCloseTheNextInventory() {
        final var tracker = new InventoryTracker(null);
        tracker.queueCreativeClick(menu -> fail("Stale slot change"));
        assertTrue(tracker.deferOpeningClose(menu -> fail("Stale close")));
        tracker.cancelOpeningClicks();
        assertEquals(InventoryTracker.OpeningClick.OPEN, tracker.queueCreativeClick(menu -> {}));
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
    }

    @Test
    public void creativeCanClearAllPlayerSlotsBeforeOpenWithoutDroppingTheFirstBatch() {
        final var tracker = new InventoryTracker(null);
        final var slots = new java.util.ArrayList<Integer>();
        for (int slot = 0; slot < 46; slot++) {
            final int index = slot;
            assertEquals(slot == 0 ? InventoryTracker.OpeningClick.OPEN : InventoryTracker.OpeningClick.QUEUED,
                tracker.queueCreativeClick(menu -> slots.add(index)));
        }
        assertTrue(slots.isEmpty());
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
        assertEquals(java.util.stream.IntStream.range(0, 46).boxed().toList(), slots);
    }

    @Test
    public void overflowingEarlyClicksResyncWithoutExecutingAPartialMove() {
        final var tracker = new InventoryTracker(null);
        for (int i = 0; i < 32; i++) {
            tracker.queueOpeningClick(menu -> { throw new AssertionError("Replayed an overflowing burst"); });
        }
        assertEquals(InventoryTracker.OpeningClick.RESYNC, tracker.queueOpeningClick(menu -> {}));
        tracker.onInventoryContainerOpened(tracker.getInventoryContainer());
    }

    @Test
    public void onlyAcceptedPredictedPlayerPickupsCanSkipAnIntermediateCursorEcho() {
        final var inventory = new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.InventoryContainer, null), 12, 91);
        final var cursor = new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, 0);
        final var chest = new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.LevelEntityContainer, null), 0, 42);
        final var pending = new InventoryRequestTracker.PendingRequest(Map.of(),
            List.of(new InventoryStackRequest.Take(4, inventory, cursor)), false, null);
        assertTrue(InventoryPackets.canSkipPickupEcho(pending, ItemStackNetResult.Success, true, true));
        assertFalse(InventoryPackets.canSkipPickupEcho(pending, ItemStackNetResult.Error, true, true));
        assertFalse(InventoryPackets.canSkipPickupEcho(pending, ItemStackNetResult.Success, false, true));
        assertFalse(InventoryPackets.canSkipPickupEcho(pending, ItemStackNetResult.Success, true, false));
        assertFalse(InventoryPackets.canSkipPickupEcho(new InventoryRequestTracker.PendingRequest(
            Map.of(), pending.actions(), true, null), ItemStackNetResult.Success, true, true));
        assertFalse(InventoryPackets.canSkipPickupEcho(new InventoryRequestTracker.PendingRequest(
            Map.of(), List.of(new InventoryStackRequest.Take(4, chest, cursor)), false, null), ItemStackNetResult.Success, true, true));
    }

    @Test
    public void placementAcknowledgementsWaitForAuthoritativeUpdatesInSequenceOrder() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(100L);
        final BlockPosition firstClicked = new BlockPosition(1, 64, 1);
        final BlockPosition firstPlaced = new BlockPosition(1, 65, 1);
        final BlockPosition secondClicked = new BlockPosition(2, 64, 1);
        final BlockPosition secondPlaced = new BlockPosition(2, 65, 1);

        tracker.track(1, firstClicked, firstPlaced, 0L);
        assertEquals(-1, tracker.requestAcknowledgement(1));
        tracker.track(2, secondClicked, secondPlaced, 1L);
        assertEquals(-1, tracker.requestAcknowledgement(2));
        assertEquals(-1, tracker.requestAcknowledgement(3));

        assertFalse(tracker.confirm(firstClicked, false));
        assertTrue(tracker.confirm(secondPlaced, false));
        assertEquals(-1, tracker.pollAcknowledgement());
        assertTrue(tracker.confirm(firstPlaced, false));
        assertEquals(3, tracker.pollAcknowledgement());
    }

    @Test
    public void placementTimeoutResyncsBothCandidatePositionsBeforeAcknowledging() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(100L);
        final BlockPosition clicked = new BlockPosition(4, 70, 4);
        final BlockPosition adjacent = new BlockPosition(4, 71, 4);

        tracker.track(7, clicked, adjacent, 10L);
        assertEquals(6, tracker.requestAcknowledgement(7));
        assertEquals(List.of(), tracker.expire(109L).resyncPositions());
        assertEquals(-1, tracker.pollAcknowledgement());

        assertEquals(List.of(clicked, adjacent), tracker.expire(110L).resyncPositions());
        assertEquals(7, tracker.pollAcknowledgement());
    }

    @Test
    public void placementHintsOnlyApplyToThePredictedPositionAndSequence() {
        final var target = new BlockPosition(-12, 80, 37);
        final int[] hint = {23, -12, 80, 37, 456};
        assertEquals(456, BlockPlacementPredictionTracker.placedJavaState(hint, 23, target));
        assertEquals(-1, BlockPlacementPredictionTracker.placedJavaState(hint, 24, target));
        assertEquals(-1, BlockPlacementPredictionTracker.placedJavaState(hint, 23, new BlockPosition(-12, 81, 37)));
        assertEquals(-1, BlockPlacementPredictionTracker.placedJavaState(null, 23, target));
        assertEquals(-1, BlockPlacementPredictionTracker.placedJavaState(new int[4], 23, target));
    }

    @Test
    public void replacingTheClickedBlockWaitsForItsOwnUpdate() {
        final var clicked = new BlockPosition(4, 88, -3);
        final var adjacent = new BlockPosition(4, 89, -3);
        final int[] hint = {12, 4, 88, -3, 764};
        assertEquals(clicked, BlockPlacementPredictionTracker.placementTarget(hint, 12, clicked, adjacent));
        assertEquals(adjacent, BlockPlacementPredictionTracker.placementTarget(hint, 13, clicked, adjacent));
        assertEquals(adjacent, BlockPlacementPredictionTracker.placementTarget(null, 12, clicked, adjacent));
        hint[4] = 0;
        assertEquals(adjacent, BlockPlacementPredictionTracker.placementTarget(hint, 12, clicked, adjacent));
    }

    @Test
    public void rejectingBridgeSupportReconcilesOnlyItsDescendantsBeforeAck() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var start = new BlockPosition(0, 64, 0);
        final var ledge = new BlockPosition(1, 64, 0);
        final var step = new BlockPosition(1, 65, 0);
        final var end = new BlockPosition(2, 65, 0);
        final var other = new BlockPosition(-1, 64, 0);
        tracker.trackPlacement(1, start, ledge, 712, 0);
        tracker.trackPlacement(2, ledge, step, 712, 2);
        tracker.trackPlacement(3, step, end, 712, 3);
        tracker.trackPlacement(4, start, other, 713, 4);
        tracker.requestAcknowledgement(4);
        assertTrue(tracker.resolveBlockUpdate(ledge, true));
        assertEquals(7, tracker.predictedBlockState(end, 7, 7, 5));
        assertEquals(1, tracker.pollAcknowledgement());
        assertEquals(List.of(step, end), tracker.expire(6).resyncPositions());
        assertEquals(3, tracker.pollAcknowledgement());
        assertEquals(713, tracker.predictedBlockState(other, 7, 7, 6));
        assertTrue(tracker.resolveBlockUpdate(other, false));
        assertEquals(4, tracker.pollAcknowledgement());
    }

    @Test
    public void supportTimeoutStopsAtAnIndependentlyConfirmedBlock() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var start = new BlockPosition(0, 64, 0);
        final var first = new BlockPosition(1, 64, 0);
        final var second = new BlockPosition(2, 64, 0);
        final var third = new BlockPosition(3, 64, 0);
        final var fourth = new BlockPosition(4, 64, 0);
        tracker.trackPlacement(1, start, first, 712, 0);
        tracker.trackPlacement(2, first, second, 712, 10);
        tracker.trackPlacement(3, second, third, 712, 20);
        tracker.trackPlacement(4, third, fourth, 712, 30);
        assertTrue(tracker.confirm(third, false));
        assertEquals(7, tracker.predictedBlockState(second, 7, 7, 100));
        assertEquals(List.of(start, first, second), tracker.expire(100).resyncPositions());
        assertEquals(712, tracker.predictedBlockState(fourth, 7, 7, 100));
    }

    @Test
    public void rejectedBridgeSupportStopsPredictionWithoutWaitingForTimeout() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var start = new BlockPosition(0, 64, 0);
        final var target = new BlockPosition(1, 64, 0);
        tracker.trackPlacement(10, start, target, 712, 0);
        assertEquals(9, tracker.requestAcknowledgement(10));
        assertEquals(712, tracker.predictedBlockState(target, 7, 7, 1));
        assertFalse(tracker.resolveBlockUpdate(start, true));
        assertTrue(tracker.resolveBlockUpdate(target, true));
        assertEquals(7, tracker.predictedBlockState(target, 7, 7, 2));
        assertEquals(10, tracker.pollAcknowledgement());
        assertFalse(tracker.resolveBlockUpdate(target, true));
        assertTrue(tracker.expire(100).resyncPositions().isEmpty());
    }

    @Test
    public void breakConfirmationDoesNotCancelRebuildingTheSamePosition() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var target = new BlockPosition(1, 64, 0);
        tracker.trackBreaking(10, target, 0);
        tracker.trackPlacement(11, new BlockPosition(0, 64, 0), target, 712, 1);
        assertEquals(9, tracker.requestAcknowledgement(11));
        assertTrue(tracker.resolveBlockUpdate(target, true));
        assertEquals(10, tracker.pollAcknowledgement());
        assertEquals(712, tracker.predictedBlockState(target, 7, 7, 2));
        assertTrue(tracker.resolveBlockUpdate(target, false));
        assertEquals(11, tracker.pollAcknowledgement());
    }

    @Test
    public void turningALogBridgeKeepsTheStackCountAndEachSupportsOwnAxis() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var stack = new BedrockItem(123, (short) 0, (byte) 32);
        stack.setNetId(55);
        final var start = new BlockPosition(0, 64, 0);
        final var east = new BlockPosition(1, 64, 0);
        final var south = new BlockPosition(1, 64, 1);
        final int air = 7, xAxis = -712, zAxis = 714;
        tracker.trackBridgePlacement(1, start, east, xAxis, 0, 2, stack);
        final var wire = tracker.trackBridgePlacement(2, east, south, zAxis, 1, 2, stack);
        assertEquals(31, wire.amount());
        assertEquals(32, stack.amount());
        assertEquals(xAxis, tracker.predictedBlockState(east, air, air, 2));
        assertEquals(zAxis, tracker.predictedBlockState(south, air, air, 2));
        assertEquals(99, tracker.predictedBlockState(south, 99, air, 2));
        assertEquals(air, tracker.predictedBlockState(east, air, air, 100));
        assertEquals(air, tracker.predictedBlockState(south, air, air, 101));
    }

    @Test
    public void survivalBridgeUsesRemainingCountsWithoutChangingTheAuthoritativeStack() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var stack = new BedrockItem(123, (short) 0, (byte) 32);
        stack.setNetId(55);
        for (int i = 0; i < 3; i++) {
            final var wire = tracker.trackBridgePlacement(i + 1, new BlockPosition(i, 64, 0), new BlockPosition(i + 1, 64, 0),
                712, i, 2, stack);
            assertEquals(32 - i, wire.amount());
            assertEquals(55, wire.netId());
            assertEquals(32, stack.amount());
        }
        final var last = new BlockPosition(3, 64, 0);
        final var next = new BlockPosition(4, 64, 0);
        assertTrue(tracker.confirm(last, false));
        assertSame(stack, tracker.trackBridgePlacement(4, last, next, 712, 4, 2, stack));
    }

    @Test
    public void bridgeCountsSurviveDuplicateSlotsAndLateAcknowledgements() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var stack = new BedrockItem(123, (short) 0, (byte) 45);
        stack.setNetId(1);
        for (int i = 0; i < 6; i++) {
            final var server = stack.copy();
            final int confirmed = Math.max(0, i - 1);
            server.setNetId(1 + confirmed);
            server.setAmount(45 - confirmed);
            if (confirmed > 0) assertTrue(tracker.confirm(new BlockPosition(confirmed, 64, 0), false));
            final var wire = tracker.trackBridgePlacement(i + 1, new BlockPosition(i, 64, 0), new BlockPosition(i + 1, 64, 0),
                712, i, 2, server);
            assertEquals(45 - i, wire.amount());
            assertEquals(server.netId(), wire.netId());
            assertEquals(45 - confirmed, server.amount());
        }
    }

    @Test
    public void aReplacementStackWithTheSameCountStopsBridgePrediction() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var stack = new BedrockItem(123, (short) 0, (byte) 45);
        stack.setNetId(1);
        final var placed = new BlockPosition(1, 64, 0);
        tracker.trackBridgePlacement(1, new BlockPosition(0, 64, 0), placed, 712, 0, 2, stack);
        final var replacement = stack.copy();
        replacement.setNetId(2);
        assertSame(replacement, tracker.trackBridgePlacement(2, placed, new BlockPosition(2, 64, 0), 712, 1, 2, replacement));
    }

    @Test
    public void bridgeCountsDoNotCrossSlotChangesResyncsTimeoutsOrDimensionChanges() {
        final var support = new BlockPosition(1, 64, 0);
        final var placed = new BlockPosition(2, 64, 0);
        final var next = new BlockPosition(3, 64, 0);
        final var stack = new BedrockItem(123, (short) 0, (byte) 32);
        final var tracker = new BlockPlacementPredictionTracker(100);
        tracker.trackBridgePlacement(1, support, placed, 712, 0, 2, stack);
        assertSame(stack, tracker.trackBridgePlacement(2, placed, next, 712, 1, 3, stack));
        final var corrected = stack.copy();
        assertSame(corrected, tracker.trackBridgePlacement(3, placed, next, 712, 2, 2, corrected));
        assertSame(stack, tracker.trackBridgePlacement(4, placed, next, 712, 100, 2, stack));
        tracker.clearPredictionsForDimensionChange();
        assertSame(stack, tracker.trackBridgePlacement(5, next, support, 712, 101, 2, stack));
    }

    @Test
    public void chainedPlacementUsesPendingSupportOnlyUntilTheServerCanReportItsState() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(50);
        final BlockPosition clicked = new BlockPosition(0, 99, 12);
        final BlockPosition placed = new BlockPosition(0, 99, 13);
        final int air = -604749536;
        final int stone = -2144268767;

        tracker.trackPlacement(1, clicked, placed, stone, 100);
        assertEquals(stone, tracker.predictedBlockState(placed, air, air, 110));
        assertEquals(750, tracker.predictedBlockState(placed, 750, air, 110));
        assertEquals(air, tracker.predictedBlockState(clicked, air, air, 110));
        assertEquals(air, tracker.predictedBlockState(placed, air, air, 150));
        tracker.confirm(placed, false);
        assertEquals(air, tracker.predictedBlockState(placed, air, air, 120));

        tracker.trackPlacement(2, clicked, placed, stone, 130);
        tracker.clearPredictionsForDimensionChange();
        assertEquals(air, tracker.predictedBlockState(placed, air, air, 140));
    }

    @Test
    public void completedSurvivalBreakReconcilesBeforeUnrelatedPlacementExpires() {
        final var tracker = new BlockPlacementPredictionTracker();
        final var wall = new BlockPosition(10, 65, 4);
        final var placed = new BlockPosition(2, 64, 1);
        tracker.trackCompletedBreak(1, wall, 0);
        tracker.trackPlacement(2, new BlockPosition(1, 64, 1), placed, 712, 0);
        tracker.requestAcknowledgement(2);
        assertTrue(tracker.shouldSuppressBreakingReassertion(wall, false));
        assertFalse(tracker.resolveBlockUpdate(wall, false));
        assertEquals(-1, tracker.pollAcknowledgement());
        assertTrue(tracker.expire(299_999_999L).resyncPositions().isEmpty());
        assertEquals(List.of(wall), tracker.expire(300_000_000L).resyncPositions());
        assertFalse(tracker.hasPendingBreaking());
        assertEquals(1, tracker.pollAcknowledgement());
        assertTrue(tracker.resolveBlockUpdate(placed, false));
        assertEquals(2, tracker.pollAcknowledgement());
    }

    @Test
    public void confirmedSurvivalBreakNeverReappearsAtItsRollbackDeadline() {
        final var tracker = new BlockPlacementPredictionTracker();
        final var target = new BlockPosition(4, 64, 2);
        tracker.trackCompletedBreak(1, target, 0);
        assertTrue(tracker.resolveBlockUpdate(target, true));
        assertEquals(1, tracker.requestAcknowledgement(1));
        assertTrue(tracker.expire(300_000_000L).resyncPositions().isEmpty());
    }

    @Test
    public void hostConfirmedBreakNeverMasksTheSolidBlockOrHostEffects() {
        final var tracker = new BlockPlacementPredictionTracker(100L);
        final var log = new BlockPosition(1, 64, 1);
        assertFalse(tracker.trackPredictedBreak(257, log, 257));
        assertFalse(tracker.shouldSuppressBreakingReassertion(log, false));
        assertTrue(tracker.pendingBreaksInChunk(0, 0).isEmpty());
        assertFalse(tracker.consumeLocalBreakSound(log, System.nanoTime()));
        assertEquals(257, tracker.requestAcknowledgement(257));
        assertTrue(tracker.expire(Long.MAX_VALUE).resyncPositions().isEmpty());

        // Neither a stale hint nor a standalone Java client opts out of prediction.
        assertTrue(tracker.trackPredictedBreak(258, log, 257));
        assertTrue(tracker.shouldSuppressBreakingReassertion(log, false));
        assertTrue(tracker.trackPredictedBreak(259, log, null));
        assertTrue(tracker.confirm(log, true));
        assertEquals(259, tracker.requestAcknowledgement(259));
    }

    @Test
    public void instantBreakEffectDoesNotCreateAPendingBlockUpdate() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(50);
        final BlockPosition position = new BlockPosition(0, 101, 1);

        tracker.rememberInstantBreakSound(position, 100);

        assertFalse(tracker.isPendingBreaking(position));
        assertTrue(tracker.consumeLocalBreakSound(position, 101));
        assertFalse(tracker.consumeLocalBreakSound(position, 102));
    }

    @Test
    public void dimensionChangeRestartsBlockSequencesAndMatchesBothBreakEchoesOnce() {
        final var tracker = new BlockPlacementPredictionTracker(100L);
        final var position = new BlockPosition(1, 72, -2);
        for (int trip = 0; trip < 2; trip++) {
            assertEquals(100, tracker.requestAcknowledgement(100));
            tracker.trackCompletedBreak(101, position, 10L);
            assertEquals(-1, tracker.requestAcknowledgement(105));
            tracker.clearPredictionsForDimensionChange();
            assertTrue(tracker.expire(200L).resyncPositions().isEmpty());
            assertEquals(-1, tracker.pollAcknowledgement());
            assertFalse(tracker.consumeLocalBreakSound(position, 201L));
            tracker.trackCompletedBreak(1, position, 202L);
            assertEquals(-1, tracker.requestAcknowledgement(1));
            assertTrue(tracker.confirm(position, true));
            assertEquals(1, tracker.pollAcknowledgement());
            assertTrue(tracker.consumeLocalBreakSound(position, 203L));
            assertTrue(tracker.consumeBreakSoundEvent(position, 203L));
            assertFalse(tracker.consumeLocalBreakSound(position, 204L));
            assertFalse(tracker.consumeBreakSoundEvent(position, 204L));
        }
    }

    @Test
    public void localBreakEffectIsMatchedOnceEvenAfterAcknowledgement() {
        final var position = new BlockPosition(1, 61, -2);
        final var other = new BlockPosition(2, 61, -2);
        final var tracker = new BlockPlacementPredictionTracker(200L);
        tracker.trackBreaking(1, position, 0L);
        assertTrue(tracker.confirm(position, true));
        assertEquals(1, tracker.requestAcknowledgement(1));

        assertFalse(tracker.consumeLocalBreakSound(other, 40L));
        assertTrue(tracker.consumeLocalBreakSound(position, 40L));
        assertFalse(tracker.consumeLocalBreakSound(position, 41L));

        tracker.trackBreaking(2, position, 100L);
        assertFalse(tracker.consumeLocalBreakSound(position, 300L));
        tracker.trackBreaking(3, position, 310L);
        tracker.clearPredictionsForDimensionChange();
        assertFalse(tracker.consumeLocalBreakSound(position, 311L));
    }

    @Test
    public void breakingAcknowledgementWaitsForItsAuthoritativeBlockUpdate() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(100L);
        final BlockPosition broken = new BlockPosition(4, 70, 4);

        tracker.trackBreaking(12, broken, 0L);
        assertEquals(11, tracker.requestAcknowledgement(12));
        assertTrue(tracker.hasPendingBreaking());
        assertTrue(tracker.isPendingBreaking(broken));
        assertTrue(tracker.shouldSuppressBreakingReassertion(broken, false));
        assertFalse(tracker.shouldSuppressBreakingReassertion(broken, true));
        assertFalse(tracker.confirm(broken, false));
        assertEquals(-1, tracker.pollAcknowledgement());
        assertTrue(tracker.isPendingBreaking(broken));
        assertTrue(tracker.confirm(broken, true));
        assertFalse(tracker.hasPendingBreaking());
        assertFalse(tracker.isPendingBreaking(broken));
        assertFalse(tracker.shouldSuppressBreakingReassertion(broken, false));
        assertEquals(12, tracker.pollAcknowledgement());
    }

    @Test
    public void placementAndBreakingConfirmOnlyTheirPredictedBlockState() {
        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(100L);
        final BlockPosition placed = new BlockPosition(8, 70, 8);
        final BlockPosition broken = new BlockPosition(9, 70, 8);

        tracker.track(20, new BlockPosition(8, 69, 8), placed, 0L);
        tracker.trackBreaking(21, broken, 1L);

        assertFalse(tracker.confirm(placed, true));
        assertFalse(tracker.confirm(broken, false));
        assertTrue(tracker.confirm(placed, false));
        assertEquals(20, tracker.requestAcknowledgement(21));
        assertTrue(tracker.confirm(broken, true));
        assertEquals(21, tracker.pollAcknowledgement());
    }

    @Test
    public void localCrackingSuppressionUsesFlooredBedrockPosition() {
        final BlockPosition localTarget = new BlockPosition(-5, 72, -10);

        assertTrue(BreakingTracker.isSameBlock(localTarget, new Position3f(-4.5F, 72.9F, -9.5F)));
        assertFalse(BreakingTracker.isSameBlock(localTarget, new Position3f(-3.9F, 72.9F, -9.5F)));
    }

    @Test
    public void sprintReversalsWithinOneTickCancelWithoutDroppingOtherInput() {
        for (boolean starting : new boolean[]{false, true}) {
            final var input = java.util.EnumSet.of(PlayerAuthInputData.Jumping);
            final var edge = starting ? PlayerAuthInputData.StartSprinting : PlayerAuthInputData.StopSprinting;
            ClientPlayerPackets.queueSprintChange(input, starting);
            assertEquals(Set.of(PlayerAuthInputData.Jumping, edge), input);
            ClientPlayerPackets.queueSprintChange(input, !starting);
            assertEquals(Set.of(PlayerAuthInputData.Jumping), input);
            ClientPlayerPackets.queueSprintChange(input, starting);
            assertEquals(Set.of(PlayerAuthInputData.Jumping, edge), input);
        }
    }

    @Test
    public void surfaceStrokeEndsWhenThePlayerLetsGoOrLeavesWater() {
        final var stroke = PlayerFluidInput.decode(new float[]{1, 1, 0, 0, 0, 0, 1});
        final var held = Set.of(InputFlag.FORWARD, InputFlag.SPRINT, InputFlag.JUMP);
        assertTrue(stroke.surfaceStroke(held));
        for (final InputFlag released : held) {
            final var remaining = java.util.EnumSet.copyOf(held);
            remaining.remove(released);
            assertFalse(stroke.surfaceStroke(remaining));
        }
        assertFalse(stroke.surfaceStroke(Set.of(InputFlag.FORWARD, InputFlag.SPRINT, InputFlag.JUMP, InputFlag.SHIFT)));
        assertFalse(stroke.surfaceStroke(Set.of(InputFlag.FORWARD, InputFlag.SPRINT, InputFlag.JUMP, InputFlag.BACKWARD)));
        assertFalse(PlayerFluidInput.decode(new float[]{0, 1, 0, 0, 0, 0, 1}).surfaceStroke(held));
        assertFalse(PlayerFluidInput.decode(new float[]{1, 0, 0, 0, 0, 0, 1}).surfaceStroke(held));
        assertFalse(PlayerFluidInput.decode(new float[]{1, 1, 0, 0, 0, 1, 1}).surfaceStroke(held));
        assertFalse(PlayerFluidInput.decode(new float[]{1, 1, 0, 0, 0}).surfaceStroke(held));
    }

    @Test
    public void consumptionSpeedIsOptionalInTheMovementSnapshot() {
        assertEquals(1F, PlayerFluidInput.decode(new float[7]).useSpeed());
        assertEquals(0.2F, PlayerFluidInput.decode(new float[]{0, 0, 0, 0, 0, 0, 0, 0.2F}).useSpeed());
    }

    @Test
    public void onlyEndTheConfirmedBreakOnceAndNeverAfterStartingAnother() {
        final var tracker = new BlockPlacementPredictionTracker(100L);
        final var target = new BlockPosition(3, 80, 7);
        final var other = new BlockPosition(4, 80, 7);
        tracker.awaitBreakEnd(target, 10L);
        assertFalse(tracker.consumeBreakEnd(other, 15L));
        assertTrue(tracker.consumeBreakEnd(target, 20L));
        assertFalse(tracker.consumeBreakEnd(target, 21L));

        tracker.awaitBreakEnd(target, 30L);
        tracker.cancelBreakEnd();
        assertFalse(tracker.consumeBreakEnd(target, 35L));
        tracker.awaitBreakEnd(target, 40L);
        tracker.clearPredictionsForDimensionChange();
        assertFalse(tracker.consumeBreakEnd(target, 45L));
        tracker.awaitBreakEnd(target, 50L);
        assertFalse(tracker.consumeBreakEnd(target, 150L));
    }

    @Test
    public void repeatedMiningSwingsDoNotBecomeBedrockAttackAnimations() {
        assertEquals(new ClientPlayerPackets.SwingHandling(false, false, false),
            ClientPlayerPackets.swingHandling(false, false, true, true));
        assertEquals(new ClientPlayerPackets.SwingHandling(true, false, true),
            ClientPlayerPackets.swingHandling(false, false, true, false));
        assertEquals(new ClientPlayerPackets.SwingHandling(false, false, false),
            ClientPlayerPackets.swingHandling(true, false, true));
        assertEquals(new ClientPlayerPackets.SwingHandling(false, true, false),
            ClientPlayerPackets.swingHandling(true, false, false));
        assertEquals(new ClientPlayerPackets.SwingHandling(false, false, false),
            ClientPlayerPackets.swingHandling(false, true, true));
        assertEquals(new ClientPlayerPackets.SwingHandling(false, false, false),
            ClientPlayerPackets.swingHandling(false, true, false));
        assertEquals(new ClientPlayerPackets.SwingHandling(true, false, true),
            ClientPlayerPackets.swingHandling(false, false, true));
    }

    @Test
    public void boatRotationUsesBedrockQuarterTurnOffset() {
        final Position2f rotation = ClientPlayerEntity.bedrockBoatRotation(100F, 12F);
        assertEquals(12F, rotation.x());
        assertEquals(-170F, rotation.y());
        final Entity boat = new Entity(null, 12, 34, "minecraft:boat", 56, null, null);
        assertEquals(100F, boat.javaYaw(rotation.y()));
        assertEquals(0.375F, boat.eyeOffset());
    }

    @Test
    public void boatControllerIsFirstEvenIfThePassengerArrivesFirst() {
        final Entity boat = new Entity(null, 12, 34, "minecraft:chest_boat", 56, null, null);
        boat.addPassenger(10, false);
        assertFalse(boat.isControlledBy(10));
        boat.addPassenger(20, true);
        assertEquals(List.of(20L, 10L), boat.passengers());
        assertTrue(boat.isControlledBy(20));
        boat.removePassenger(20);
        assertFalse(boat.isControlledBy(20));
        assertFalse(boat.isControlledBy(10));
    }

    @Test
    public void boatPlacementKeepsTheFluidSurfaceHitForItsUseSequence() {
        final double[] hit = {17, -20_000_001, 63, 20_000_001, 1, 0.25, 0.875, 0.5, 0};
        final FluidItemHit placement = FluidItemHit.forSequence(hit, 17);
        assertEquals(new BlockPosition(-20_000_001, 63, 20_000_001), placement.position());
        assertEquals(1, placement.direction().verticalId());
        assertEquals(new Position3f(0.25F, 0.875F, 0.5F), placement.click());
        assertFalse(placement.pickup());
        assertNull(FluidItemHit.forSequence(hit, 18));
    }

    @Test
    public void emptyBucketTargetsTheSourceAndWaitsForTheHost() {
        final double[] hit = {18, 140, 240, 98, 1, 0.5, 0.875, 0.5, 1};
        final FluidItemHit pickup = FluidItemHit.forSequence(hit, 18);
        assertTrue(pickup.pickup());
        assertNull(FluidItemHit.forSequence(hit, 19));
        assertNull(FluidItemHit.forSequence(new double[0], 18));
        final var tracker = new BlockPlacementPredictionTracker();
        tracker.trackFluidChange(18, pickup.position(), System.nanoTime());
        assertEquals(17, tracker.requestAcknowledgement(18));
        assertFalse(tracker.resolveBlockUpdate(new BlockPosition(141, 240, 98), false));
        assertTrue(tracker.resolveBlockUpdate(new BlockPosition(140, 240, 98), true));
        assertEquals(18, tracker.pollAcknowledgement());
    }

    @Test
    public void hostObsidianReleasesThePourWithoutWaitingForAnotherClick() {
        final var tracker = new BlockPlacementPredictionTracker();
        final var target = new BlockPosition(140, 240, 98);
        tracker.trackFluidChange(21, target, System.nanoTime());
        assertEquals(20, tracker.requestAcknowledgement(21));
        assertFalse(tracker.resolveBlockUpdate(new BlockPosition(140, 240, 97), false));
        assertTrue(tracker.resolveBlockUpdate(target, false));
        assertEquals(21, tracker.pollAcknowledgement());
        assertFalse(tracker.resolveBlockUpdate(target, false));
    }

    @Test
    public void deniedBucketUseRollsBackOnlyThePredictedSource() {
        final var tracker = new BlockPlacementPredictionTracker(100L);
        final var source = new BlockPosition(140, 240, 98);
        tracker.trackFluidChange(1, source, 10L);
        assertEquals(-1, tracker.requestAcknowledgement(1));
        assertTrue(tracker.expire(109L).resyncPositions().isEmpty());
        assertEquals(List.of(source), tracker.expire(110L).resyncPositions());
        assertEquals(1, tracker.pollAcknowledgement());
    }

    @Test
    public void dragonPartIdsAreReservedOnlyForAttacksAndExpireWithTheParent() {
        final var entities = new EntityTracker(null);
        final var dragon = entities.addEntity(70, 81, "minecraft:ender_dragon", EntityTypes26_4.ENDER_DRAGON);
        final var pig = entities.addEntity(71, 82, "minecraft:pig", EntityTypes26_4.PIG);
        assertEquals(dragon.javaId() + 9, pig.javaId());
        assertSame(dragon, entities.getAttackTarget(dragon.javaId()));
        for (int part = 1; part <= 8; part++) {
            assertSame(dragon, entities.getAttackTarget(dragon.javaId() + part));
            assertNull(entities.getEntityByJid(dragon.javaId() + part));
        }
        entities.removeEntity(dragon);
        for (int part = 0; part <= 8; part++) {
            assertNull(entities.getAttackTarget(dragon.javaId() + part));
        }
        assertSame(pig, entities.getAttackTarget(pig.javaId()));
    }

    @Test
    public void crystalClearsOnlyTheBedrockIdleTarget() {
        assertNull(EntityMetadataRewriter.crystalBeamTarget(new BlockPosition(0, 0, 0)));
        for (BlockPosition target : List.of(new BlockPosition(0, 128, 0), new BlockPosition(-1, 0, 0), new BlockPosition(0, 0, 8))) {
            assertEquals(target, EntityMetadataRewriter.crystalBeamTarget(target));
        }
    }

    private static StructuredItem potion(final int bottle, final int effect) {
        final var component = StructuredData.of(StructuredDataKey.POTION_CONTENTS1_21_2,
            new PotionContents(effect, null, new PotionEffect[0]), 1);
        return new StructuredItem(bottle, 1, new StructuredDataContainer(new StructuredData<?>[]{component}));
    }

    @Test
    public void creativePotionMatchesIndependentlyDecodedEffectsInsteadOfFirstBottle() {
        final var catalog = new CreativeContentStorage(null);
        catalog.add(101, new BedrockItem(10, (short) 0, (byte) 1), potion(100, 0));
        catalog.add(102, new BedrockItem(10, (short) 21, (byte) 1), potion(100, 24));
        catalog.add(103, new BedrockItem(11, (short) 21, (byte) 1), potion(101, 24));
        assertEquals(102, catalog.find(potion(100, 24)).networkId());
        assertEquals(21, catalog.find(potion(100, 24)).bedrockItem().data());
        assertEquals(103, catalog.find(potion(101, 24)).networkId());
        assertEquals(101, catalog.find(potion(100, 0)).networkId());
        assertNull(catalog.find(potion(100, 36)));
        assertNull(catalog.find(new StructuredItem(100, 1)));
    }

    @Test
    public void creativeEnchantedBooksKeepTheChosenEnchantment() {
        final var catalog = new CreativeContentStorage(null);
        catalog.add(201, new BedrockItem(10), book(StructuredDataKey.ENCHANTMENTS1_21_5, 0, 1));
        catalog.add(202, new BedrockItem(10), book(StructuredDataKey.ENCHANTMENTS1_21_5, 8, 5));
        // Java's creative menu stores book enchantments, the translated catalog applies them
        assertEquals(202, catalog.find(book(StructuredDataKey.STORED_ENCHANTMENTS1_21_5, 8, 5)).networkId());
        assertEquals(202, catalog.find(book(StructuredDataKey.ENCHANTMENTS1_21_5, 8, 5)).networkId());
        assertEquals(201, catalog.find(book(StructuredDataKey.STORED_ENCHANTMENTS1_21_5, 0, 1)).networkId());
        assertNull(catalog.find(book(StructuredDataKey.STORED_ENCHANTMENTS1_21_5, 8, 4)));
    }

    private static Item book(final StructuredDataKey<Enchantments> key, final int enchantment, final int level) {
        final Enchantments enchantments = new Enchantments(true);
        enchantments.add(enchantment, level);
        final var component = StructuredData.of(key, enchantments, 1);
        return new StructuredItem(100, 1, new StructuredDataContainer(new StructuredData<?>[]{component}));
    }

    @Test
    public void anvilAppliesBooksAndRenames() {
        final var pickaxe = new BedrockItem(20);
        final var efficiency = enchantedBedrockItem(10, 15, 5);
        final var result = AnvilCombine.combine(pickaxe, "minecraft:netherite_pickaxe", efficiency, "minecraft:enchanted_book", "");
        assertEquals(15, ((NumberTag) enchantment(result).get("id")).asInt());
        assertEquals(5, ((NumberTag) enchantment(result).get("lvl")).asInt());
        // Efficiency does not go on a sword, and an untouched item has no result
        assertTrue(AnvilCombine.combine(pickaxe, "minecraft:netherite_sword", efficiency, "minecraft:enchanted_book", null).isEmpty());
        assertTrue(AnvilCombine.combine(pickaxe, "minecraft:netherite_pickaxe", BedrockItem.empty(), null, "").isEmpty());

        final var named = AnvilCombine.combine(pickaxe, "minecraft:netherite_pickaxe", BedrockItem.empty(), null, "Digger");
        assertEquals("Digger", ((CompoundTag) named.tag().get("display")).getString("Name", ""));
        final var cleared = AnvilCombine.combine(named, "minecraft:netherite_pickaxe", BedrockItem.empty(), null, "");
        assertTrue(cleared.tag() == null || !cleared.tag().contains("display"));
        assertNull(pickaxe.tag());
    }

    @Test
    public void enchantOffersReadEveryEnchantmentList() {
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 2);
            // 30 levels with one enchantment while held and one on the item itself
            buffer.writeByte(30);
            buffer.writeIntLE(16);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 0);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 9);
            buffer.writeByte(4);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 1);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 17);
            buffer.writeByte(3);
            BedrockTypes.STRING.write(buffer, "elder scrolls");
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 3001);
            // An offer the item is too weak for
            buffer.writeByte(0);
            buffer.writeIntLE(0);
            for (int i = 0; i < 3; i++) {
                BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 0);
            }
            BedrockTypes.STRING.write(buffer, "");
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 0);

            final EnchantOption[] options = BedrockTypes.ENCHANT_OPTION_ARRAY.read(buffer);
            assertEquals(0, buffer.readableBytes());
            assertEquals(2, options.length);
            assertEquals(new EnchantOption(30, 16, List.of(new EnchantOption.Enchant(9, 4), new EnchantOption.Enchant(17, 3)), "elder scrolls", 3001), options[0]);
            assertEquals(0, options[1].cost());

            BedrockTypes.ENCHANT_OPTION_ARRAY.write(buffer, options);
            assertArrayEquals(options, BedrockTypes.ENCHANT_OPTION_ARRAY.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void enchantingKeepsTheItemAndUsesThePlayerUiSlots() {
        final var offer = new EnchantOption(10, 16, List.of(new EnchantOption.Enchant(9, 4), new EnchantOption.Enchant(17, 3)), "", 3001);
        final var sword = new BedrockItem(20);
        sword.setTag(new CompoundTag());
        sword.tag().putInt("Damage", 7);
        final var enchanted = EnchantingContainer.enchanted(sword, 20, offer);
        assertEquals(20, enchanted.identifier());
        assertEquals(7, enchanted.tag().getInt("Damage"));
        assertEquals(2, ((ListTag<?>) enchanted.tag().get("ench")).size());
        assertEquals(9, ((NumberTag) enchantment(enchanted).get("id")).asInt());
        assertEquals(4, ((NumberTag) enchantment(enchanted).get("lvl")).asInt());
        assertFalse(sword.tag().contains("ench"));

        // A single book turns into another item
        final var books = new BedrockItem(30);
        books.setAmount(5);
        final var book = EnchantingContainer.enchanted(books, 31, offer);
        assertEquals(31, book.identifier());
        assertEquals(1, book.amount());

        final var table = new EnchantingContainer(null, (byte) 7, null, null);
        assertEquals(ContainerEnumName.EnchantingInputContainer, table.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.EnchantingMaterialContainer, table.getFullContainerName(1).name());
        for (int slot = 0; slot < 2; slot++) {
            assertEquals(14 + slot, table.stackRequestSlot(slot));
            assertEquals(slot, table.stackResponseSlot(table.stackRequestSlot(slot)));
        }
    }

    private static BedrockItem enchantedBedrockItem(final int id, final int enchantment, final int level) {
        final var entry = new CompoundTag();
        entry.putShort("id", (short) enchantment);
        entry.putShort("lvl", (short) level);
        final var list = new ListTag<>(CompoundTag.class);
        list.add(entry);
        final var tag = new CompoundTag();
        tag.put("ench", list);
        final var item = new BedrockItem(id);
        item.setTag(tag);
        return item;
    }

    private static CompoundTag enchantment(final BedrockItem item) {
        return (CompoundTag) ((ListTag<?>) item.tag().get("ench")).get(0);
    }

    @Test
    public void creativeEchoNeverStripsEnchantedGear() {
        final Item sharp = book(StructuredDataKey.ENCHANTMENTS1_21_5, 8, 5);
        assertTrue(CreativeContentStorage.isEnchantedEcho(sharp, book(StructuredDataKey.ENCHANTMENTS1_21_5, 8, 5)));
        assertFalse(CreativeContentStorage.isEnchantedEcho(sharp, book(StructuredDataKey.ENCHANTMENTS1_21_5, 8, 4)));
        assertFalse(CreativeContentStorage.isEnchantedEcho(sharp, new StructuredItem(100, 1)));
        final var undamaged = new StructuredItem(100, 1, new StructuredDataContainer(new StructuredData<?>[]{
            StructuredData.of(StructuredDataKey.ENCHANTMENTS1_21_5, sharp.dataContainer().get(StructuredDataKey.ENCHANTMENTS1_21_5), 1),
            StructuredData.of(StructuredDataKey.DAMAGE, 0, 2)}));
        assertTrue(CreativeContentStorage.isEnchantedEcho(undamaged, sharp));
        assertFalse(CreativeContentStorage.isEnchantedEcho(new StructuredItem(100, 1), new StructuredItem(100, 1)));
    }

    private static Item visible(final int amount, final StructuredData<?>... components) {
        return new StructuredItem(100, amount, new StructuredDataContainer(components));
    }

    @Test
    public void creativeMovesRecogniseTheItemWhichJavaSendsBack() {
        // Java leaves out zero damage and encodes the same name differently
        final var plainName = new com.viaversion.nbt.tag.StringTag("Excalibur");
        final var styledName = new com.viaversion.nbt.tag.CompoundTag();
        styledName.putString("text", "Excalibur");
        assertTrue(CreativeContentStorage.isSameItem(
            visible(1, StructuredData.of(StructuredDataKey.DAMAGE, 0, 1), StructuredData.of(StructuredDataKey.CUSTOM_NAME, plainName, 2)),
            visible(1, StructuredData.of(StructuredDataKey.CUSTOM_NAME, styledName, 2))));
        assertFalse(CreativeContentStorage.isSameItem(
            visible(1, StructuredData.of(StructuredDataKey.CUSTOM_NAME, plainName, 2)), visible(1)));
        assertTrue(CreativeContentStorage.isSameItem(
            visible(1, StructuredData.of(StructuredDataKey.DAMAGE, 500, 1)), visible(1, StructuredData.of(StructuredDataKey.DAMAGE, 500, 1))));
        assertFalse(CreativeContentStorage.isSameItem(
            visible(1, StructuredData.of(StructuredDataKey.DAMAGE, 500, 1)), visible(1)));
        assertTrue(CreativeContentStorage.isSameItem(visible(10), visible(4)));
        assertFalse(CreativeContentStorage.isSameItem(visible(1), new StructuredItem(101, 1)));
        assertFalse(CreativeContentStorage.isSameItem(StructuredItem.empty(), StructuredItem.empty()));
    }

    @Test
    public void creativeMovesKeepTheRealItemUntilItIsPlacedOrReplaced() {
        final var inventory = new InventoryTracker(null).getInventoryContainer();
        final var moves = new CreativeMoveTracker();
        final var slot = new CreativeMoveTracker.Slot(inventory, 3);
        final var tag = new com.viaversion.nbt.tag.CompoundTag();
        tag.putInt("Damage", 5);
        inventory.setPredictedItem(3, new BedrockItem(1, (short) 0, (byte) 10, tag));

        moves.hold(slot, 4); // Java took six of ten
        assertEquals(6, moves.held().get(0).available());
        inventory.getItem(3).setAmount(7);
        assertEquals(3, moves.held().get(0).available());
        inventory.getItem(3).setAmount(4);
        moves.prune();
        assertTrue(moves.held().isEmpty());

        moves.hold(slot, 0);
        moves.hold(slot, 0);
        assertEquals(1, moves.held().size());
        inventory.setPredictedItem(3, new BedrockItem(1, (short) 0, (byte) 4)); // The server put something else there
        assertFalse(moves.isHeld(slot));
        moves.prune();
        assertTrue(moves.held().isEmpty());

        moves.hold(slot, 0);
        moves.release(new CreativeMoveTracker.Slot(inventory, 3));
        assertTrue(moves.held().isEmpty());
    }

    @Test
    public void slotChangesOfOneJavaTickAreAppliedTogether() {
        final var moves = new CreativeMoveTracker();
        moves.queue(new CreativeMoveTracker.Change(null, visible(1)));
        moves.queue(new CreativeMoveTracker.Change(null, visible(2)));
        assertEquals(2, moves.takeChanges().size());
        assertTrue(moves.takeChanges().isEmpty());
    }

    @Test
    public void portalFillConfirmsOneRecentClickOnAnEmptyFrameOnly() {
        final var empty = BlockState.fromString("minecraft:end_portal_frame[end_portal_eye_bit=0,minecraft:cardinal_direction=west]");
        assertTrue(BlockStateRewriter.isEmptyPortalFrame(empty));
        assertFalse(BlockStateRewriter.isEmptyPortalFrame(empty.withProperty("end_portal_eye_bit", "1")));
        assertFalse(BlockStateRewriter.isEmptyPortalFrame(empty.withIdentifier("stone")));
        assertFalse(BlockStateRewriter.isEmptyPortalFrame(null));
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var frame = new BlockPosition(-8, -30, 1);
        tracker.rememberPortalEye(frame, 0);
        assertFalse(tracker.consumePortalEye(new BlockPosition(-7, -30, 1), 1));
        assertTrue(tracker.consumePortalEye(frame, 2));
        assertFalse(tracker.consumePortalEye(frame, 3));
        tracker.rememberPortalEye(frame, 4);
        assertFalse(tracker.consumePortalEye(frame, 104));
        tracker.rememberPortalEye(frame, 105);
        tracker.clearPredictionsForDimensionChange();
        assertFalse(tracker.consumePortalEye(frame, 106));
    }

    @Test
    public void predictedBreakHasOneEchoPerPacketChannelInEitherOrder() {
        final var tracker = new BlockPlacementPredictionTracker(100);
        final var frame = new BlockPosition(-8, 64, 3);
        tracker.rememberInstantBreakSound(frame, 0);
        assertTrue(tracker.consumeBreakSoundEvent(frame, 1));
        assertFalse(tracker.consumeBreakSoundEvent(frame, 2));
        assertTrue(tracker.consumeLocalBreakSound(frame, 3));
        tracker.trackBreaking(5, frame, 4);
        assertTrue(tracker.consumeLocalBreakSound(frame, 5));
        assertTrue(tracker.consumeBreakSoundEvent(frame, 6));
        tracker.rememberInstantBreakSound(frame, 7);
        tracker.clearPredictionsForDimensionChange();
        assertFalse(tracker.consumeBreakSoundEvent(frame, 8));
        assertFalse(tracker.consumeLocalBreakSound(frame, 8));
    }

    @Test
    public void mountTransferIgnoresLateUnlinkAndDespawningClearsTheRider() {
        final var entities = new EntityTracker(null);
        final var rider = entities.addEntity(new Entity(null, 71, 82, "minecraft:pig", 9, null, null));
        final var first = entities.addEntity(new Entity(null, 1, 101, "minecraft:boat", 11, null, null));
        final var second = entities.addEntity(new Entity(null, 2, 102, "minecraft:chest_boat", 12, null, null));

        assertNull(entities.linkPassenger(first, rider, false));
        assertEquals(first.runtimeId(), rider.mountEntityRuntimeId());
        assertFalse(first.isControlledBy(rider.uniqueId()));
        entities.linkPassenger(first, rider, true);
        assertTrue(first.isControlledBy(rider.uniqueId()));

        assertSame(first, entities.linkPassenger(second, rider, true));
        assertTrue(first.passengers().isEmpty());
        entities.unlinkPassenger(first, rider.uniqueId());
        assertEquals(second.runtimeId(), rider.mountEntityRuntimeId());
        assertTrue(second.isControlledBy(rider.uniqueId()));
        entities.removeEntity(second);
        assertEquals(-1L, rider.mountEntityRuntimeId());
    }

    @Test
    public void bedColourRewritePreservesStateProperties() {
        final BlockState whiteBed = new BlockState("white_bed", Map.of(
            "facing", "west",
            "occupied", "true",
            "part", "head"
        ));

        final BlockState blueBed = BedBlockEntityRewriter.coloredBedState(whiteBed, DyeColor.BLUE);
        assertEquals("blue_bed", blueBed.identifier());
        assertEquals(whiteBed.properties(), blueBed.properties());
    }

    @Test
    public void levelEventPositionsFloorNegativeCoordinates() {
        final BlockPosition position = WorldEffectPackets.levelEventBlockPosition(new Position3f(-4.5F, 72.5F, -9.5F));
        assertEquals(-5, position.x());
        assertEquals(72, position.y());
        assertEquals(-10, position.z());
    }

    @Test
    public void dyedParticleStatesShareTheirBlockFamily() {
        assertEquals("wool", WorldEffectPackets.particleBlockFamily("light_blue_wool"));
        assertEquals("wool", WorldEffectPackets.particleBlockFamily("cyan_wool"));
        assertEquals("stone", WorldEffectPackets.particleBlockFamily("stone"));

        final BlockState lightBlue = new BlockState("light_blue_wool", Map.of());
        final BlockState cyan = new BlockState("cyan_wool", Map.of());
        assertEquals(true, WorldEffectPackets.sameParticleBlockFamily(lightBlue, cyan));
        assertEquals(false, WorldEffectPackets.sameParticleBlockFamily(lightBlue, new BlockState("cyan_concrete", Map.of())));
    }

    @Test
    public void shulkerFacingUsesBedrockBlockEntityDirection() {
        final BlockState base = new BlockState("light_blue_shulker_box", Map.of("facing", "down"));
        assertEquals("up", ShulkerBoxBlockEntityRewriter.orientedState(base, 1).properties().get("facing"));
        assertEquals("north", ShulkerBoxBlockEntityRewriter.orientedState(base, 2).properties().get("facing"));
        assertEquals("east", ShulkerBoxBlockEntityRewriter.orientedState(base, 5).properties().get("facing"));
        assertEquals("up", ShulkerBoxBlockEntityRewriter.orientedState(base, 99).properties().get("facing"));
    }

    @Test
    public void offhandUsesDistinctStackRequestSlot() {
        final OffhandContainer offhand = new OffhandContainer(null);
        assertEquals(45, offhand.javaSlot(0));
        assertEquals(1, offhand.stackRequestSlot(0));
        assertEquals(0, offhand.stackResponseSlot(1));
    }

    @Test
    public void creativeFailureKeepsAnIndependentCursorRollbackItem() {
        final StructuredItem cursor = new StructuredItem(123, 4);
        final InventoryRequestTracker.PendingRequest pending = new InventoryRequestTracker.PendingRequest(
            Map.of(), List.of(), true, cursor
        );

        cursor.setAmount(1);
        assertEquals(4, pending.javaCursorOnFailure().amount());
    }

    @Test
    public void creativeFailureUsesAnAtomicFullContentCursorRollback() {
        assertEquals(ClientboundPackets26_4.CONTAINER_SET_CONTENT, PacketFactory.javaCreativeCursorRollbackPacketType());
    }

    @Test
    public void creativeFailureResyncDoesNotQueueAFullCursorErasingRefresh() {
        final InventoryTracker tracker = new InventoryTracker(null);

        tracker.schedulePlayerInventoryResync(false);

        assertFalse(tracker.isJavaInventoryRefreshPending());
        tracker.schedulePlayerInventoryResync(true);
        assertTrue(tracker.isJavaInventoryRefreshPending());
    }

    @Test
    public void dimensionChangeFinishesPendingContainerCloseWithoutSendingItAgain() {
        final InventoryTracker tracker = new InventoryTracker(null);
        final Container closing = new SlotChangeCountingContainer();
        tracker.setCurrentContainer(closing);
        tracker.markPendingClose(closing);
        assertTrue(tracker.isContainerOpen());
        assertNull(tracker.getCurrentContainer());
        assertSame(closing, tracker.getPendingCloseContainer());

        tracker.setCurrentContainerClosed(true);

        assertFalse(tracker.isContainerOpen());
        assertNull(tracker.getPendingCloseContainer());
        final Container next = new SlotChangeCountingContainer();
        tracker.setCurrentContainer(next);
        assertSame(next, tracker.getCurrentContainer());
    }

    @Test
    public void creativePlayerTransactionsPreserveTheJavaOwnedCursor() {
        assertTrue(InventoryPackets.shouldPreserveCreativeCursor(GameMode.CREATIVE, true));
        assertFalse(InventoryPackets.shouldPreserveCreativeCursor(GameMode.SURVIVAL, true));
        assertFalse(InventoryPackets.shouldPreserveCreativeCursor(GameMode.CREATIVE, false));
    }

    @Test
    public void creativeHudRefreshCannotEraseARejectedOffhandCursor() {
        assertTrue(InventoryPackets.shouldSuppressCreativeHudFullRefresh(GameMode.CREATIVE, true, false));
        assertFalse(InventoryPackets.shouldSuppressCreativeHudFullRefresh(GameMode.SURVIVAL, true, false));
        assertFalse(InventoryPackets.shouldSuppressCreativeHudFullRefresh(GameMode.CREATIVE, false, false));
        assertFalse(InventoryPackets.shouldSuppressCreativeHudFullRefresh(GameMode.CREATIVE, true, true));
    }

    @Test
    public void localBlockPlacementSoundEchoIsSuppressedWithoutMutingOtherPlayers() {
        assertTrue(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound("place", 42L, 42L));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound("place", 43L, 42L));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound("step", 42L, 42L));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound("place", 0L, 0L));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound("place", -1L, 42L));

        final BlockPlacementPredictionTracker tracker = new BlockPlacementPredictionTracker(100L);
        final BlockPosition clicked = new BlockPosition(4, 63, 7);
        final BlockPosition placed = new BlockPosition(4, 64, 7);
        tracker.track(1, clicked, placed, 0L);
        assertTrue(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", -1L, 42L, clicked, tracker, 1L
        ));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", -1L, 42L, placed, tracker, 2L
        ));

        tracker.track(2, clicked, placed, 3L);
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", 0L, 42L, new BlockPosition(5, 63, 7), tracker, 4L
        ));
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", 43L, 42L, placed, tracker, 5L
        ));
        assertTrue(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", 0L, 42L, placed, tracker, 6L
        ));

        tracker.track(3, clicked, placed, 7L);
        assertFalse(WorldEffectPackets.shouldSuppressLocalBlockPlaceSound(
            "place", 0L, 42L, placed, tracker, 107L
        ));
    }

    @Test
    public void historicalMovementCorrectionPreservesLaterJumpDisplacement() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(100, new Position3f(0F, 64F, 0F), Position3f.ZERO, true, false, false, 20);
        tracker.record(101, new Position3f(0F, 64.42F, 0F), Position3f.ZERO, false, false, false, 20);
        tracker.record(102, new Position3f(0F, 65F, 0F), Position3f.ZERO, false, false, false, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            100, new Position3f(-0.1F, 64F, 0F), Position3f.ZERO, true,
            102, new Position3f(0F, 65F, 0F), false, false, false, false
        );

        assertTrue(correction.replayed());
        assertEquals(new Position3f(-0.1F, 65F, 0F), correction.position());
        assertFalse(correction.onGround());
    }

    @Test
    public void currentMovementCorrectionUsesAuthoritativeCollisionState() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(200, new Position3f(3F, 70F, 4F), Position3f.ZERO, false, false, false, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            200, new Position3f(3F, 69.9F, 4F), Position3f.ZERO, true,
            200, new Position3f(3F, 70F, 4F), false, false, false, false
        );

        assertEquals(new Position3f(3F, 69.9F, 4F), correction.position());
        assertTrue(correction.onGround());
    }

    @Test
    public void delayedCorrectionCannotReplayAcrossAnAbsolutePositionSync() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(590, new Position3f(0F, 64F, 1F), Position3f.ZERO, true, false, false, 20);
        assertTrue(tracker.acceptsCorrection(590, 591, 20));

        tracker.reset(591);

        assertFalse(tracker.acceptsCorrection(590, 592, 20));
        assertFalse(tracker.acceptsCorrection(591, 592, 20));
        assertTrue(tracker.acceptsCorrection(592, 592, 20));
        assertFalse(tracker.acceptsCorrection(593, 592, 20));
    }

    @Test
    public void repeatedWallCorrectionsDoNotPushTheCurrentPredictionBackAgain() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(300, new Position3f(0.98F, 64F, 0F), Position3f.ZERO, true, true, false, 20);
        tracker.record(301, new Position3f(0.98F, 64F, 0F), Position3f.ZERO, true, true, false, 20);

        final MovementPredictionTracker.Correction firstCorrection = tracker.replay(
            300, new Position3f(0.7F, 64F, 0F), Position3f.ZERO, true,
            302, new Position3f(0.98F, 64F, 0F), true, true, false, false
        );
        assertEquals(new Position3f(0.7F, 64F, 0F), firstCorrection.position());

        // Java has already walked back up to the wall before the next historical
        // correction arrives. It must settle to the server point, not apply the old
        // offset to 0.98 and get shoved farther backwards.
        final MovementPredictionTracker.Correction secondCorrection = tracker.replay(
            301, new Position3f(0.7F, 64F, 0F), Position3f.ZERO, true,
            303, new Position3f(0.98F, 64F, 0F), true, true, false, false
        );
        assertEquals(new Position3f(0.7F, 64F, 0F), secondCorrection.position());
    }

    @Test
    public void doorUsesLowerFacingAndOpenStateAndUpperHinge() {
        final var lower = BlockState.fromString(
            "oak_door[facing=east,half=lower,hinge=left,open=true,powered=false]");
        final var upper = BlockState.fromString(
            "oak_door[facing=north,half=upper,hinge=right,open=false,powered=false]");
        final var rejoined = lower.withProperty("hinge", "right");

        assertEquals(rejoined, BlockStateRewriter.pairDoorHalves(lower, upper));
        assertEquals(rejoined.withProperty("half", "upper"), BlockStateRewriter.pairDoorHalves(upper, lower));
        assertEquals(upper, BlockStateRewriter.pairDoorHalves(upper, lower.withIdentifier("iron_door")));
        assertEquals(upper, BlockStateRewriter.pairDoorHalves(upper, null));
        assertEquals(upper, BlockStateRewriter.pairDoorHalves(upper, upper));
    }

    @Test
    public void walkingIntoADoorEdgeStopsTheRejectedAxisWithoutRewindingTheSlide() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f step = new Position3f(0.05F, 0F, 0.04F);
        tracker.record(606, new Position3f(0.85F, 64F, 0.4F), step, true, false, false, 20);

        final var correction = tracker.replay(
            606, new Position3f(0.8F, 64F, 0.4F), new Position3f(0F, -0.0784F, 0.03F), true,
            607, new Position3f(0.9F, 64F, 0.44F), true, false, false, false
        );

        assertEquals(new Position3f(0.8F, 64F, 0.44F), correction.position());
        assertTrue(correction.stopX());
        assertFalse(correction.stopZ());
    }

    @Test
    public void olderGroundCorrectionKeepsANewerJumpOrUphillStep() {
        for (boolean onGround : new boolean[]{false, true}) {
            final MovementPredictionTracker tracker = new MovementPredictionTracker();
            tracker.record(10, new Position3f(0F, 64F, 0F), Position3f.ZERO, true, false, false, 20);
            final var raised = new Position3f(0.2F, onGround ? 64.5F : 64.42F, 0F);
            tracker.record(11, raised, new Position3f(0.2F, 0.42F, 0F), onGround, false, false, 20);

            final var correction = tracker.replay(10, new Position3f(0F, 63.9F, 0F), Position3f.ZERO, true,
                11, raised, onGround, false, false, false);

            assertEquals(raised, correction.position());
            assertTrue(correction.preserveVertical());
            assertFalse(correction.changesClientMovement(raised, onGround));
        }
    }

    @Test
    public void horizontalJumpAdjustmentPreservesTheNextClientTick() {
        final Position3f current = new Position3f(102.3598F, -56.96F, 124.5977F);
        final Position3f target = new Position3f(102.3954F, -56.95999F, 124.5950F);
        final var correction = new MovementPredictionTracker.Correction(target, false, true, false, false, false);
        assertTrue(correction.isMinorHorizontalAdjustment(current, false));
        assertFalse(correction.isMinorHorizontalAdjustment(current, true));
        assertFalse(correction.isMinorHorizontalAdjustment(current.add(0F, 0.01F, 0F), false));
        assertFalse(correction.isMinorHorizontalAdjustment(current.add(1F, 0F, 0F), false));
        assertFalse(new MovementPredictionTracker.Correction(target, false, false, false, false, false)
            .isMinorHorizontalAdjustment(current, false));
        assertFalse(new MovementPredictionTracker.Correction(target, false, true, true, false, false)
            .isMinorHorizontalAdjustment(current, false));
        assertFalse(new MovementPredictionTracker.Correction(target, false, true, false, true, false)
            .isMinorHorizontalAdjustment(current, false));
    }

    @Test
    public void earlierLedgeCollisionReplaysTravelAfterClimbingOntoSolidGround() {
        for (boolean water : new boolean[]{false, true}) {
            final MovementPredictionTracker tracker = new MovementPredictionTracker();
            final Position3f contact = new Position3f(1F, 64F, 2F);
            final Position3f landed = new Position3f(1.75F, 65F, 2F);
            tracker.record(20, contact, Position3f.ZERO, !water, true, water, 20);
            tracker.record(21, landed, landed.subtract(contact), true, false, false, 20);
            final var result = tracker.replay(20, new Position3f(0.95F, 64F, 2F), Position3f.ZERO,
                !water, 21, landed, true, false, false, false);
            assertEquals(1.70F, result.position().x(), 0.0001F);
            assertEquals(65F, result.position().y());
            assertFalse(result.stopX());
        }
    }

    @Test
    public void wallCorrectionPreservesMovementAlongTheSurface() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(350, new Position3f(0.98F, 64F, 0F), Position3f.ZERO, true, true, false, 20);
        tracker.record(351, new Position3f(0.98F, 64F, 0.2F), Position3f.ZERO, true, true, false, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            350, new Position3f(0.7F, 64F, 0F), Position3f.ZERO, true,
            352, new Position3f(0.98F, 64F, 0.4F), true, true, false, false
        );

        assertEquals(new Position3f(0.7F, 64F, 0.4F), correction.position());
        assertTrue(correction.replayed());

        // A later zero-delta correction still remembers that X was the rejected
        // axis, without freezing the continued Z movement along the wall.
        final MovementPredictionTracker.Correction repeatedCorrection = tracker.replay(
            351, new Position3f(0.7F, 64F, 0.2F), Position3f.ZERO, true,
            353, new Position3f(0.98F, 64F, 0.6F), true, true, false, false
        );
        assertEquals(new Position3f(0.7F, 64F, 0.6F), repeatedCorrection.position());
        assertTrue(repeatedCorrection.replayed());
    }

    @Test
    public void delayedWallCorrectionRetainsLaterTravelOnAnAxisStillMovingOnTheServer() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(165, new Position3f(0.33F, 101.62F, 8.48F),
            new Position3f(0F, 0F, 0.15F), true, true, false, 20);

        final var correction = tracker.replay(
            165, new Position3f(0.3F, 101.62F, 8.52F), new Position3f(0F, -0.0784F, 0.094F),
            true, 168, new Position3f(0.38F, 101.62F, 8.94F), true, true, false, false
        );

        assertEquals(0.3F, correction.position().x(), 0.0001F);
        assertEquals(8.98F, correction.position().z(), 0.0001F);
        assertTrue(correction.stopX());
        assertFalse(correction.stopZ());
    }

    @Test
    public void cornerCorrectionCanSettleBothHorizontalAxes() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(360, new Position3f(0.98F, 64F, 0.98F), Position3f.ZERO, true, true, false, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            360, new Position3f(0.7F, 64F, 0.7F), Position3f.ZERO, true,
            361, new Position3f(0.98F, 64F, 0.98F), true, true, false, false
        );

        assertEquals(new Position3f(0.7F, 64F, 0.7F), correction.position());
        assertTrue(correction.replayed());
    }

    @Test
    public void legacyMobModelRequiresItsOwnAtlasAndAnActiveClientPack() throws Exception {
        final var pack = new InMemoryContent();
        pack.putString("manifest.json", """
            {"format_version":1,"header":{"name":"Compatibility test",
            "uuid":"4edbc40b-fecb-4ef9-970b-1268c6883e0e","version":[1,0,0]}}
            """);
        pack.putString("models/mobs.json", """
            {"geometry.pigzombie":{"texturewidth":32,"textureheight":32,"bones":[
            {"name":"body","pivot":[0,0,0],"cubes":[{"origin":[-4,0,-4],"size":[8,8,8],"uv":[0,0]}]}]}}
            """);
        final var storageWithoutAtlas = new ResourcePackStorage(List.of(new ResourcePack(pack)));
        ResourcePackRewriter.bedrockToJava(storageWithoutAtlas);
        storageWithoutAtlas.setLoadedOnJavaClient();
        assertNull(CustomEntityResourceRewriter.legacyModel(storageWithoutAtlas, "minecraft:zombie_pigman"));

        pack.putPngImage("textures/entity/pig/pigzombie.png", new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB));
        final var storage = new ResourcePackStorage(List.of(new ResourcePack(pack)));
        final var converted = ResourcePackRewriter.bedrockToJava(storage);
        assertTrue(converted.contains("assets/viabedrock/items/entities/legacy_minecraft/zombie_pigman.json"));
        assertNull(CustomEntityResourceRewriter.legacyModel(storage, "minecraft:zombie_pigman"));
        storage.setLoadedOnJavaClient();
        assertNotNull(CustomEntityResourceRewriter.legacyModel(storage, "minecraft:zombie_pigman"));
        assertNull(CustomEntityResourceRewriter.legacyModel(storage, "minecraft:zombie"));
    }

    @Test
    public void sprintJumpOffLowerTerrainKeepsTheNewerJumpHeight() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(10, new Position3f(0F, 66F, 0F), Position3f.ZERO, true, false, false, 20);
        tracker.record(11, new Position3f(0F, 65.8F, 0.3F), new Position3f(0F, -0.2F, 0.3F), false, false, false, 20);
        tracker.record(14, new Position3f(0F, 64F, 1.2F), new Position3f(0F, -0.3F, 0.3F), true, false, false, 20);
        final var jumping = new Position3f(0F, 64.42F, 1.55F);
        tracker.record(15, jumping, new Position3f(0F, 0.42F, 0.35F), false, false, false, 20);

        final var correction = tracker.replay(11, new Position3f(0F, 65.6F, 0.35F),
            new Position3f(0F, -0.2F, 0.3F), false, 15, jumping, false, false, false, false);

        assertEquals(64.42F, correction.position().y(), 0.0001F);
        assertEquals(1.6F, correction.position().z(), 0.0001F);
        assertTrue(correction.preserveVertical());
    }

    @Test
    public void historicalGroundedDescentDoesNotReplayAnOldVerticalOffset() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(400, new Position3f(0F, 65F, 0F), Position3f.ZERO, true, false, false, 20);
        tracker.record(401, new Position3f(0.2F, 64.5F, 0F), Position3f.ZERO, true, false, false, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            400, new Position3f(0.1F, 65.2F, 0F), Position3f.ZERO, true,
            401, new Position3f(0.2F, 64.5F, 0F), true, false, false, false
        );

        assertEquals(new Position3f(0.3F, 64.5F, 0F), correction.position());
        assertTrue(correction.replayed());
    }

    @Test
    public void historicalAirborneServerCorrectionDoesNotPushThroughCurrentSupport() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f past = new Position3f(0.5F, 101.62F, 14.61248F);
        final Position3f current = new Position3f(0.5F, 101.62F, 15.69172F);
        tracker.record(155, past, Position3f.ZERO, true, false, false, 20);
        tracker.record(160, current, Position3f.ZERO, true, false, false, 20);

        final var correction = tracker.replay(
            155, new Position3f(past.x(), 101.5416F, past.z()), new Position3f(0F, -0.15523948F, 0.1178346F),
            false, 160, current, true, false, false, false
        );

        assertEquals(current, correction.position());
        assertTrue(correction.preserveVertical());
        assertFalse(correction.changesClientMovement(current, true));
    }

    @Test
    public void historicalAirborneServerCorrectionStillMovesAStationaryPlayerDown() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f supported = new Position3f(0.5F, 101.62F, 14.61248F);
        final Position3f falling = new Position3f(supported.x(), 101.5416F, supported.z());
        tracker.record(155, supported, Position3f.ZERO, true, false, false, 20);
        tracker.record(160, supported, Position3f.ZERO, true, false, false, 20);

        final var correction = tracker.replay(
            155, falling, new Position3f(0F, -0.15523948F, 0F), false,
            160, supported, true, false, false, false
        );

        assertEquals(falling, correction.position());
        assertFalse(correction.preserveVertical());
    }

    @Test
    public void historicalFlightDescentDoesNotReplayAnOldVerticalOffset() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(500, new Position3f(2F, 80F, 3F), Position3f.ZERO, false, false, true, 20);
        tracker.record(501, new Position3f(2F, 79.5F, 3F), Position3f.ZERO, false, false, true, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            500, new Position3f(2F, 80.25F, 3F), Position3f.ZERO, false,
            501, new Position3f(2F, 79.5F, 3F), false, false, true, true
        );

        assertEquals(new Position3f(2F, 79.5F, 3F), correction.position());
        assertTrue(correction.replayed());
    }

    @Test
    public void historicalCrouchedEdgeCorrectionKeepsAStableJavaHeight() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(600, new Position3f(4F, 64F, 7F), Position3f.ZERO, true, false, false, 20);
        tracker.record(601, new Position3f(4.1F, 64F, 7F), Position3f.ZERO, false, false, false, 20);

        // Safe-walk at a block edge can transiently clear onGround without changing Y.
        // Continuous Shift must prevent the older positive Y delta from causing a snap.
        final MovementPredictionTracker.Correction correction = tracker.replay(
            600, new Position3f(4F, 64.2F, 7F), Position3f.ZERO, true,
            601, new Position3f(4.1F, 64F, 7F), false, false, true, false
        );

        assertEquals(new Position3f(4.1F, 64F, 7F), correction.position());
        assertFalse(correction.onGround());
        assertTrue(correction.replayed());
    }

    @Test
    public void crouchedPaneCorrectionStopsTheRejectedAxisAndKeepsTangentialMotion() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f step = new Position3f(0.05F, 0F, 0.04F);
        tracker.record(606, new Position3f(0.85F, 64F, 0.4F), step, true, false, false, 20);
        tracker.record(607, new Position3f(0.9F, 64F, 0.44F), step, true, false, false, 20);

        final var correction = tracker.replay(
            606, new Position3f(0.8F, 64F, 0.4F), new Position3f(0F, -0.0784F, 0.03F), true,
            607, new Position3f(0.9F, 64F, 0.44F), true, false, true, false
        );

        assertEquals(new Position3f(0.8F, 64F, 0.44F), correction.position());
        assertTrue(correction.stopX());
        assertFalse(correction.stopZ());
    }

    @Test
    public void crouchedPaneCorrectionKeepsMomentumAfterMovingAwayFromThePane() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(608, new Position3f(0.85F, 64F, 0F), new Position3f(0.05F, 0F, 0F), true, false, false, 20);

        final var correction = tracker.replay(
            608, new Position3f(0.8F, 64F, 0F), Position3f.ZERO, true,
            609, new Position3f(0.7F, 64F, 0F), true, false, true, false
        );

        assertEquals(0.65F, correction.position().x(), 0.0001F);
        assertFalse(correction.stopX());
    }

    @Test
    public void staleGroundCorrectionKeepsTheCrouchJumpAndDoesNotSendAnEmptyTeleport() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(610, new Position3f(0F, 64F, 0F), Position3f.ZERO, true, false, false, 20);
        final Position3f airborne = new Position3f(0F, 64.42F, 0F);
        tracker.record(611, airborne, new Position3f(0F, 0.42F, 0F), false, false, false, 20);

        final var correction = tracker.replay(
            610, new Position3f(0F, 63.9F, 0F), Position3f.ZERO, true,
            611, airborne, false, false, true, false
        );
        assertEquals(airborne, correction.position());
        assertTrue(correction.preserveVertical());
        assertFalse(correction.changesClientMovement(airborne, false));

        final var nextCorrection = tracker.replay(
            611, airborne, Position3f.ZERO, false, 612, airborne, false, false, true, false
        );
        assertFalse(nextCorrection.changesClientMovement(airborne, false));
    }

    @Test
    public void anOlderFallingCorrectionDoesNotSinkThePlayerIntoNewBridgeSupport() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(620, new Position3f(0F, 64.2F, 1F), new Position3f(0F, -0.2F, 0.2F), false, false, false, 20);
        final Position3f landed = new Position3f(0F, 64F, 1.4F);
        tracker.record(621, landed, new Position3f(0F, -0.2F, 0.4F), true, false, false, 20);

        final var correction = tracker.replay(
            620, new Position3f(0F, 63.8F, 1.1F), new Position3f(0F, -0.3F, 0.1F), false,
            621, landed, true, false, false, false
        );
        assertEquals(new Position3f(0F, 64F, 1.5F), correction.position());
        assertTrue(correction.onGround());
        assertTrue(correction.preserveVertical());
    }

    @Test
    public void anOlderGroundCollisionDoesNotPullBackAConfirmedJumpThatClearedIt() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f beforeJump = new Position3f(0.2F, 64F, 0F);
        final Position3f airborne = new Position3f(0.7F, 64.42F, 0.2F);
        tracker.record(630, beforeJump, new Position3f(0.2F, 0F, 0F), true, true, false, 20);
        tracker.recordTakeoff(631);
        tracker.record(631, airborne, new Position3f(0.5F, 0.42F, 0.2F), false, false, false, 20);

        final var correction = tracker.replay(630, new Position3f(0.1F, 64F, 0F), Position3f.ZERO, true,
            631, airborne, false, false, false, false);
        assertEquals(airborne, correction.position());
        assertFalse(correction.changesClientMovement(airborne, false));
    }

    @Test
    public void reorderedCorrectionCannotOverwriteNewerAuthoritativeMovement() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f original = new Position3f(0.5F, 64F, 0F);
        final Position3f moved = new Position3f(1F, 64F, 0F);
        tracker.record(650, original, Position3f.ZERO, true, false, false, 20);
        tracker.record(651, moved, moved.subtract(original), true, false, false, 20);
        final var newest = tracker.replay(651, new Position3f(0.9F, 64F, 0F), Position3f.ZERO, true,
            651, moved, true, false, false, false);
        assertFalse(tracker.acceptsCorrection(650, 651, 20));
        final var delayed = tracker.replay(650, new Position3f(0.2F, 64F, 0F), Position3f.ZERO, true,
            651, newest.position(), true, false, false, false);
        assertFalse(delayed.changesClientMovement(newest.position(), true));
        assertTrue(tracker.acceptsCorrection(651, 651, 20));
    }

    @Test
    public void waterOrClimbKeepsNewJavaHeightAndHorizontalTravelDuringOlderCorrection() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        final Position3f original = new Position3f(0F, 64F, 0F);
        final Position3f current = new Position3f(0.3F, 64.1F, 0.2F);
        tracker.record(640, original, Position3f.ZERO, false, false, true, 20);
        tracker.record(641, current, current.subtract(original), false, false, true, 20);

        final var correction = tracker.replay(640, new Position3f(0F, 63.8F, 0F), Position3f.ZERO, false,
            641, current, false, false, false, true);
        assertEquals(current, correction.position());
        assertTrue(correction.preserveVertical());

        final var sameTick = tracker.replay(641, new Position3f(0.3F, 64.2F, 0.2F), Position3f.ZERO, false,
            641, current, false, false, false, true);
        assertEquals(64.2F, sameTick.position().y());
        assertFalse(sameTick.preserveVertical());
    }

    @Test
    public void flyingVerticalKeysCarryExplicitAscendAndDescendFlags() {
        final var ascending = ClientPlayerPackets.verticalMovementInput(true, true, false, false, false, 0F);
        assertTrue(ascending.contains(PlayerAuthInputData.Ascend));
        assertTrue(ascending.contains(PlayerAuthInputData.WantUp));

        final var descending = ClientPlayerPackets.verticalMovementInput(true, false, true, false, false, 0F);
        assertTrue(descending.contains(PlayerAuthInputData.Descend));
        assertTrue(descending.contains(PlayerAuthInputData.WantDown));

        assertFalse(ClientPlayerPackets.verticalMovementInput(false, false, true, false, false, 0F)
            .contains(PlayerAuthInputData.Descend));
    }

    @Test
    public void historicalFlightAscentKeepsTheNewerJavaHeight() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(700, new Position3f(2F, 80F, 3F), Position3f.ZERO, false, false, true, 20);
        tracker.record(701, new Position3f(2F, 80.5F, 3F), Position3f.ZERO, false, false, true, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            700, new Position3f(2F, 79.75F, 3F), Position3f.ZERO, false,
            701, new Position3f(2F, 80.5F, 3F), false, false, false, true
        );

        assertEquals(new Position3f(2F, 80.5F, 3F), correction.position());
        assertTrue(correction.replayed());
    }

    @Test
    public void sameTickFlightCorrectionRemainsAuthoritative() {
        final MovementPredictionTracker tracker = new MovementPredictionTracker();
        tracker.record(710, new Position3f(2F, 80F, 3F), Position3f.ZERO, false, false, true, 20);

        final MovementPredictionTracker.Correction correction = tracker.replay(
            710, new Position3f(2F, 79.75F, 3F), Position3f.ZERO, false,
            710, new Position3f(2F, 80F, 3F), false, false, false, true
        );

        assertEquals(new Position3f(2F, 79.75F, 3F), correction.position());
    }

    @Test
    public void ladderMotionCarriesDirectionWithoutSynthesizingRawKeyEdges() {
        final var ascending = ClientPlayerPackets.verticalMovementInput(false, false, false, true, true, 0.2F);
        assertTrue(ascending.contains(PlayerAuthInputData.Jumping));
        assertTrue(ascending.contains(PlayerAuthInputData.WantUp));
        assertFalse(ascending.contains(PlayerAuthInputData.JumpCurrentRaw));

        final var release = ClientPlayerPackets.verticalMovementInput(false, false, false, true, false, 0.1176F);
        assertTrue(release.isEmpty());
        final var hold = ClientPlayerPackets.verticalMovementInput(false, false, true, true, false, 0.2F);
        assertTrue(hold.contains(PlayerAuthInputData.Sneaking));
        assertFalse(hold.contains(PlayerAuthInputData.WantUp));
        assertTrue(ClientPlayerPackets.verticalMovementInput(false, true, false, true, false, 0.2F)
            .contains(PlayerAuthInputData.JumpCurrentRaw));

        final var descending = ClientPlayerPackets.verticalMovementInput(false, false, false, true, false, -0.2F);
        assertTrue(descending.contains(PlayerAuthInputData.WantDown));
        assertFalse(descending.contains(PlayerAuthInputData.Sneaking));
    }

    @Test
    public void climbableIdentifierDetectionIsNarrow() {
        assertTrue(ClientPlayerEntity.isClimbableBlockIdentifier("ladder"));
        assertTrue(ClientPlayerEntity.isClimbableBlockIdentifier("twisting_vines_plant"));
        assertFalse(ClientPlayerEntity.isClimbableBlockIdentifier("stone"));
    }

    @Test
    public void partialMoveActorDeltaPreservesCoordinatesThatWereNotSent() {
        final Position3f current = new Position3f(12.5F, 71F, -8.25F);

        assertEquals(new Position3f(12.5F, 70.25F, -8.25F),
            current.withOptionalCoordinates(false, 0F, true, 70.25F, false, 0F));
        assertEquals(new Position3f(13F, 71F, -9F),
            current.withOptionalCoordinates(true, 13F, false, 0F, true, -9F));
    }

    @Test
    public void playerCommandOriginCarriesTheSessionUniqueEntityId() {
        final UUID uuid = UUID.fromString("2b141a3a-66d0-46df-bcf8-402ad6d3729e");
        final CommandOriginData expected = CommandOriginData.player(uuid, 92837465L);
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.COMMAND_ORIGIN_DATA.write(buffer, expected);

            assertEquals(expected, BedrockTypes.COMMAND_ORIGIN_DATA.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void villagerV2ProfessionRegionAndTierMapToJavaVillagerData() {
        assertEquals(new VillagerData(2, 9, 1), EntityMetadataRewriter.villagerData(5, 0, 0)); // plains librarian
        assertEquals(new VillagerData(0, 1, 5), EntityMetadataRewriter.villagerData(8, 1, 9)); // desert armorer, clamped
        assertEquals(new VillagerData(2, 0, 1), EntityMetadataRewriter.villagerData(99, 99, -3));
    }

    @Test
    public void creativeScreenEchoUsesTheTrackedBedrockItemInsteadOfRecraftingIt() {
        final BedrockItem tracked = new BedrockItem(453, (short) 0, (byte) 1);
        tracked.setNetId(252);
        final BedrockItem catalog = new BedrockItem(453, (short) 0, (byte) 1);

        assertTrue(InventoryPackets.isCreativeInventoryEcho(tracked, catalog));
        catalog.setAmount(64);
        assertFalse(InventoryPackets.isCreativeInventoryEcho(tracked, catalog));
    }

    @Test
    public void genericBlockContainersUseTheirStackRequestNames() {
        final ChestContainer barrel = new ChestContainer(null, (byte) 1, null, null, 27, CustomBlockTags.BARREL);
        final ChestContainer shulker = new ChestContainer(null, (byte) 2, null, null, 27, CustomBlockTags.SHULKER_BOX);
        final ChestContainer enderChest = new ChestContainer(null, (byte) 3, null, null, 27, CustomBlockTags.ENDER_CHEST);

        assertEquals(ContainerEnumName.BarrelContainer, barrel.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.ShulkerBoxContainer, shulker.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.LevelEntityContainer, enderChest.getFullContainerName(0).name());
        assertEquals(true, barrel.isValidBlockTag(CustomBlockTags.BARREL));
        assertEquals(true, shulker.isValidBlockTag(CustomBlockTags.SHULKER_BOX));
        assertEquals(true, enderChest.isValidBlockTag(CustomBlockTags.ENDER_CHEST));
    }

    @Test
    public void furnaceSlotsUseSpecializedStackRequestNames() {
        final FurnaceContainer furnace = new FurnaceContainer(null, (byte) 1, ContainerType.FURNACE, null, null);
        final FurnaceContainer blastFurnace = new FurnaceContainer(null, (byte) 2, ContainerType.BLAST_FURNACE, null, null);
        final FurnaceContainer smoker = new FurnaceContainer(null, (byte) 3, ContainerType.SMOKER, null, null);

        assertEquals(ContainerEnumName.FurnaceIngredientContainer, furnace.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.BlastFurnaceIngredientContainer, blastFurnace.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.SmokerIngredientContainer, smoker.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.FurnaceFuelContainer, furnace.getFullContainerName(1).name());
        assertEquals(ContainerEnumName.FurnaceResultContainer, furnace.getFullContainerName(2).name());
        assertEquals(true, furnace.isValidBlockTag(CustomBlockTags.FURNACE));
    }

    @Test
    public void merchantSlotsUseTrade2RequestAndResponseIdentities() {
        final MerchantContainer merchant = new MerchantContainer(null, (byte) 7, null);

        assertEquals(ContainerEnumName.Trade2Ingredient1Container, merchant.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.Trade2Ingredient2Container, merchant.getFullContainerName(1).name());
        assertEquals(ContainerEnumName.Trade2ResultPreviewContainer, merchant.getFullContainerName(2).name());
        assertEquals(ContainerEnumName.Trade2Ingredient1Container, merchant.getFullContainerName(4).name());
        assertEquals(ContainerEnumName.Trade2Ingredient2Container, merchant.getFullContainerName(5).name());
        assertEquals(ContainerEnumName.Trade2ResultPreviewContainer, merchant.getFullContainerName(50).name());
        assertEquals(4, merchant.stackRequestSlot(0));
        assertEquals(5, merchant.stackRequestSlot(1));
        assertEquals(50, merchant.stackRequestSlot(2));
        assertEquals(0, merchant.stackResponseSlot(4));
        assertEquals(1, merchant.stackResponseSlot(5));
        assertEquals(2, merchant.stackResponseSlot(50));
    }

    @Test
    public void merchantOfferStockStateUsesBedrockUsesAndMaxUses() {
        final BedrockItem emerald = new BedrockItem(1, (short) 0, (byte) 2);
        final BedrockItem bread = new BedrockItem(2, (short) 0, (byte) 6);

        assertFalse(new BedrockTradeOffer(11, emerald, BedrockItem.empty(), bread, 2, 12, 1, 0F, 0).outOfStock());
        assertTrue(new BedrockTradeOffer(11, emerald, BedrockItem.empty(), bread, 12, 12, 1, 0F, 0).outOfStock());
        assertTrue(new BedrockTradeOffer(11, emerald, BedrockItem.empty(), bread, 0, 0, 1, 0F, 0).outOfStock());
    }

    @Test
    public void merchantWildcardAuxAcceptsRealInventoryMetadata() {
        final BedrockItem wildcardPaper = new BedrockItem(1, (short) BedrockItem.WILDCARD_AUX_VALUE, (byte) 24);
        final BedrockItem inventoryPaper = new BedrockItem(1, (short) 0, (byte) 32);
        final BedrockItem wrongItem = new BedrockItem(2, (short) 0, (byte) 32);
        final BedrockItem exactVariant = new BedrockItem(1, (short) 4, (byte) 1);

        assertTrue(wildcardPaper.hasWildcardData());
        assertTrue(MerchantContainer.matchesCost(inventoryPaper, wildcardPaper));
        assertFalse(MerchantContainer.matchesCost(wrongItem, wildcardPaper));
        assertFalse(MerchantContainer.matchesCost(inventoryPaper, exactVariant));
    }

    @Test
    public void requestPredictionDoesNotPublishEquipmentBeforeHostResponse() {
        final SlotChangeCountingContainer container = new SlotChangeCountingContainer();
        container.setPredictedItem(0, new BedrockItem(1));
        assertEquals(0, container.slotChanges);

        container.setItem(0, BedrockItem.empty());
        assertEquals(1, container.slotChanges);
    }

    @Test
    public void hudAcceptsBothVerifiedProtocol2225SnapshotLengths() {
        final HudContainer hud = new HudContainer(null);
        final BedrockItem[] latest = new BedrockItem[57];
        latest[0] = new BedrockItem(1, (short) 0, (byte) 4);
        assertTrue(hud.setItems(latest));
        assertEquals(4, hud.getItems()[0].amount());
        assertTrue(hud.setItems(new BedrockItem[54]));
        assertTrue(hud.getItems()[0].isEmpty());
        assertEquals(57, hud.getItems().length);
    }

    @Test
    public void craftingTableHudSlotsUseCraftingInputContainer() {
        final HudContainer hud = new HudContainer(null);
        for (int slot = 28; slot <= 40; slot++) {
            assertEquals(ContainerEnumName.CraftingInputContainer, hud.getFullContainerName(slot).name());
        }
        assertEquals(ContainerEnumName.CursorContainer, hud.getFullContainerName(0).name());
        assertEquals(ContainerEnumName.CraftingOutputPreviewContainer, hud.getFullContainerName(50).name());
    }

    @Test
    public void craftingTablePredictionWritesThroughToItsHudBackingSlots() {
        final InventoryTracker[] tracker = new InventoryTracker[1];
        final UserConnection user = (UserConnection) Proxy.newProxyInstance(
            UserConnection.class.getClassLoader(), new Class<?>[]{UserConnection.class},
            (proxy, method, args) -> {
                if (method.getName().equals("get") && args != null && args.length == 1
                    && args[0] == InventoryTracker.class) {
                    return tracker[0];
                }
                throw new UnsupportedOperationException(method.getName());
            }
        );
        tracker[0] = new InventoryTracker(user);
        final CraftingTableContainer craftingTable = new CraftingTableContainer(user, (byte) 1, null);
        final BedrockItem ingredient = new BedrockItem(123, (short) 0, (byte) 4);

        assertTrue(craftingTable.setPredictedItem(37, ingredient));
        assertEquals(123, tracker[0].getHudContainer().getItem(37).identifier());
        assertEquals(4, tracker[0].getHudContainer().getItem(37).amount());
    }

    private static final class SlotChangeCountingContainer extends Container {

        private int slotChanges;

        private SlotChangeCountingContainer() {
            super(null, (byte) 0, ContainerType.INVENTORY, null, null, 1);
        }

        @Override
        protected void onSlotChanged(final int slot, final BedrockItem oldItem, final BedrockItem newItem) {
            this.slotChanges++;
        }
    }

    @Test
    public void emptyItemInstanceConsumesCompleteProtocol2168Record() {
        final BedrockItemType itemType = new BedrockItemType(0, new Int2ObjectOpenHashMap<>());
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.VAR_INT.write(buffer, 0); // runtime id (air)
            buffer.writeShortLE(0); // count
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 0); // auxiliary value
            BedrockTypes.VAR_INT.write(buffer, 0); // block runtime id
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 0); // user-data length
            buffer.writeByte(0x5A); // next field

            final BedrockItem item = itemType.read(buffer);
            assertEquals(true, item.isEmpty());
            assertEquals(0x5A, buffer.readUnsignedByte());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void emptyItemInstanceWritesCompleteProtocol2168Record() {
        final BedrockItemType itemType = new BedrockItemType(0, new Int2ObjectOpenHashMap<>());
        final ByteBuf buffer = Unpooled.buffer();
        try {
            itemType.write(buffer, BedrockItem.empty());

            assertEquals(0, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(0, buffer.readUnsignedShortLE());
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(0, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void startGameIntegerRulesUseFixedLittleEndianValues() {
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.STRING.write(buffer, "randomtickspeed");
            buffer.writeBoolean(true);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 2);
            buffer.writeIntLE(4_118);

            final GameRule gameRule = BedrockTypes.GAME_RULE.read(buffer);
            assertEquals("randomtickspeed", gameRule.name());
            assertEquals(4_118, gameRule.value());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void entityDataConsumesRepeatedOneOfDiscriminator() {
        final ByteBuf buffer = Unpooled.buffer();
        try {
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, 92);
            BedrockTypes.UNSIGNED_VAR_INT.write(buffer, DataItemType.Int.getValue());
            buffer.writeByte(DataItemType.Int.getValue());
            BedrockTypes.VAR_INT.write(buffer, 123);

            final com.viaversion.viaversion.api.minecraft.entitydata.EntityData entityData = new EntityDataType().read(buffer);
            assertEquals(92, entityData.id());
            assertEquals(123, ((Integer) entityData.value()).intValue());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void craftingRequestMatchesProtocol2168CerealLayout() {
        final BedrockItem output = new BedrockItem(1, (short) 0, (byte) 4);
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.CraftRecipe(123, 1),
            new InventoryStackRequest.CraftResultsDeprecated(List.of(output), 1),
            new InventoryStackRequest.Consume(1, new InventoryStackRequest.Slot(
                new FullContainerName(ContainerEnumName.CraftingInputContainer, null), 32, 7
            )),
            new InventoryStackRequest.Create(32),
            new InventoryStackRequest.Take(4,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CreatedOutputContainer, null), 50, -1),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.InventoryContainer, null), 9, 0)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> id == 1 ? "minecraft:stone" : null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(5, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));

            assertEquals(10, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(12, buffer.readUnsignedByte());
            assertEquals(123, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());

            assertEquals(18, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(20, buffer.readUnsignedByte());
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());
            assertEquals("minecraft:stone", BedrockTypes.STRING.read(buffer));
            assertEquals(0, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(4, buffer.readUnsignedShortLE());
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            final ByteBuf userData = buffer.readSlice(BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(0, userData.readShortLE());
            assertEquals(0, userData.readUnsignedIntLE());
            assertEquals(0, userData.readUnsignedIntLE());
            assertEquals(0, userData.readableBytes());
            assertEquals(1, buffer.readUnsignedByte());

            assertEquals(5, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(5, buffer.readUnsignedByte());
            assertEquals(1, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.CraftingInputContainer, 32, 7);

            assertEquals(6, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(6, buffer.readUnsignedByte());
            assertEquals(32, buffer.readUnsignedByte());

            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(0, buffer.readUnsignedByte());
            assertEquals(4, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.CreatedOutputContainer, 50, -1);
            assertSlot(buffer, ContainerEnumName.InventoryContainer, 9, 0);

            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void merchantRequestUsesRecipeConsumeAndCreatedOutputActions() {
        final BedrockItem bread = new BedrockItem(2, (short) 0, (byte) 6);
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.CraftRecipe(11, 1),
            new InventoryStackRequest.CraftResultsDeprecated(List.of(bread), 1),
            new InventoryStackRequest.Consume(2, new InventoryStackRequest.Slot(
                new FullContainerName(ContainerEnumName.Trade2Ingredient1Container, null), 4, 71
            )),
            new InventoryStackRequest.Take(6,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CreatedOutputContainer, null), 50, -1),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.InventoryContainer, null), 9, 0)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> id == 2 ? "minecraft:bread" : null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(4, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(10, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(12, buffer.readUnsignedByte());
            assertEquals(11, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());

            assertEquals(18, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(20, buffer.readUnsignedByte());
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());
            assertEquals("minecraft:bread", BedrockTypes.STRING.read(buffer));
            assertEquals(0, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(6, buffer.readUnsignedShortLE());
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            buffer.skipBytes(BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());

            assertEquals(5, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(5, buffer.readUnsignedByte());
            assertEquals(2, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.Trade2Ingredient1Container, 4, 71);

            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(0, buffer.readUnsignedByte());
            assertEquals(6, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.CreatedOutputContainer, 50, -1);
            assertSlot(buffer, ContainerEnumName.InventoryContainer, 9, 0);
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void craftingRequestsRejectMalformedCountsAndEmptyResults() {
        assertThrows(IllegalArgumentException.class, () -> new InventoryStackRequest.CraftRecipe(123, 0));
        assertThrows(IllegalArgumentException.class, () -> new InventoryStackRequest.CraftResultsDeprecated(List.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> new InventoryStackRequest.Consume(65,
            new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CraftingInputContainer, null), 32, 7)
        ));
    }

    @Test
    public void playerCraftingGridPlacementMatchesProtocol2168CerealLayout() {
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.Place(1,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, 7),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CraftingInputContainer, null), 28, 0)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());
            assertEquals(1, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.CursorContainer, 0, 7);
            assertSlot(buffer, ContainerEnumName.CraftingInputContainer, 28, 0);
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void rightDragUsesSequentialCursorStackIdsAcrossCraftingSlots() {
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.Place(1,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, 7),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CraftingInputContainer, null), 28, 0)
            ),
            new InventoryStackRequest.Place(1,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, -1),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CraftingInputContainer, null), 29, 0)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(2, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertPlace(buffer, 1, ContainerEnumName.CursorContainer, 0, 7,
                ContainerEnumName.CraftingInputContainer, 28, 0);
            assertPlace(buffer, 1, ContainerEnumName.CursorContainer, 0, -1,
                ContainerEnumName.CraftingInputContainer, 29, 0);
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void pickupAllUsesSequentialCursorStackIds() {
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.Take(12,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.InventoryContainer, null), 10, 41),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, 7)
            ),
            new InventoryStackRequest.Take(20,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.HotbarContainer, null), 2, 42),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, -1)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(2, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertTake(buffer, 12, ContainerEnumName.InventoryContainer, 10, 41,
                ContainerEnumName.CursorContainer, 0, 7);
            assertTake(buffer, 20, ContainerEnumName.HotbarContainer, 2, 42,
                ContainerEnumName.CursorContainer, 0, -1);
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void creativeRequestsUseCraftCreativeAndDestroyCerealVariants() {
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.CraftCreative(321, 1),
            new InventoryStackRequest.Destroy(64, new InventoryStackRequest.Slot(
                new FullContainerName(ContainerEnumName.HotbarContainer, null), 0, 7
            ))
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(2, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));

            assertEquals(12, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(14, buffer.readUnsignedByte());
            assertEquals(321, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(1, buffer.readUnsignedByte());

            assertEquals(4, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(4, buffer.readUnsignedByte());
            assertEquals(64, buffer.readUnsignedByte());
            assertSlot(buffer, ContainerEnumName.HotbarContainer, 0, 7);

            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void creativeOffhandTransferStagesThroughCursor() {
        final InventoryStackRequest request = new InventoryStackRequest(-1, List.of(
            new InventoryStackRequest.Take(1,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CreatedOutputContainer, null), 50, -1),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, 0)
            ),
            new InventoryStackRequest.Place(1,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CursorContainer, null), 0, -1),
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.OffhandContainer, null), 1, 0)
            )
        ));
        final ByteBuf buffer = Unpooled.buffer();
        try {
            new InventoryStackRequestType(id -> null).write(buffer, request);

            assertEquals(-1, BedrockTypes.VAR_INT.read(buffer));
            assertEquals(2, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertTake(buffer, 1, ContainerEnumName.CreatedOutputContainer, 50, -1,
                ContainerEnumName.CursorContainer, 0, 0);
            assertPlace(buffer, 1, ContainerEnumName.CursorContainer, 0, -1,
                ContainerEnumName.OffhandContainer, 1, 0);
            assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
            assertEquals(-1, buffer.readIntLE());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    private static void assertPlace(final ByteBuf buffer, final int count,
                                    final ContainerEnumName sourceContainer, final int sourceSlot, final int sourceStackNetworkId,
                                    final ContainerEnumName destinationContainer, final int destinationSlot, final int destinationStackNetworkId) {
        assertEquals(1, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
        assertEquals(1, buffer.readUnsignedByte());
        assertEquals(count, buffer.readUnsignedByte());
        assertSlot(buffer, sourceContainer, sourceSlot, sourceStackNetworkId);
        assertSlot(buffer, destinationContainer, destinationSlot, destinationStackNetworkId);
    }

    private static void assertTake(final ByteBuf buffer, final int count,
                                   final ContainerEnumName sourceContainer, final int sourceSlot, final int sourceStackNetworkId,
                                   final ContainerEnumName destinationContainer, final int destinationSlot, final int destinationStackNetworkId) {
        assertEquals(0, BedrockTypes.UNSIGNED_VAR_INT.read(buffer));
        assertEquals(0, buffer.readUnsignedByte());
        assertEquals(count, buffer.readUnsignedByte());
        assertSlot(buffer, sourceContainer, sourceSlot, sourceStackNetworkId);
        assertSlot(buffer, destinationContainer, destinationSlot, destinationStackNetworkId);
    }

    private static void assertSlot(final ByteBuf buffer, final ContainerEnumName container, final int slot, final int stackNetworkId) {
        assertEquals(container, ContainerEnumName.getByValue(buffer.readByte()));
        assertEquals(false, buffer.readBoolean());
        assertEquals(slot, buffer.readUnsignedByte());
        assertEquals(stackNetworkId, buffer.readIntLE());
    }

    @Test
    public void opposingMovementKeysCancelBeforeDiagonalNormalization() {
        final PlayerAuthInputData[] directions = {PlayerAuthInputData.Left, PlayerAuthInputData.Right,
            PlayerAuthInputData.Up, PlayerAuthInputData.Down};
        for (int mask = 0; mask < 16; mask++) {
            final java.util.Set<PlayerAuthInputData> input = java.util.EnumSet.noneOf(PlayerAuthInputData.class);
            for (int bit = 0; bit < directions.length; bit++) {
                if ((mask & (1 << bit)) != 0) {
                    input.add(directions[bit]);
                }
            }
            final float x = ((mask & 1) != 0 ? 1F : 0F) - ((mask & 2) != 0 ? 1F : 0F);
            final float y = ((mask & 4) != 0 ? 1F : 0F) - ((mask & 8) != 0 ? 1F : 0F);
            final float length = Math.max(1F, (float) Math.sqrt(x * x + y * y));
            final var walking = MathUtil.calculateMovementDirections(input, false);
            final var sneaking = MathUtil.calculateMovementDirections(input, true);
            assertEquals(x / length, walking.x(), 0.000001F, "walking X mask " + mask);
            assertEquals(y / length, walking.y(), 0.000001F, "walking Y mask " + mask);
            assertEquals(x / length * 0.3F, sneaking.x(), 0.000001F, "sneaking X mask " + mask);
            assertEquals(y / length * 0.3F, sneaking.y(), 0.000001F, "sneaking Y mask " + mask);
        }
    }

}
