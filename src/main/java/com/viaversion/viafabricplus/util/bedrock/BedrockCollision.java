/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.viaversion.viafabricplus.util.bedrock;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BedrockCollision {

    private static final VoxelShape NORTH = Block.box(7, 0, 0, 9, 16, 8);
    private static final VoxelShape SOUTH = Block.box(7, 0, 8, 9, 16, 16);
    private static final VoxelShape WEST = Block.box(0, 0, 7, 8, 16, 9);
    private static final VoxelShape EAST = Block.box(8, 0, 7, 16, 16, 9);

    private BedrockCollision() {
    }

    public static VoxelShape paneCollision(final BlockState state, final VoxelShape original) {
        // A single arm ends at the centre, without Java's extra 1/16 post.
        final boolean north = state.getValue(CrossCollisionBlock.NORTH);
        final boolean south = state.getValue(CrossCollisionBlock.SOUTH);
        final boolean west = state.getValue(CrossCollisionBlock.WEST);
        final boolean east = state.getValue(CrossCollisionBlock.EAST);
        if (!west && !east && north != south) return north ? NORTH : SOUTH;
        if (!north && !south && west != east) return west ? WEST : EAST;
        return original;
    }

    public static double replayedFeet(final LocalPlayer player, final double x, final double y, final double z) {
        final double fall = y - player.getY();
        if (fall >= 0D || fall < -1D) return y;
        final AABB start = player.getBoundingBox().move(x - player.getX(), 0D, z - player.getZ());
        final AABB end = start.move(0D, fall, 0D);
        final double allowed = clipFall(start, fall, player.level().getBlockCollisions(player, end));
        if (allowed == fall || !player.level().noCollision(player, start.move(0D, allowed, 0D))) return y;
        return player.getY() + allowed;
    }

    static double clipFall(final AABB start, final double fall, final Iterable<VoxelShape> blocks) {
        double allowed = fall;
        for (final VoxelShape block : blocks) {
            allowed = block.collide(Direction.Axis.Y, start, allowed);
        }
        return allowed;
    }

    public static void alignToBlockFaces(final LocalPlayer player) {
        // A Bedrock float can round just inside a block. Java treats an existing
        // overlap as passable, so the next input can go straight through a pane.
        final AABB box = player.getBoundingBox();
        double dx = 0D;
        double dz = 0D;
        for (VoxelShape shape : player.level().getBlockCollisions(player, box)) {
            for (AABB face : shape.toAabbs()) {
                if (!box.intersects(face)) continue;
                final double x = faceAdjustment(player.getX(), box.minX, box.maxX, face.minX, face.maxX);
                final double z = faceAdjustment(player.getZ(), box.minZ, box.maxZ, face.minZ, face.maxZ);
                if (Math.abs(x) > Math.abs(dx)) dx = x;
                if (Math.abs(z) > Math.abs(dz)) dz = z;
            }
        }
        if ((dx != 0D || dz != 0D) && player.level().noCollision(player, box.move(dx, 0D, dz))) {
            player.setPos(player.getX() + dx, player.getY(), player.getZ() + dz);
        }
    }

    static double faceAdjustment(final double center, final double min, final double max, final double low, final double high) {
        final double adjustment = center < low ? low - max : high - min;
        // Only resolve tiny overlaps that round-trip to the exact host coordinate.
        if (min >= high || max <= low || Math.abs(adjustment) > 0.001D || (float) (center + adjustment) != (float) center) {
            return 0D;
        }
        return adjustment;
    }

}
