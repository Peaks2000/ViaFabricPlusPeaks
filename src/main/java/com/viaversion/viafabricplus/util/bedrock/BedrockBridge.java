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

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BedrockBridge {

    private BedrockBridge() {
    }

    public static BlockHitResult faceHit(final BlockPos support, final Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(support).relative(side, 0.5D), side, support, false);
    }

    public static boolean overlapsLastSupport(final BlockHitResult last, final BlockPos missing, final AABB bounds,
                                              final Direction forward, final int ticks) {
        final BlockPos support = last.getBlockPos();
        return ticks >= 0 && ticks <= 8 && last.getDirection() == forward && support.relative(forward).equals(missing)
            && Math.abs(bounds.minY - support.getY() - 1) < 0.001D
            && bounds.maxX > support.getX() && bounds.minX < support.getX() + 1
            && bounds.maxZ > support.getZ() && bounds.minZ < support.getZ() + 1;
    }

    public static Direction exposedSide(final BlockPos support, final Direction facing, final Vec3 feet, final Vec3 movement) {
        // While walking diagonally the centre can leave the side of the bridge
        // before reaching its front. Use the edge actually being crossed.
        if (facing.getAxis() == Direction.Axis.X) {
            if (feet.z < support.getZ() && movement.z < 0) return Direction.NORTH;
            if (feet.z >= support.getZ() + 1 && movement.z > 0) return Direction.SOUTH;
        } else {
            if (feet.x < support.getX() && movement.x < 0) return Direction.WEST;
            if (feet.x >= support.getX() + 1 && movement.x > 0) return Direction.EAST;
        }
        return facing;
    }

    public static @Nullable BlockPos jumpSupport(final BlockHitResult last, final AABB feet, final Direction forward, final int ticks) {
        if (ticks < 0 || ticks > 5 || last.getDirection() != forward) return null;
        final BlockPos block = last.getBlockPos().relative(forward);
        final double height = feet.minY - (block.getY() + 1D);
        if (height < 0 || height > 1.26D || feet.maxX <= block.getX() || feet.minX >= block.getX() + 1
            || feet.maxZ <= block.getZ() || feet.minZ >= block.getZ() + 1) return null;
        return block;
    }

    public static boolean crossingLastPlacement(final @Nullable BlockHitResult last, final BlockHitResult current,
                                                final int ticks, final Direction forward, final boolean movingForward) {
        return movingForward && last != null && ticks >= 0 && ticks <= 8 && last.getDirection() == forward
            && current.getType() == BlockHitResult.Type.BLOCK && current.getDirection() == Direction.UP
            && (current.getBlockPos().equals(last.getBlockPos()) || current.getBlockPos().equals(last.getBlockPos().relative(forward)));
    }

    public static boolean approachingEdge(final BlockHitResult hit, final Vec3 feet, final Vec3 movement, final boolean sprinting) {
        final Direction side = hit.getDirection();
        final double forward = movement.x * side.getStepX() + movement.z * side.getStepZ();
        final double distance = (hit.getLocation().x - feet.x) * side.getStepX()
            + (hit.getLocation().z - feet.z) * side.getStepZ();
        // Account for the next tick of forward motion. At a sprint, waiting until the
        // feet reach the edge can put movement ahead of the placement on the server.
        return forward > 0 && distance <= (sprinting ? 0.5D : 0.3D) + Math.min(forward, 0.16D);
    }
}
