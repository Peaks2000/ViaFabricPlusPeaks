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

import com.viaversion.viafabricplus.MinecraftTestBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MinecraftTestBootstrap.class)
public final class BedrockTerrainTest {

    @Test
    public void wallRepeatWaitsOnlyWhileTheTowerCellIntersectsThePlayer() {
        final var hit = BedrockBridge.faceHit(new BlockPos(-3, 71, 8), Direction.WEST);
        final var body = new AABB(-3.7D, 71.75D, 8.2D, -3.1D, 73.55D, 8.8D);
        assertTrue(BedrockBridge.occupiedWallTarget(hit, body, 78F));
        assertFalse(BedrockBridge.occupiedWallTarget(hit, body.move(0, 0.25D, 0), 78F));
        assertFalse(BedrockBridge.occupiedWallTarget(hit, body.move(-0.75D, 0, 0), 78F));
        assertFalse(BedrockBridge.occupiedWallTarget(hit, body, 60F));
        assertFalse(BedrockBridge.occupiedWallTarget(hit.withDirection(Direction.UP), body, 90F));
    }

    @Test
    public void towerWallContactRequiresAnAdjacentFaceInTheTakeoffColumn() {
        final BlockPos floor = new BlockPos(-4, 70, 8);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            final var wall = floor.above(2).relative(direction);
            final var hit = BedrockBridge.faceHit(wall, direction.getOpposite());
            final Vec3 feet = Vec3.atBottomCenterOf(floor.above()).relative(direction, 0.2D);
            final AABB body = new AABB(feet.x - 0.3D, feet.y, feet.z - 0.3D, feet.x + 0.3D, feet.y + 1.8D, feet.z + 0.3D);
            assertTrue(BedrockBridge.wallAboveFloor(hit, floor, body));
            assertFalse(BedrockBridge.wallAboveFloor(hit, floor, body.move(-direction.getStepX() * 0.1D, 0, -direction.getStepZ() * 0.1D)));
            assertFalse(BedrockBridge.wallAboveFloor(hit, floor.relative(direction), body));
            assertFalse(BedrockBridge.wallAboveFloor(BedrockBridge.faceHit(wall, Direction.UP), floor, body));
            assertFalse(BedrockBridge.wallAboveFloor(BedrockBridge.faceHit(wall.above(2), direction.getOpposite()), floor, body));
            assertTrue(BedrockBridge.aboveTakeoff(floor, feet.add(0, 1.25, 0), 6, 78F));
            assertFalse(BedrockBridge.aboveTakeoff(floor, feet, 13, 90F));
            assertFalse(BedrockBridge.aboveTakeoff(floor, feet, 0, 61F));
            assertFalse(BedrockBridge.aboveTakeoff(floor, feet.add(1, 0, 0), 5, 88F));
            assertFalse(BedrockBridge.aboveTakeoff(floor, feet.add(0, 1.5, 0), 7, 88F));
        }
    }

    @Test
    public void towerCellAcceptsReplaceablePlantsButNotVinesOrFluids() {
        for (Block block : new Block[]{Blocks.AIR, Blocks.CRIMSON_ROOTS, Blocks.WARPED_ROOTS, Blocks.NETHER_SPROUTS, Blocks.SHORT_GRASS}) {
            assertTrue(BedrockBridge.towerCell(block.defaultBlockState()), block.toString());
        }
        for (Block block : new Block[]{Blocks.TWISTING_VINES, Blocks.WATER, Blocks.LAVA, Blocks.CHEST, Blocks.STONE}) {
            assertFalse(BedrockBridge.towerCell(block.defaultBlockState()));
        }
    }

    @Test
    public void crouchedForwardMotionStopsAtTheRecordedHostEdge() {
        // At tick 59 the player's centre is 0.242825 past the last full block.
        // Vanilla shuffles by 0.01475772 until it has less than a pixel of support.
        final double start = 0.242825060491146D;
        final double forward = 0.064757720522447D;
        final double released = 0.010540704358744D;
        for (int sign : new int[]{-1, 1}) {
            final AABB floor = new AABB(-1, 63, -1, 1, 64, 1);
            for (boolean x : new boolean[]{false, true}) {
                double overhang = start;
                for (int tick = 0; tick < 26; tick++) {
                    double step = tick == 25 ? released : forward;
                    while (step > 0D) {
                        final double centre = sign * (1 + overhang + step);
                        final AABB probe = new AABB(-0.3, 63.4, -0.3, 0.3, 64, 0.3)
                            .move(x ? centre : 0, 0, x ? 0 : centre);
                        if (floor.intersects(BedrockBridge.sneakSupportProbe(probe))) break;
                        step = Math.max(0, step - 0.05D);
                    }
                    overhang += step;
                }
                assertEquals(0.27234077453613D, overhang, 1E-6D);
            }
        }
    }

    @Test
    public void towerCameraEasesConfirmedTakeoffAndCatchesUpBeforePlacement() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(8, 247, 8);
        tower.placed(floor, 4, 0);
        assertEquals(248.21, tower.cameraY(floor, 11, 248.21, 0, 0.42, 0.5F));
        tower.confirm();
        final double[] heights = {0, 0.42, 0.7532, 1.00133598};
        double previous = 248D;
        double lastRise = 0D;
        for (int tick = 1; tick < heights.length; tick++) {
            final double rise = heights[tick] - heights[tick - 1];
            for (int frame = 0; frame <= 100; frame++) {
                final float partial = frame / 100F;
                final double vanilla = 248D + heights[tick - 1] + rise * partial;
                final double camera = tower.cameraY(floor, 10 + tick, vanilla, lastRise, rise, partial);
                if (frame == 0) assertEquals(previous, camera, 1E-8);
                if (tick == 1 && frame == 50) assertTrue(camera < 248.1);
                assertTrue(camera >= previous - 1E-8 && camera <= vanilla && vanilla - camera < 0.16);
                previous = camera;
            }
            lastRise = rise;
        }
        assertEquals(249.00133598D, previous, 1E-8);
        assertEquals(248.21, tower.cameraY(floor.east(), 11, 248.21, 0, 0.42, 0.5F));
        assertEquals(248.21, tower.cameraY(floor, 15, 248.21, 0, 0.42, 0.5F));
        assertEquals(248.21, tower.cameraY(floor, 11, 248.21, 0, -0.2, 0.5F));
        assertEquals(248.21, tower.cameraY(floor, 11, 248.21, 0, 2, 0.5F));
        tower.placed(floor.above(), 14, 2);
        assertEquals(249.21, tower.cameraY(floor.above(), 21, 249.21, 0, 0.42, 0.5F));
    }

    @Test
    public void heldTowerWaitsForTheFirstClearTickAndExcludesBridging() {
        final BlockPos support = new BlockPos(8, 246, 8);
        final BlockHitResult top = BedrockBridge.faceHit(support, Direction.UP);
        final AABB body = new AABB(8.2, 247, 8.2, 8.8, 248.8, 8.8);
        final double[] heights = {0, 0.42, 0.7532, 1.00133598};
        for (int tick = 0; tick < heights.length; tick++) {
            assertEquals(tick < 3, BedrockBridge.waitForClearance(top, body.move(0, heights[tick], 0), 0.16));
        }
        assertTrue(BedrockBridge.straightDown(90F, new Vec3(0, 0.42, 0)));
        assertFalse(BedrockBridge.straightDown(61F, Vec3.ZERO));
        assertFalse(BedrockBridge.straightDown(90F, new Vec3(0.1, 0, 0)));
        assertFalse(BedrockBridge.straightDown(90F, new Vec3(0, 0, -0.1)));
    }

    @Test
    public void towerNeedsARealFirstFloorAndOneAcknowledgementPerBlock() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos origin = new BlockPos(8, 246, 8);
        assertFalse(tower.canPredict(origin, 3));
        tower.placed(origin.above(), 3, 0);
        assertFalse(tower.canPredict(origin.above(), 9));
        assertEquals(origin.above(), tower.awaitingFloor(10, origin.above(2)));
        tower.confirm();
        for (int i = 1; i <= 8; i++) {
            final int tick = 3 + i * 10;
            final BlockPos support = origin.above(i);
            final BlockPos next = support.above();
            assertTrue(tower.canPredict(support, tick));
            assertFalse(tower.canPredict(support.north(), tick));
            tower.placed(next, tick, i + 10);
            tower.acknowledged(i + 9);
            assertTrue(tower.pendingAt(next));
            assertFalse(tower.canPredict(next, tick + 5));
            assertEquals(null, tower.awaitingFloor(tick + 5, next.above()));
            tower.acknowledged(i + 10);
            assertFalse(tower.pendingAt(next));
            assertEquals(next, tower.awaitingFloor(tick + 7, next.above()));
            tower.confirm();
        }
        assertFalse(tower.canPredict(origin.above(9), 105));
    }

    @Test
    public void firstTowerPredictionIsLimitedToPlainBuildingBlocks() {
        for (Block block : new Block[]{Blocks.COBBLESTONE, Blocks.DIRT, Blocks.DEEPSLATE, Blocks.NETHERRACK, Blocks.OAK_LOG}) {
            assertTrue(BedrockBridge.plainTowerBlock(block));
        }
        for (Block block : new Block[]{Blocks.SAND, Blocks.CHEST, Blocks.OAK_SLAB, Blocks.CRAFTING_TABLE}) {
            assertFalse(BedrockBridge.plainTowerBlock(block));
        }
    }

    @Test
    public void firstTowerPredictionWaitsForAckAndStopsOnRollback() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(8, 247, 8);
        assertTrue(tower.canStartPrediction(floor));
        tower.placed(floor, 4, 17);
        tower.acknowledged(16);
        assertFalse(tower.canStartPrediction(floor.above()));
        assertFalse(tower.canStartPrediction(floor));
        tower.acknowledged(17);
        // A rejected placement is air even after its sequence is complete.
        assertFalse(tower.canStartPrediction(floor));
        assertEquals(null, tower.awaitingFloor(21, floor));
        assertFalse(tower.canStartPrediction(floor));
        assertTrue(tower.canStartPrediction(floor.east()));
        // A host-only retry that actually places the block ends the lockout.
        tower.placed(floor, 28, 0);
        assertFalse(tower.canStartPrediction(floor));
        tower.confirm();
        assertTrue(tower.canPredict(floor, 38));
        assertTrue(tower.canStartPrediction(floor));
    }

    @Test
    public void lateAckCanConfirmAnAlreadyOccupiedTowerFloor() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(8, 247, 8);
        tower.placed(floor, 4, 17);
        assertEquals(null, tower.awaitingFloor(15, floor.above()));
        tower.acknowledged(17);
        assertEquals(floor, tower.awaitingFloor(15, floor.above()));
        tower.confirm();
        assertTrue(tower.canStartPrediction(floor));
    }

    @Test
    public void towerRollbackKeepsRetriesAndReplaysOnTheOriginalColumn() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(8, 247, 8);
        final Vec3 start = new Vec3(8.5D, 248.121D, 8.5D);
        final Vec3 down = new Vec3(0D, -1.248D, 0D);
        tower.placed(floor, 12, 17);
        assertFalse(tower.crossesRejectedSupport(start, down, 22));
        tower.acknowledged(17);
        assertTrue(tower.retryAbove(floor, start.add(0D, 1D, 0D)));
        assertFalse(tower.retryAbove(floor, start.add(1D, 0D, 0D)));
        assertTrue(tower.crossesRejectedSupport(start, down, 22));
        assertFalse(tower.crossesRejectedSupport(start, down, 29));
        assertFalse(tower.crossesRejectedSupport(start, down.add(0.1D, 0D, 0D), 22));
        assertFalse(tower.crossesRejectedSupport(start, down.reverse(), 22));
        tower.confirm();
        assertFalse(tower.crossesRejectedSupport(start, down, 22));
    }

    @Test
    public void lateTowerFloorCatchesDescentLandingAndRepeatJump() {
        final var floor = new BlockPos(8, 247, 8);
        // Held jump and use at 330-410 ms RTT. The first floor arrived on
        // ticks 12, 13 and 14 respectively, after the normal step window.
        final double[] feet = {247.12131209932826D, 247D, 247.41999998688698D};
        final double[] velocities = {-0.4448D, -0.0784D, 0.3332D};
        for (int i = 0; i < feet.length; i++) {
            final var tower = new BedrockBridge.Tower();
            final Vec3 pos = new Vec3(8.5D, feet[i], 8.5D);
            final Vec3 motion = new Vec3(0D, velocities[i], 0D);
            tower.placed(floor, 4, 0);
            assertEquals(0D, tower.landingDepth(pos, motion));
            assertEquals(floor, tower.awaitingFloor(12 + i, floor));
            tower.confirm();
            assertEquals(248D, feet[i] + tower.landingDepth(pos, motion));
            assertEquals(null, tower.awaitingFloor(13 + i, floor));
        }
    }

    @Test
    public void towerLandingRequiresConfirmedStationaryContactInTheSameCell() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(-1, -21, 2);
        final Vec3 pos = Vec3.atCenterOf(floor);
        tower.placed(floor, 4, 17);
        tower.confirm();
        assertEquals(0D, tower.landingDepth(pos, Vec3.ZERO));
        tower.acknowledged(17);
        assertEquals(0D, tower.landingDepth(pos, Vec3.ZERO));
        tower.confirm();
        assertEquals(0.5D, tower.landingDepth(pos, Vec3.ZERO));
        assertEquals(0D, tower.landingDepth(pos.add(0.5D, 0D, 0D), Vec3.ZERO));
        assertEquals(0D, tower.landingDepth(pos.add(0D, 0D, -0.51D), Vec3.ZERO));
        assertEquals(0D, tower.landingDepth(pos.add(0D, -0.51D, 0D), Vec3.ZERO));
        assertEquals(0D, tower.landingDepth(pos.add(0D, 0.5D, 0D), Vec3.ZERO));
        assertEquals(0D, tower.landingDepth(pos, new Vec3(0D, -0.3D, 0.1D)));
    }

    @Test
    public void delayedFloorExpiresAfterOneJumpEvenWhenStandingInsideTheTarget() {
        final var tower = new BedrockBridge.Tower();
        final BlockPos floor = new BlockPos(8, 247, 8);
        tower.placed(floor, 4, 0);
        assertEquals(floor, tower.awaitingFloor(15, floor));
        assertEquals(floor, tower.awaitingFloor(16, floor));
        assertEquals(null, tower.awaitingFloor(17, floor));
        tower.confirm();
        assertFalse(tower.canPredict(floor, 18));
    }

    @Test
    public void noTowerPredictionOnDenialRollbackOrNewLevel() {
        final BlockPos cell = new BlockPos(-4, -21, 11);
        final var tower = new BedrockBridge.Tower();
        tower.placed(cell, 1, 0);
        assertEquals(null, tower.awaitingFloor(12, cell.above()));
        assertFalse(tower.canPredict(cell, 12));
        tower.placed(cell, 13, 0);
        assertEquals(cell, tower.awaitingFloor(18, cell.above()));
        tower.confirm();
        assertTrue(tower.canPredict(cell, 23));
        tower.placed(cell.above(), 23, 42);
        tower.acknowledged(44);
        // An ACK alone may carry a rollback to air. Only a solid floor confirms.
        assertFalse(tower.canPredict(cell.above(), 33));
        assertFalse(tower.canPredict(cell, 33));
        assertFalse(new BedrockBridge.Tower().canPredict(cell, 23));
    }

    @Test
    public void verticalRoundingAtFloorsAndCanopiesKeepsTheExactBedrockCoordinate() {
        for (final float top : new float[]{1, 2, 31, 32, 127, 128}) {
            final double feet = top + 1.62F - 1.62F;
            assertTrue(feet < top);
            final double dy = BedrockCollision.verticalAdjustment(feet, feet + 1.8F, top - 1, top);
            assertEquals((double) top, feet + dy);
            assertEquals((float) feet + 1.62F, (float) (feet + dy) + 1.62F);
        }
        final double feet = (float) (64D - 1.8F) + 1.62F - 1.62F;
        assertTrue(feet + 1.8F > 64D);
        assertEquals(64D, feet + 1.8F + BedrockCollision.verticalAdjustment(feet, feet + 1.8F, 64, 65));
        assertEquals(0D, BedrockCollision.verticalAdjustment(63.99998, 65.79998, 63, 64));
        assertEquals(0D, BedrockCollision.verticalAdjustment(63.8, 65.6, 63, 64));
        assertEquals(0D, BedrockCollision.verticalAdjustment(64.01, 65.81, 63, 64));
    }

    @Test
    public void localReplayDoesNotChangeTeleportsOrVerticalImpulses() {
        final var movement = Relative.union(Relative.ROTATION, Relative.DELTA);
        assertTrue(BedrockTerrain.isLocalReplay(-7, movement));
        assertFalse(BedrockTerrain.isLocalReplay(7, movement));
        assertFalse(BedrockTerrain.isLocalReplay(-7, Relative.ROTATION));
        assertFalse(BedrockTerrain.isLocalReplay(-7, Relative.DELTA));
    }

    @Test
    public void sprintJumpAgainstLowLeavesKeepsTheHeadBelowTheCanopy() {
        final var leaves = Blocks.OAK_LEAVES.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        final var canopy = java.util.List.of(leaves.move(0, 66, 0));
        final var player = new AABB(0.2, 64, 0.2, 0.8, 65.8, 0.8);
        final var request = new Vec3(0.16, 0.42, 0.1);
        final var travel = BedrockCollision.clipReplay(player, request, canopy);
        assertEquals(66D, player.move(travel).maxY, 1E-10D);
        assertEquals(new Vec3(0.16, 0, 0.1), BedrockCollision.contactMotion(request, request, travel));
        final var fall = new Vec3(0.16, -0.08, 0.1);
        assertEquals(fall, BedrockCollision.contactMotion(fall, request, travel));
        assertEquals(request, BedrockCollision.clipReplay(player, request, java.util.List.of()));
    }

    @Test
    public void brushPastTreeRetainsTravelAlongTheFaceOnBothAxes() {
        final var player = new AABB(0.2, 64, 0.2, 0.8, 65.8, 0.8);
        for (final boolean alongX : new boolean[]{true, false}) {
            final var trunk = Shapes.block().move(alongX ? 0 : 1, 65, alongX ? 1 : 0);
            final var request = alongX ? new Vec3(0.1, 0.1, 0.4) : new Vec3(0.4, 0.1, 0.1);
            final var travel = BedrockCollision.clipReplay(player, request, java.util.List.of(trunk));
            assertEquals(alongX ? 0.1 : 0.2, travel.x, 1E-10D);
            assertEquals(alongX ? 0.2 : 0.1, travel.z, 1E-10D);
            assertEquals(0.1, travel.y);
        }
    }

    @Test
    public void downhillReplayStopsAtEachRealStepButAllowsFallsOverAir() {
        for (int i = 0; i < 12; i++) {
            final int y = 70 - i;
            final var step = Shapes.block().move(i, y - 1, 0);
            final var player = new AABB(i + 0.1, y + 0.15, 0.2, i + 0.7, y + 1.95, 0.8);
            final var descent = new Vec3(0.22, -0.36, 0);
            final var travel = BedrockCollision.clipReplay(player, descent, java.util.List.of(step));
            assertEquals(y, player.move(travel).minY, 1E-10D);
            assertEquals(new Vec3(0.22, 0, 0), BedrockCollision.contactMotion(descent, descent, travel));
            assertEquals(descent, BedrockCollision.clipReplay(player.move(1, 0, 0), descent, java.util.List.of(step)));
        }
    }

    @Test
    public void thinFlowOnlyCountsAfterContactButSourceWaterKeepsItsStroke() {
        for (int depth = 1; depth <= 7; depth++) {
            final double surface = depth / 9D;
            assertFalse(BedrockTerrain.surfaceContact(false, surface, surface + 0.12D, 0.25D));
            assertTrue(BedrockTerrain.surfaceContact(false, surface, surface - 0.01D, 0.25D));
        }
        assertTrue(BedrockTerrain.surfaceContact(true, 8D / 9D, 1.1D, 0.25D));
        assertFalse(BedrockTerrain.surfaceContact(true, 8D / 9D, 1.1D, 0.05D));
    }

    @Test
    public void undersideCornerRequiresSamePlaneAndNearEdge() {
        final var target = new BlockPos(-3, 65, 8);
        final Vec3 corner = new Vec3(-1.94, 65, 9.04);
        final var next = target.east().south();
        assertTrue(BedrockTerrain.crossedUndersideEdge(target, new BlockHitResult(corner, Direction.DOWN, next, false)));
        assertFalse(BedrockTerrain.crossedUndersideEdge(target, new BlockHitResult(corner, Direction.UP, next, false)));
        assertFalse(BedrockTerrain.crossedUndersideEdge(target, new BlockHitResult(corner.add(0.2, 0, 0), Direction.DOWN, next, false)));
        assertFalse(BedrockTerrain.crossedUndersideEdge(target, new BlockHitResult(corner, Direction.DOWN, next.above(), false)));
        assertFalse(BedrockTerrain.crossedUndersideEdge(target, BlockHitResult.miss(corner, Direction.DOWN, next)));
    }

    @Test
    public void heldTowerPlacementRequiresClearFeetBeforeDescent() {
        final var origin = new BlockPos(8, 246, 8);
        final var top = BedrockBridge.faceHit(origin, Direction.UP);
        final var feet = new AABB(8.2, 247.9, 8.2, 8.8, 249.7, 8.8);
        assertTrue(BedrockBridge.waitForClearance(top, feet, 0.2));
        assertFalse(BedrockBridge.waitForClearance(top, feet.move(0, 0.2, 0), 0.1));
        assertTrue(BedrockBridge.waitForClearance(top, feet.move(0, 0.2, 0), -0.2));
        assertFalse(BedrockBridge.waitForClearance(top, feet.move(1, 0, 0), -0.2));
        assertFalse(BedrockBridge.waitForClearance(BedrockBridge.faceHit(origin, Direction.EAST), feet, 0.2));
    }

    @Test
    public void jumpReachRequiresRecentNearbyGround() {
        final var origin = new BlockPos(8, 246, 8);
        final var jump = new Vec3(9.8, 248.252, 8.5);
        assertTrue(BedrockBridge.jumpingFromEdge(origin, jump, 6));
        assertFalse(BedrockBridge.jumpingFromEdge(null, jump, 6));
        assertFalse(BedrockBridge.jumpingFromEdge(origin, jump, 13));
        assertFalse(BedrockBridge.jumpingFromEdge(origin, jump.add(0, 1, 0), 6));
        assertFalse(BedrockBridge.jumpingFromEdge(origin, jump.add(4, 0, 0), 6));
    }

    @Test
    public void rainStopsAtTheHigherOfTheNetworkSurfaceAndSolidRoof() {
        assertEquals(-37, BedrockTerrain.rainSurface(-65, -36));
        assertEquals(246, BedrockTerrain.rainSurface(240, 247));
        assertEquals(247, BedrockTerrain.rainSurface(247, 245));
        assertEquals(240, BedrockTerrain.rainSurface(240, Integer.MIN_VALUE));
    }

    @Test
    public void completedMiningPredictsOnlyAfterTheLastTickAndKeepsHostOwnedState() {
        final BlockPos target = new BlockPos(4, 65, -2);
        final AABB player = new AABB(2.2, 64, -1.8, 2.8, 65.8, -1.2);
        final var stone = Blocks.STONE.defaultBlockState();
        assertFalse(BedrockTerrain.predictCompletedBreak(0.99F, stone, target, player));
        assertTrue(BedrockTerrain.predictCompletedBreak(1F, stone, target, player));
        assertTrue(BedrockTerrain.predictCompletedBreak(1.05F, Blocks.NETHERRACK.defaultBlockState(), target, player));
        assertFalse(BedrockTerrain.predictCompletedBreak(1F, Blocks.CHEST.defaultBlockState(), target, player));
        assertFalse(BedrockTerrain.predictCompletedBreak(1F, Blocks.WATER.defaultBlockState(), target, player));
        assertFalse(BedrockTerrain.predictCompletedBreak(1F, stone, target, player.move(2, 2, 0)));
        assertFalse(BedrockTerrain.predictCompletedBreak(1F, stone, target, player.move(1.25, 2, 0)));
        assertTrue(BedrockTerrain.predictCompletedBreak(1F, stone, target, player.move(1, 2, 0)));
    }

    @Test
    public void miningSeamIncludesOnlyNearbySidewaysFaceChanges() {
        final BlockPos target = new BlockPos(-3, 64, 8);
        final Vec3 side = new Vec3(-3, 64.5, 7.9);
        assertTrue(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(side, Direction.WEST, target.north(), false)));
        assertTrue(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(new Vec3(-1.75, 65, 8.5), Direction.UP, target.east(), false)));
        assertFalse(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(new Vec3(-1.7, 65, 8.5), Direction.UP, target.east(), false)));
        assertFalse(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(side, Direction.SOUTH, target.north(), false)));
        assertFalse(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(side, Direction.WEST, target.above(), false)));
        assertFalse(BedrockTerrain.crossedMiningSeam(target, new BlockHitResult(side, Direction.WEST, target, false)));
        assertFalse(BedrockTerrain.crossedMiningSeam(target, BlockHitResult.miss(side, Direction.WEST, target.north())));
    }

    @Test
    public void waterInterpolationExcludesTeleportsImpulsesAndLargeCorrections() {
        final var unchanged = Relative.union(Relative.ROTATION, Relative.DELTA);
        final Vec3 offset = new Vec3(0.01, -0.05, 0);
        assertTrue(BedrockTerrain.interpolateWaterCorrection(-2, unchanged, Vec3.ZERO, offset));
        assertFalse(BedrockTerrain.interpolateWaterCorrection(2, unchanged, Vec3.ZERO, offset));
        assertFalse(BedrockTerrain.interpolateWaterCorrection(-2, Relative.ROTATION, Vec3.ZERO, offset));
        assertFalse(BedrockTerrain.interpolateWaterCorrection(-2, unchanged, Vec3.ZERO, offset.scale(2)));
        assertFalse(BedrockTerrain.interpolateWaterCorrection(-2, unchanged, Vec3.ZERO, Vec3.ZERO));
    }

    @Test
    public void onlySingleArmPanesEndAtTheCentre() {
        for (var block : new Block[]{Blocks.IRON_BARS, Blocks.GLASS_PANE}) {
            final var post = block.defaultBlockState();
            final var original = Shapes.block();
            assertSame(original, BedrockCollision.paneCollision(post, original));
            for (var direction : Direction.Plane.HORIZONTAL) {
                final var end = post.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction), true);
                final var shape = BedrockCollision.paneCollision(end, original);
                final var axis = direction.getAxis();
                assertEquals(direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0.5D : 0D, shape.min(axis));
                assertEquals(direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1D : 0.5D, shape.max(axis));
                final var panel = end.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction.getOpposite()), true);
                assertSame(original, BedrockCollision.paneCollision(panel, original));
            }
        }
    }

    @Test
    public void blockContactResolvesOnlyFloatRoundingWithinTheSameWirePosition() {
        final double radius = 0.6F / 2D;
        for (double face : new double[]{303D, 303.4375D, 303.5D, 303.8125D}) {
            final double center = (float) (face - radius);
            assertTrue(center + radius > face);
            final double shift = BedrockCollision.faceAdjustment(center, center - radius, center + radius, face, face + 1D);
            assertEquals(face, center + shift + radius, 1E-10D);
            assertEquals((float) center, (float) (center + shift));
            assertEquals(-shift, BedrockCollision.faceAdjustment(-center, -center - radius, -center + radius, -face - 1D, -face));
        }
        assertEquals(0D, BedrockCollision.faceAdjustment(302.701D, 302.401D, 303.001D, 303D, 304D));
        assertEquals(0D, BedrockCollision.faceAdjustment(302.6D, 302.3D, 302.9D, 303D, 304D));
        assertEquals(0D, BedrockCollision.faceAdjustment(303D, 302.7D, 303.3D, 303D, 304D));
    }

    @Test
    public void bambooUsesTheBedrockColumnOffsetAtEveryHeight() {
        final var base = new BlockPos(143, 241, 98);
        final Vec3 offset = BedrockTerrain.bambooOffset(base);
        assertEquals(offset, BedrockTerrain.bambooOffset(base.above(3)));
        assertEquals(0D, offset.y());
        // Contact points measured by approaching the same thick stalk from each side.
        assertEquals(143.18333D, base.getX() + offset.x + 8D / 16D - 0.3D, 0.00002D);
        assertEquals(143.97084D, base.getX() + offset.x + 11D / 16D + 0.3D, 0.00002D);
        assertEquals(98.28333D, base.getZ() + offset.z + 8D / 16D - 0.3D, 0.00002D);
        assertEquals(99.07084D, base.getZ() + offset.z + 11D / 16D + 0.3D, 0.00002D);
        assertEquals(-0.25D, BedrockTerrain.bambooOffset(base.east()).x);
    }

    @Test
    public void rejectedSupportFallbackEndsWhenTheFeetLeaveTheLedge() {
        final var start = new BlockPos(2, 64, 0);
        final var hit = BedrockBridge.faceHit(start, Direction.SOUTH);
        final var feet = new AABB(2.2, 65, 0.99, 2.8, 66.8, 1.59);
        assertTrue(BedrockBridge.overlapsLastSupport(hit, start.south(), feet, Direction.SOUTH, 4));
        assertFalse(BedrockBridge.overlapsLastSupport(hit, start.south(), feet.move(0, 0, 0.02), Direction.SOUTH, 4));
        assertFalse(BedrockBridge.overlapsLastSupport(hit, start.south(), feet.move(0, 0.1, 0), Direction.SOUTH, 4));
        assertFalse(BedrockBridge.overlapsLastSupport(hit, start.east(), feet, Direction.SOUTH, 4));
        assertFalse(BedrockBridge.overlapsLastSupport(hit, start.south(), feet, Direction.SOUTH, 9));
    }

    @Test
    public void heldBridgeOnlyWaitsWhileCrossingTheLastPlacedBlock() {
        final BlockPos start = new BlockPos(1, 64, 1);
        final var last = BedrockBridge.faceHit(start, Direction.SOUTH);
        final var top = BedrockBridge.faceHit(start.south(), Direction.UP);
        assertTrue(BedrockBridge.crossingLastPlacement(last, top, 4, Direction.SOUTH, true));
        assertFalse(BedrockBridge.crossingLastPlacement(null, top, 4, Direction.SOUTH, true));
        assertFalse(BedrockBridge.crossingLastPlacement(last, top, 9, Direction.SOUTH, true));
        assertFalse(BedrockBridge.crossingLastPlacement(last, top, 4, Direction.SOUTH, false));
        assertFalse(BedrockBridge.crossingLastPlacement(last, top, 4, Direction.NORTH, true));
        assertTrue(BedrockBridge.crossingLastPlacement(last, BedrockBridge.faceHit(start, Direction.UP), 4, Direction.SOUTH, true));
        assertFalse(BedrockBridge.crossingLastPlacement(last, BedrockBridge.faceHit(start.east(), Direction.UP), 4, Direction.SOUTH, true));
    }

    @Test
    public void bridgeUsesTheSupportFaceEvenWhenThePlayersCentreIsPastIt() {
        final BlockPos support = new BlockPos(-12, 64, 30);
        final Vec3 middle = Vec3.atCenterOf(support).add(0, 0.5, 0);
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            final var hit = BedrockBridge.faceHit(support, side);
            assertEquals(support, hit.getBlockPos());
            assertEquals(side, hit.getDirection());
            assertEquals(Vec3.atCenterOf(support).relative(side, 0.5), hit.getLocation());
            final Vec3 forward = Vec3.ZERO.relative(side, 0.16);
            final Vec3 overhang = middle.relative(side, 0.65);
            assertTrue(BedrockBridge.approachingEdge(hit, overhang, forward, false));
            assertTrue(BedrockBridge.approachingEdge(hit, middle.relative(side, 0.35), forward, false));
            assertTrue(BedrockBridge.approachingEdge(hit, middle.relative(side, 0.08), forward, false));
            assertFalse(BedrockBridge.approachingEdge(hit, middle.relative(side, 0.08), forward.scale(0.25), false));
            assertFalse(BedrockBridge.approachingEdge(hit, middle, forward, false));
            assertTrue(BedrockBridge.approachingEdge(hit, middle, forward, true));
            assertFalse(BedrockBridge.approachingEdge(hit, middle, Vec3.ZERO, true));
            assertFalse(BedrockBridge.approachingEdge(hit, overhang, Vec3.ZERO, false));
            assertFalse(BedrockBridge.approachingEdge(hit, overhang, forward.scale(-1), false));
        }
    }

    @Test
    public void fistTargetsTheMiddleOfEitherFlameButLeavesOtherOutlinesAlone() {
        final var eye = new Vec3(0.5, 0.5, -2);
        final var end = new Vec3(0.5, 0.5, 2);
        final var ray = BedrockTerrain.fistRay(eye, end, CollisionContext.empty());
        for (final var block : new Block[]{Blocks.FIRE, Blocks.SOUL_FIRE}) {
            final var shape = ray.getBlockShape(block.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            assertEquals(BlockPos.ZERO, shape.clip(eye, end, BlockPos.ZERO).getBlockPos());
        }
        assertTrue(ray.getBlockShape(Blocks.AIR.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
        final var slab = Blocks.STONE_SLAB.defaultBlockState();
        assertEquals(slab.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
            ray.getBlockShape(slab, EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    @Test
    public void sneakSpeedAppliesOnTheFirstStepAndAcrossBothAxes() {
        for (final double speed : new double[]{0.3D, 0.45D, 0.6D, 0.75D}) {
            final double limit = 0.98F * speed;
            final Vec3 firstStep = BedrockTerrain.horizontalInput(new Vec3(0D, 0D, 0.98F), speed);
            assertEquals(limit, firstStep.z, 1E-6);
            final Vec3 diagonal = BedrockTerrain.horizontalInput(new Vec3(-limit, 0.2D, limit), speed);
            assertEquals(firstStep.z, diagonal.horizontalDistance(), 1E-6);
            assertEquals(-diagonal.x, diagonal.z);
            assertEquals(0.2D, diagonal.y);
            final Vec3 slower = new Vec3(0.1D, 0D, -0.1D);
            assertEquals(slower, BedrockTerrain.horizontalInput(slower, speed));
        }
    }

    @Test
    public void diagonalSprintLeavesTheFullBlockOnTheSameTickAsBedrock() {
        final var input = BedrockTerrain.horizontalInput(new Vec3(Math.sqrt(0.5), 0D, Math.sqrt(0.5)));
        assertEquals(0.98D, input.horizontalDistance(), 1E-6);
        assertEquals(input.x, input.z);
        // A full block ends at x=106. The last 0.3 blocks still support the player's feet.
        double x = 103.517D;
        double speed = 0D;
        for (int tick = 1; tick <= 12; tick++) {
            speed += 0.13D * input.horizontalDistance() * Math.cos(Math.toRadians(7));
            x += speed;
            speed *= 0.546D;
            assertEquals(tick == 12, x > 106.3D);
        }
        for (final var reduced : new Vec3[]{Vec3.ZERO, new Vec3(0D, 0D, 0.98F), new Vec3(0.2D, 0D, 0.2D)}) {
            assertEquals(reduced, BedrockTerrain.horizontalInput(reduced));
        }
    }

    @Test
    public void creativeHoverBrakesWithoutCancellingMomentum() {
        final var velocity = new Vec3(0.446D, 0.225D, -0.2D);
        final var braked = BedrockTerrain.flightAfterTravel(velocity, false, false);
        assertEquals(0.16725D, braked.x, 1E-6);
        assertEquals(velocity.y, braked.y);
        assertEquals(-0.075D, braked.z, 1E-6);
        assertEquals(0.084375D, BedrockTerrain.flightVerticalMotion(velocity.y, Input.EMPTY), 1E-6);
        final Input forward = new Input(true, false, false, false, false, false, false);
        assertEquals(velocity.y, BedrockTerrain.flightVerticalMotion(velocity.y, forward));
        assertEquals(-0.33D, BedrockTerrain.flightVerticalMotion(-0.33D, forward));
    }

    @Test
    public void creativeFlightDistinguishesWallSlidesFromAFullStop() {
        // The wall clips X while the player is steering into the ceiling. Only the
        // horizontal change in direction determines whether sprint continues.
        final Vec3 diagonal = new Vec3(-0.069296D, 0.15D, 0.78585D);
        assertTrue(BedrockTerrain.glancingCollision(diagonal, new Vec3(0D, 0D, diagonal.z)));
        assertFalse(BedrockTerrain.glancingCollision(diagonal, new Vec3(diagonal.x, 0D, 0D)));
        assertFalse(BedrockTerrain.glancingCollision(diagonal, Vec3.ZERO));
    }

    @Test
    public void creativeFlightStopsAtTheCeilingAndCanReverseImmediately() {
        final Vec3 rising = new Vec3(0.42D, 0.225D, -0.2D);
        assertEquals(rising, BedrockTerrain.flightAfterTravel(rising, false, true));
        final Vec3 sliding = BedrockTerrain.flightAfterTravel(rising, true, true);
        assertEquals(new Vec3(rising.x, 0D, rising.z), sliding);
        final Input descend = new Input(false, false, false, false, false, true, false);
        assertEquals(-0.22D, BedrockTerrain.flightVerticalMotion(sliding.y - 0.15D, descend), 1E-6);
        final Vec3 stopped = BedrockTerrain.flightAfterTravel(new Vec3(0.4D, -0.33D, 0D), true, false);
        assertEquals(0.15D, stopped.x, 1E-6);
        assertEquals(0D, stopped.y, 1E-6);
    }

    @Test
    public void creativeDescentMatchesHostDragWithoutSlowingAscent() {
        final Input descend = new Input(true, false, false, false, false, true, false);
        double velocity = 0D;
        for (int i = 0; i < 40; i++) {
            velocity = BedrockTerrain.flightVerticalMotion(velocity - 0.15D, descend) * 0.6D;
        }
        assertEquals(-0.33D, velocity, 1E-6);
        assertEquals(-0.07425D, BedrockTerrain.flightVerticalMotion(velocity, Input.EMPTY) * 0.6D, 1E-6);
        final Input both = new Input(false, false, false, false, true, true, false);
        assertEquals(-0.1D, BedrockTerrain.flightVerticalMotion(-0.1D, both));
    }

    @Test
    public void soulSandSlowsGroundInputWithoutScalingTheSprintJumpImpulse() {
        final float walk = BedrockTerrain.soulSandAcceleration(0.1F, 0, 0F);
        final float sprint = BedrockTerrain.soulSandAcceleration(0.13F, 0, 0F);
        assertEquals(0.053312F, walk * 0.98F, 1.0E-6F);
        assertEquals(0.2693056F, 0.2F + sprint * 0.98F, 1.0E-6F);
        assertEquals(0.13F, BedrockTerrain.soulSandAcceleration(0.13F, 0, 1F));
        assertEquals(0.1615F, BedrockTerrain.soulSandAcceleration(0.1615F, 3, 0F));
    }

    @Test
    public void soulSandUsesTheCentreOfTheFeetEvenWhenStoneStillSupportsOneEdge() {
        assertEquals(new BlockPos(-1, 64, 3), BedrockTerrain.groundBelowCentre(new Vec3(-0.01, 65, 3.5)));
        assertEquals(new BlockPos(0, 64, 3), BedrockTerrain.groundBelowCentre(new Vec3(0.01, 65, 3.5)));
        assertEquals(new BlockPos(0, 64, 3), BedrockTerrain.groundBelowCentre(new Vec3(0.5, 64.875, 3.5)));
    }

    @Test
    public void slidingSprintJumpTracksLateralMotionThroughLandingAndTakeoff() {
        final Input held = new Input(true, false, false, false, true, false, true);
        // Host traces before drag. A 55-degree approach clips X then slides along Z on landing.
        assertTrue(BedrockTerrain.slidingSprintJump(held, BedrockTerrain.glancingCollision(
            new Vec3(0.1775, -0.15234, 0.00276), new Vec3(0.12830, -0.15234, 0.00276))));
        assertTrue(BedrockTerrain.glancingCollision(new Vec3(0.01461, -0.22769, 0.02338), new Vec3(0, -0.0244, 0.02338)));
        // A 15-degree slide continues, while a six-degree takeoff with almost the same
        // lateral speed turns too far. The old fixed speed threshold could not separate them.
        assertTrue(BedrockTerrain.glancingCollision(new Vec3(0.02461, -0.3739, -0.02495), new Vec3(0, -0.3739, -0.02495)));
        assertFalse(BedrockTerrain.glancingCollision(new Vec3(0.02534, 0.3332, 0.02471), new Vec3(0, 0.3332, 0.02471)));
        assertFalse(BedrockTerrain.glancingCollision(new Vec3(0.02509, -0.3739, -0.01673), new Vec3(0, -0.3739, -0.01673)));
        assertFalse(BedrockTerrain.glancingCollision(new Vec3(0.02542, 0.2481, 0.02061), new Vec3(0, 0.2481, 0.02061)));
        assertTrue(BedrockTerrain.glancingCollision(new Vec3(0.0608, 0.3332, -0.02), new Vec3(0.0608, 0.3332, 0)));
        assertFalse(BedrockTerrain.glancingCollision(new Vec3(0.02, 0, 0.03), new Vec3(0.02, 0, 0)));
    }

    @Test
    public void footOverlapGraceEndsAfterOneClimbOrOnInputRelease() {
        final Input held = new Input(true, false, false, false, true, false, true);
        assertTrue(BedrockTerrain.canJumpClearOfOverlap(held, 0));
        assertTrue(BedrockTerrain.canJumpClearOfOverlap(held, 4));
        assertFalse(BedrockTerrain.canJumpClearOfOverlap(held, 5));
        assertFalse(BedrockTerrain.canJumpClearOfOverlap(BedrockTerrain.withoutJump(held), 1));
        assertFalse(BedrockTerrain.canJumpClearOfOverlap(new Input(true, false, false, false, true, false, false), 1));
        assertFalse(BedrockTerrain.canJumpClearOfOverlap(new Input(true, false, false, false, true, true, true), 1));
        assertFalse(BedrockTerrain.canJumpClearOfOverlap(new Input(false, true, false, false, true, false, true), 1));
    }

    @Test
    public void slidingSprintJumpRejectsStoppedAndReversedTravel() {
        final Vec3 approach = new Vec3(0.25, -0.33, 0);
        assertFalse(BedrockTerrain.glancingCollision(approach, new Vec3(0, -0.33, 0)));
        assertFalse(BedrockTerrain.glancingCollision(Vec3.ZERO, approach));
        assertFalse(BedrockTerrain.glancingCollision(approach, approach.scale(-1)));
        assertTrue(BedrockTerrain.glancingCollision(approach, new Vec3(0.01, 0, 0)));
    }

    @Test
    public void slidingSprintJumpRequiresHeldForwardSprintAndJump() {
        final Input diagonal = new Input(true, false, true, false, true, false, true);
        assertTrue(BedrockTerrain.slidingSprintJump(diagonal, true));
        assertFalse(BedrockTerrain.slidingSprintJump(diagonal, false));
        assertFalse(BedrockTerrain.slidingSprintJump(BedrockTerrain.withoutJump(diagonal), true));
        assertFalse(BedrockTerrain.slidingSprintJump(new Input(true, false, false, false, true, false, false), true));
        assertFalse(BedrockTerrain.slidingSprintJump(new Input(false, false, true, false, true, false, true), true));
        assertFalse(BedrockTerrain.slidingSprintJump(new Input(true, true, false, false, true, false, true), true));
        assertFalse(BedrockTerrain.slidingSprintJump(new Input(true, false, false, false, true, true, true), true));
    }

    @Test
    public void surfaceDelayCountsAirTimeAndResetsOnRelease() {
        int delay = BedrockTerrain.surfaceDelay(0, true, true);
        for (int tick = 25; tick <= 34; tick++) {
            assertTrue(delay > 0);
            delay = BedrockTerrain.surfaceDelay(delay, false, true);
        }
        assertEquals(0, delay);
        assertEquals(0, BedrockTerrain.surfaceDelay(delay, false, true));
        assertEquals(0, BedrockTerrain.surfaceDelay(9, false, false));
        assertEquals(0, BedrockTerrain.surfaceDelay(8, true, false));
        assertEquals(10, BedrockTerrain.surfaceDelay(3, true, true));
    }

    @Test
    public void forwardStrokeIncludesAngledExitsAndRespectsSneakAndRelease() {
        final Input held = new Input(true, false, true, false, true, false, true);
        assertTrue(BedrockTerrain.forwardStroke(held));
        assertFalse(BedrockTerrain.forwardStroke(BedrockTerrain.withoutJump(held)));
        assertFalse(BedrockTerrain.forwardStroke(new Input(true, true, false, false, true, false, true)));
        assertFalse(BedrockTerrain.forwardStroke(new Input(true, false, false, false, true, true, true)));
        assertFalse(BedrockTerrain.forwardStroke(new Input(false, false, false, false, true, false, true)));
    }

    @Test
    public void steepSurfacingAndStationaryBobbingSkipTheBankImpulse() {
        final Input stroke = new Input(true, false, false, false, true, false, false);
        assertTrue(BedrockTerrain.approachingBank(stroke, 0D));
        assertFalse(BedrockTerrain.approachingBank(stroke, Math.sin(Math.toRadians(70))));
        assertFalse(BedrockTerrain.approachingBank(stroke, -0.9D));
        assertFalse(BedrockTerrain.approachingBank(BedrockTerrain.withoutJump(stroke), 0D));
        assertFalse(BedrockTerrain.approachingBank(new Input(false, false, false, false, true, false, false), 0D));
    }

    @Test
    public void heldStrokeClearsTheSurfaceWithoutChangingSubmergedDepth() {
        final float source = 8F / 9F;
        assertEquals(source, BedrockTerrain.jumpingWaterHeight(source, 0.58528D));
        assertEquals(source, BedrockTerrain.jumpingWaterHeight(source, 0.6D));
        assertTrue(BedrockTerrain.jumpingWaterHeight(source, 0.65668D) < 0.65668D);
        assertEquals(1F, BedrockTerrain.jumpingWaterHeight(1F, 0.725D));
    }

    @Test
    public void waterContactChecksTheInsetFluidProbeAtTheSurfaceBoundary() {
        final float source = 8F / 9F;
        final AABB body = new AABB(0, 203.59986, 0, 0.6, 205.39986, 0.6);
        final double probe = body.deflate(0.001D).minY - 203;
        assertTrue(BedrockTerrain.jumpingWaterHeight(source, probe, false) < probe);
        assertEquals(source, BedrockTerrain.jumpingWaterHeight(source, probe - 0.009D, false));
    }

    @Test
    public void finalSwimmingStrokeKeepsWaterDragAsTheStandingProbeClears() {
        final float source = 8F / 9F;
        assertEquals(source, BedrockTerrain.jumpingWaterHeight(source, 0.63506, true));
        assertTrue(BedrockTerrain.jumpingWaterHeight(source, 0.63506, false) < 0.63506);
        assertTrue(BedrockTerrain.jumpingWaterHeight(source, 0.68166, true) < 0.68166);
        assertEquals(1F, BedrockTerrain.jumpingWaterHeight(1F, 0.835, true));
        assertFalse(BedrockTerrain.finishingStroke(0.59));
        assertTrue(BedrockTerrain.finishingStroke(0.63506));
        assertFalse(BedrockTerrain.finishingStroke(0.68166));
    }

    @Test
    public void bankContactRequiresCrossingBackIntoTheSurfaceLayer() {
        assertTrue(BedrockTerrain.reenteringWater(0.69136D, 0.45299D));
        assertFalse(BedrockTerrain.reenteringWater(0.85459D, 0.69136D));
        assertFalse(BedrockTerrain.reenteringWater(0.45299D, 0.493D));
        assertFalse(BedrockTerrain.reenteringWater(0.45299D, 0.25D));
        assertFalse(BedrockTerrain.reenteringWater(1.25D, 0.4D));
    }

    @Test
    public void descendingLadderMatchesHostDragAndReversesOnJump() {
        double velocity = 0D;
        double descent = 0D;
        for (int tick = 0; tick < 40; tick++) {
            double step = Math.max(velocity, BedrockTerrain.ladderVerticalLimit(false));
            descent += step;
            velocity = (step - 0.08D) * 0.98D;
        }
        assertEquals(-7.633632D, descent, 1E-6);
        assertEquals(-0.2744D, velocity, 1E-6);
        assertEquals(0.2D, Math.max(velocity, BedrockTerrain.ladderVerticalLimit(true)), 1E-6);
        assertEquals(0.42D, Math.max(0.42D, BedrockTerrain.ladderVerticalLimit(true)));
    }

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
