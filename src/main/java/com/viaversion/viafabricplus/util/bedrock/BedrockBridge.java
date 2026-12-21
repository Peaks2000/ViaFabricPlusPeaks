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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BedrockBridge {

    private BedrockBridge() {
    }

    public static AABB sneakSupportProbe(final AABB probe) {
        // At an edge the host stopped at 0.27234 overhang and rejected
        // 0.28710. Keep 0.02 of the heel supported, including on release.
        return probe.deflate(0.02D, 0D, 0.02D);
    }

    public static boolean plainTowerBlock(final Block block) {
        return block.getClass() == Block.class || block.getClass() == RotatedPillarBlock.class || block == Blocks.NETHERRACK;
    }

    public static boolean towerCell(final BlockState state) {
        return state.isAir() || (state.canBeReplaced() && (state.is(Blocks.CRIMSON_ROOTS)
            || state.is(Blocks.WARPED_ROOTS) || state.is(Blocks.NETHER_SPROUTS) || state.is(Blocks.SHORT_GRASS)));
    }

    public static boolean occupiedWallTarget(final BlockHitResult hit, final AABB body, final float pitch) {
        if (pitch < 75F || hit.getType() != BlockHitResult.Type.BLOCK || hit.getDirection().getAxis().isVertical()) return false;
        final BlockPos target = hit.getBlockPos().relative(hit.getDirection());
        return target.getX() == Math.floor(body.getCenter().x) && target.getZ() == Math.floor(body.getCenter().z)
            && body.intersects(new AABB(target));
    }

    // A downward ray beside a stem can alternate between the floor and the
    // wall at the player's knees. Only keep the takeoff face for that column.
    public static boolean wallAboveFloor(final BlockHitResult hit, final BlockPos support, final AABB body) {
        final Direction face = hit.getDirection();
        if (hit.getType() != BlockHitResult.Type.BLOCK || face.getAxis().isVertical()) return false;
        final BlockPos cell = hit.getBlockPos().relative(face);
        if (cell.getX() != support.getX() || cell.getZ() != support.getZ()
            || cell.getY() <= support.getY() || cell.getY() > support.getY() + 3) return false;
        final double gap = switch (face) {
            case WEST -> hit.getBlockPos().getX() - body.maxX;
            case EAST -> body.minX - hit.getBlockPos().getX() - 1D;
            case NORTH -> hit.getBlockPos().getZ() - body.maxZ;
            case SOUTH -> body.minZ - hit.getBlockPos().getZ() - 1D;
            default -> Double.NaN;
        };
        return gap >= -1E-5D && gap <= 0.02D;
    }

    public static boolean aboveTakeoff(final BlockPos support, final Vec3 feet, final int age, final float pitch) {
        final double rise = feet.y - support.getY() - 1D;
        return age >= 0 && age <= 12 && pitch >= 75F && rise >= -1E-5D && rise <= 1.26D
            && Math.floor(feet.x) == support.getX() && Math.floor(feet.z) == support.getZ();
    }

    // Bedrock deny blocks map to polished andesite. The mapping is lossy,
    // so a matching column only disables speculation. Always send the use.
    public static boolean mayHaveDenyBlock(final BlockGetter level, final BlockPos support) {
        final BlockPos.MutableBlockPos probe = support.mutable();
        for (int y = support.getY(); y >= level.getMinY(); y--) {
            if (level.getBlockState(probe.setY(y)).is(Blocks.POLISHED_ANDESITE)) return true;
        }
        return false;
    }

    // Scoped to one level's prediction handler. Allow at most one unconfirmed
    // placement. A rollback must not restart speculation on every held jump.
    public static final class Tower {
        private BlockPos target;
        // Unlike the landing window, remember a failed attempt until a
        // different placement or a real floor breaks the retry loop.
        private BlockPos unconfirmedAttempt;
        private int tick;
        private int sequence;
        private boolean predicted;
        private boolean confirmed;

        public boolean canStartPrediction(final BlockPos above) {
            return this.sequence == 0 && !above.equals(this.unconfirmedAttempt);
        }

        // A rollback can arrive after the next jump has already started.
        // Even above the usual placement height, keep retries host-only.
        public boolean retryAbove(final BlockPos above, final Vec3 feet) {
            return above.equals(this.unconfirmedAttempt) && feet.y >= above.getY() + 1D
                && feet.y <= above.getY() + 2.26D && above.equals(BlockPos.containing(feet.x, above.getY(), feet.z));
        }

        public boolean crossesRejectedSupport(final Vec3 before, final Vec3 delta, final int now) {
            if (this.unconfirmedAttempt == null || this.sequence != 0 || now < this.tick || now - this.tick > 16
                || delta.horizontalDistanceSqr() >= 1E-6D || delta.y < -2.26D) return false;
            final double end = before.y + delta.y;
            return before.y >= this.unconfirmedAttempt.getY() && end < this.unconfirmedAttempt.getY()
                && this.unconfirmedAttempt.below().equals(BlockPos.containing(before.add(delta)));
        }

        public void placed(final BlockPos target, final int tick, final int sequence) {
            this.target = target.immutable();
            this.unconfirmedAttempt = this.target;
            this.tick = tick;
            this.sequence = sequence;
            this.predicted = sequence > 0;
            this.confirmed = false;
        }

        public void acknowledged(final int through) {
            if (this.sequence > 0 && through >= this.sequence) this.sequence = 0;
        }

        public @Nullable BlockPos awaitingFloor(final int now, final BlockPos feet) {
            // If the old floor caught the player, a full jump back onto it
            // takes twelve ticks. Keep the extra two only in the target cell.
            // An acknowledged prediction may already be supporting the
            // player. Check its final state throughout the repeat window.
            final int timeout = this.predicted ? 16 : feet.equals(this.target) ? 12 : 10;
            if (!this.confirmed && (now < this.tick || now - this.tick > timeout) && this.sequence == 0) this.target = null;
            return this.confirmed || this.sequence > 0 ? null : this.target;
        }

        public void confirm() {
            this.confirmed = this.target != null && this.sequence == 0;
            if (this.confirmed) this.unconfirmedAttempt = null;
        }

        // A delayed first floor can arrive after landing on the old floor,
        // or even on the first tick of the next jump. Resolve only the cell
        // we just confirmed, leaving normal step height unchanged.
        public double landingDepth(final Vec3 feet, final Vec3 motion) {
            if (!this.confirmed || motion.horizontalDistanceSqr() >= 1E-6D
                || !this.target.equals(BlockPos.containing(feet))) return 0D;
            return this.target.getY() + 1D - feet.y;
        }

        public boolean canPredict(final BlockPos support, final int now) {
            return this.confirmed && support.equals(this.target) && now > this.tick && now - this.tick <= 16;
        }

        // Ease the camera out of the stationary landing tick. Blend the
        // previous and current rise over half a tick, fading back to vanilla
        // before the next placement. This never changes the player or raycast.
        public double cameraY(final BlockPos column, final int now, final double y, final double previousRise, final double rise, final float partial) {
            if (!this.confirmed || now <= this.tick || now - this.tick > 10
                || column.getX() != this.target.getX() || column.getZ() != this.target.getZ()
                || rise <= 0D || rise > 0.43D || previousRise < 0D || previousRise > 0.43D) return y;
            final double height = y - (this.target.getY() + 1D);
            if (height < 0D || height >= 1D) return y;
            final double remaining = 1D - partial;
            final double lag = previousRise * remaining * remaining + rise * partial * (2D - partial);
            final double fade = (1D - height) * (1D - height) * (1D + 2D * height);
            return y - 0.5D * lag * fade;
        }

        public boolean pendingAt(final BlockPos support) {
            return this.sequence > 0 && support.equals(this.target);
        }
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

    public static boolean crossingLastPlacement(final @Nullable BlockHitResult last, final BlockHitResult current,
                                                final int ticks, final Direction forward, final boolean movingForward) {
        return movingForward && last != null && ticks >= 0 && ticks <= 8 && last.getDirection() == forward
            && current.getType() == BlockHitResult.Type.BLOCK && current.getDirection() == Direction.UP
            && (current.getBlockPos().equals(last.getBlockPos()) || current.getBlockPos().equals(last.getBlockPos().relative(forward)));
    }

    public static boolean jumpingFromEdge(final @Nullable BlockPos origin, final Vec3 feet, final int ticks) {
        if (origin == null || ticks < 1 || ticks > 12) return false;
        final double height = feet.y - origin.getY() - 1D;
        return height > 0D && height <= 1.26D
            && Math.abs(origin.getX() + 0.5D - feet.x) <= 3D && Math.abs(origin.getZ() + 0.5D - feet.z) <= 3D;
    }

    public static boolean straightDown(final float pitch, final Vec3 motion) {
        return pitch >= 85F && motion.horizontalDistanceSqr() < 1E-6D;
    }

    // A held jump should only build under the feet on the way up. A late
    // retry on descent can land on a block the server just rejected.
    public static boolean waitForClearance(final BlockHitResult hit, final AABB feet, final double velocityY) {
        final BlockPos support = hit.getBlockPos();
        return hit.getType() == BlockHitResult.Type.BLOCK && hit.getDirection() == Direction.UP
            && feet.minY >= support.getY() + 1D - 1E-5D && feet.minY < support.getY() + 2.5D
            && feet.maxX > support.getX() && feet.minX < support.getX() + 1
            && feet.maxZ > support.getZ() && feet.minZ < support.getZ() + 1
            && (feet.minY < support.getY() + 2D || velocityY < 0D);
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
