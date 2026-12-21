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

import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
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

    // Historical corrections are replayed on top of newer movement. A valid
    // offset at the old tick can now put the head in leaves or feet under a step.
    public static void resolveReplay(final LocalPlayer player, final Vec3 before) {
        final Vec3 requested = player.position().subtract(before);
        if (player.noPhysics || player.getAbilities().flying || player.isFallFlying()
            || requested.lengthSqr() == 0D) return;

        final var level = player.level();
        if (requested.lengthSqr() > 1D) {
            // Removing a predicted floor mid-jump can replay a downward
            // correction into the real block underneath. Clip to that face.
            final var tower = ((IBlockStatePredictionHandler) ((ClientLevel) level).getBlockStatePredictionHandler()).viaFabricPlus$tower();
            if (!tower.crossesRejectedSupport(before, requested, player.tickCount)) return;
        }
        final AABB end = player.getBoundingBox();
        if (level.noBlockCollision(player, end)) return;
        final AABB start = end.move(requested.reverse());
        if (!level.noBlockCollision(player, start)) return;

        final var blocks = level.getBlockCollisions(player, start.expandTowards(requested));
        final Vec3 travel = clipReplay(start, requested, blocks);
        if (travel.equals(requested) || !level.noBlockCollision(player, start.move(travel))) return;
        player.setPos(before.add(travel));
        player.setOldPosAndRot(player.position(), player.yRotO, player.xRotO);
        player.setDeltaMovement(contactMotion(player.getDeltaMovement(), requested, travel));
    }

    static Vec3 clipReplay(AABB box, final Vec3 requested, final Iterable<VoxelShape> blocks) {
        // Follow Java's normal Y-first order, then the larger horizontal axis.
        final double y = Shapes.collide(Direction.Axis.Y, box, blocks, requested.y);
        box = box.move(0D, y, 0D);
        final boolean zFirst = Math.abs(requested.z) > Math.abs(requested.x);
        double z = requested.z;
        if (zFirst) {
            z = Shapes.collide(Direction.Axis.Z, box, blocks, z);
            box = box.move(0D, 0D, z);
        }
        final double x = Shapes.collide(Direction.Axis.X, box, blocks, requested.x);
        if (!zFirst) z = Shapes.collide(Direction.Axis.Z, box.move(x, 0D, 0D), blocks, z);
        return new Vec3(x, y, z);
    }

    static Vec3 contactMotion(final Vec3 motion, final Vec3 requested, final Vec3 travel) {
        // Only stop momentum into the face. Leave sliding and motion away intact.
        final Vec3 blocked = requested.subtract(travel);
        return new Vec3(blocked.x * motion.x > 0 ? 0 : motion.x,
            blocked.y * motion.y > 0 ? 0 : motion.y, blocked.z * motion.z > 0 ? 0 : motion.z);
    }

    public static void alignToBlockFaces(final LocalPlayer player) {
        // A Bedrock float can round just inside a block. Java treats an existing
        // overlap as passable, so the next input can go straight through a pane.
        final AABB box = player.getBoundingBox();
        double dx = 0D;
        double dy = 0D;
        double dz = 0D;
        for (VoxelShape shape : player.level().getBlockCollisions(player, box)) {
            for (AABB face : shape.toAabbs()) {
                if (!box.intersects(face)) continue;
                final double x = faceAdjustment(player.getX(), box.minX, box.maxX, face.minX, face.maxX);
                final double y = player.isSleeping() ? 0D : verticalAdjustment(box.minY, box.maxY, face.minY, face.maxY);
                final double z = faceAdjustment(player.getZ(), box.minZ, box.maxZ, face.minZ, face.maxZ);
                if (Math.abs(x) > Math.abs(dx)) dx = x;
                if (Math.abs(y) > Math.abs(dy)) dy = y;
                if (Math.abs(z) > Math.abs(dz)) dz = z;
            }
        }
        if ((dx != 0D || dy != 0D || dz != 0D) && player.level().noCollision(player, box.move(dx, dy, dz))) {
            player.setPos(player.getX() + dx, player.getY() + dy, player.getZ() + dz);
        }
    }

    static double verticalAdjustment(final double feet, final double head, final double low, final double high) {
        if (feet >= high || head <= low) return 0D;
        final double adjustment = feet < low ? low - head : high - feet;
        // ClientPlayerEntity converts feet to a float before adding the awake
        // Bedrock eye offset. The inverse can put Y=127 just inside the floor.
        if (Math.abs(adjustment) > 0.00005D || (float) (feet + adjustment) + 1.62F != (float) feet + 1.62F) {
            return 0D;
        }
        return adjustment;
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
