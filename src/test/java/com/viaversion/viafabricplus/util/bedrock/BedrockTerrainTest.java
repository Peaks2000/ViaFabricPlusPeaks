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

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class BedrockTerrainTest {

    @Test
    public void fistTargetsTheMiddleOfEitherFlameButLeavesOtherOutlinesAlone() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final var eye = new Vec3(0.5, 0.5, -2);
        final var end = new Vec3(0.5, 0.5, 2);
        final var ray = BedrockTerrain.fistRay(eye, end, CollisionContext.empty());
        for (final var block : new net.minecraft.world.level.block.Block[]{Blocks.FIRE, Blocks.SOUL_FIRE}) {
            final var shape = ray.getBlockShape(block.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            assertEquals(BlockPos.ZERO, shape.clip(eye, end, BlockPos.ZERO).getBlockPos());
        }
        assertTrue(ray.getBlockShape(Blocks.AIR.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
        final var slab = Blocks.STONE_SLAB.defaultBlockState();
        assertEquals(slab.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
            ray.getBlockShape(slab, EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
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
        assertEquals(0.225D, BedrockTerrain.flightVerticalMotion(0.225D, Input.EMPTY));
        final Input both = new Input(false, false, false, false, true, true, false);
        assertEquals(-0.1D, BedrockTerrain.flightVerticalMotion(-0.1D, both));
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
