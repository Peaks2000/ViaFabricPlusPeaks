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

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.Xoroshiro128PlusPlus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BedrockTerrain {

    // At the surface the standing probe clears first. A swimmer can still take
    // one last stroke at 0.635 blocks, but is airborne at 0.682 in host traces.
    private static final double WATER_CONTACT_HEIGHT = 0.6D;
    private static final double SWIMMING_CONTACT_HEIGHT = 0.65D;

    private static final double FULL_INPUT = 0.98F;
    private static final double FLIGHT_BRAKING = 0.375D;

    public interface ShoreJump {
        boolean viaFabricPlus$waitingForShoreJump();
    }

    private BedrockTerrain() {
    }

    public static BlockHitResult pickWithFist(final LocalPlayer player, final double range, final float tickDelta) {
        final Vec3 eye = player.getEyePosition(tickDelta);
        final Vec3 end = eye.add(player.getViewVector(tickDelta).scale(range));
        return player.level().clip(fistRay(eye, end, CollisionContext.of(player)));
    }

    static ClipContext fistRay(final Vec3 eye, final Vec3 end, final CollisionContext context) {
        // Only expand the thin selection outline for the crosshair. Keep the normal
        // first obstruction, entity picking, reach checks and server mining rules.
        return new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, context) {
            @Override
            public VoxelShape getBlockShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
                return state.getBlock() instanceof BaseFireBlock ? Shapes.block() : super.getBlockShape(state, level, pos);
            }
        };
    }

    public static int rainSurface(final int height, final int firstSkyCell) {
        // An open column uses Integer.MIN_VALUE. Compare before subtracting.
        return firstSkyCell > height ? firstSkyCell - 1 : height;
    }

    public static boolean predictCompletedBreak(final float progress, final BlockState state, final BlockPos pos, final AABB bounds) {
        if (progress < 1F || state.hasBlockEntity() || !state.getFluidState().isEmpty() || BedrockAddonBlockRender.isTerrainCarrier(state)) {
            return false;
        }
        // Predicting away the floor can start a fall even on a denied break.
        return bounds.minY > pos.getY() + 1.001D || bounds.minY < pos.getY()
            || bounds.maxX <= pos.getX() || bounds.minX >= pos.getX() + 1
            || bounds.maxZ <= pos.getZ() || bounds.minZ >= pos.getZ() + 1;
    }

    public static boolean crossedUndersideEdge(final BlockPos target, final BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.DOWN) return false;
        final BlockPos next = hit.getBlockPos();
        if (next.equals(target) || target.getY() != next.getY()
            || Math.abs(next.getX() - target.getX()) > 1 || Math.abs(next.getZ() - target.getZ()) > 1) return false;
        // Restrict this to the same underside plane and a narrow strip around the old face.
        final Vec3 point = hit.getLocation();
        return Math.abs(point.y - target.getY()) < 1E-5D
            && Math.abs(point.x - target.getX() - 0.5D) <= 0.625D
            && Math.abs(point.z - target.getZ() - 0.5D) <= 0.625D;
    }

    public static boolean crossedMiningSeam(final BlockPos target, final BlockHitResult hit) {
        final BlockPos next = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || target.distManhattan(next) != 1 || target.getY() != next.getY()) {
            return false;
        }
        // Only a lateral seam on the same plane, never the block behind the target.
        final Direction.Axis axis = next.getX() != target.getX() ? Direction.Axis.X : Direction.Axis.Z;
        final int edge = Math.max(target.get(axis), next.get(axis));
        return hit.getDirection().getAxis() != axis && Math.abs(hit.getLocation().get(axis) - edge) <= 0.25D;
    }

    public static BlockPos groundBelowCentre(final Vec3 feet) {
        // At a stone edge the supporting block can still be under the heel.
        // Bedrock switches acceleration when the centre crosses the block boundary.
        return BlockPos.containing(feet.x, feet.y - 0.2D, feet.z);
    }

    public static float soulSandAcceleration(final float speed, final int soulSpeed, final float movementEfficiency) {
        // The host already includes the Soul Speed bonus in the movement attribute.
        if (soulSpeed > 0) return speed;

        // Bedrock 1.26.70 moves 0.053312 on the first walking tick instead of 0.098.
        // Only scale ground input. The sprint impulse and existing velocity carry through.
        return speed * Mth.lerp(movementEfficiency, 0.544F, 1F);
    }

    public static boolean glancingCollision(final Vec3 requested, final Vec3 travel) {
        // Compare directions in the horizontal plane before friction. A wall that
        // turns travel by more than 45 degrees stops a held sprint jump.
        final double dot = requested.x * travel.x + requested.z * travel.z;
        return dot > 0D && dot * dot >= 0.5D * requested.horizontalDistanceSqr() * travel.horizontalDistanceSqr();
    }

    public static boolean slidingSprintJump(final Input input, final boolean glancing) {
        return input.forward() && !input.backward() && input.sprint() && input.jump() && !input.shift() && glancing;
    }

    public static boolean canJumpClearOfOverlap(final Input input, final int elapsedTicks) {
        // Allow one landing, the grounded tick, and three ticks to clear a full block.
        return elapsedTicks >= 0 && elapsedTicks < 5 && input.forward() && !input.backward()
            && input.sprint() && input.jump() && !input.shift();
    }

    public static boolean forwardStroke(final Input input) {
        return input.forward() && !input.backward() && input.jump() && !input.shift();
    }

    public static int surfaceDelay(final int remaining, final boolean swimming, final boolean stroking) {
        // Bedrock spaces the first stroke after leaving the swimming pose by ten ticks.
        // Airborne ticks count toward the delay, even when no water is in contact.
        if (!stroking) return 0;
        return swimming ? 10 : Math.max(0, remaining - 1);
    }

    public static boolean approachingBank(final Input input, final double lookY) {
        // Keep steep dives and vertical surfacing on the existing swim path.
        return input.forward() && input.jump() && Math.abs(lookY) < 0.55D;
    }

    public static float jumpingWaterHeight(final float height, final double feetInBlock) {
        return jumpingWaterHeight(height, feetInBlock, false);
    }

    public static float jumpingWaterHeight(final float height, final double feetInBlock, final boolean swimming) {
        final double contact = swimming ? SWIMMING_CONTACT_HEIGHT : WATER_CONTACT_HEIGHT;
        return height < 1F && feetInBlock > contact ? Math.min(height, (float) contact) : height;
    }

    public static boolean surfaceContact(final boolean source, final double height, final double feet, final double probe) {
        // Only bridge a gap between strokes on source water. A sprint jump over
        // a thin current must reach its actual surface before counting as wet.
        return feet <= height + (source ? probe : 0D);
    }

    public static boolean finishingStroke(final double feet) {
        return feet > WATER_CONTACT_HEIGHT && feet <= SWIMMING_CONTACT_HEIGHT;
    }

    public static boolean reenteringWater(final double previousFeet, final double feetInBlock) {
        return previousFeet > WATER_CONTACT_HEIGHT && previousFeet < 1D
            && feetInBlock >= 0D && feetInBlock <= WATER_CONTACT_HEIGHT;
    }

    public static boolean isLocalReplay(final int id, final Set<Relative> relatives) {
        return id < 0 && relatives.containsAll(Relative.ROTATION) && relatives.contains(Relative.DELTA_Y);
    }

    public static boolean interpolateWaterCorrection(final int id, final Set<Relative> relatives, final Vec3 before, final Vec3 after) {
        // Only local resyncs smaller than one model pixel. Exclude server teleports and knockback.
        final double distance = before.distanceToSqr(after);
        return id < 0 && distance > 0 && distance <= 1D / 256D
            && relatives.containsAll(Relative.ROTATION) && relatives.contains(Relative.DELTA_X)
            && relatives.contains(Relative.DELTA_Y) && relatives.contains(Relative.DELTA_Z);
    }

    public static double ladderVerticalLimit(final boolean jumping) {
        // Jump starts the ascent immediately. Forward alone requires contact first.
        return jumping ? 0.2F : -0.2F;
    }

    public static Vec3 bambooOffset(final BlockPos pos) {
        // The whole stalk shares a signed 32-bit column seed. Bedrock draws
        // three offsets even for XZ-only blocks, using 16 steps per axis.
        final int seed = (int) Mth.getSeed(pos.getX(), 0, pos.getZ());
        final var random = new Xoroshiro128PlusPlus(RandomSupport.upgradeSeedTo128bit(seed));
        final float x = bambooAxis(random.nextLong());
        random.nextLong(); // unused Y
        return new Vec3(x, 0D, bambooAxis(random.nextLong()));
    }

    private static float bambooAxis(final long sample) {
        return -0.25F + (sample >>> 60) * (0.5F / 15F);
    }

    public static boolean slowingForSneak(final LocalPlayer player) {
        // Bedrock slows down on the key press, even mid-jump, and keeps the last slow step on
        // release. Java polls the key after updating the crouching pose.
        return (player.input.keyPresses.shift() || player.isCrouching())
            && !player.getAbilities().flying && !player.isPassenger() && !player.isFallFlying()
            && !player.isInWater() && !player.isInLava() && !player.onClimbable();
    }

    public static Vec3 horizontalInput(final Vec3 input) {
        return horizontalInput(input, 1D);
    }

    // Bedrock scales the whole direction. Java's square adjustment can give a
    // diagonal the full movement allowance on each axis while sneaking.
    public static Vec3 horizontalInput(final Vec3 input, final double speedFactor) {
        final double limit = FULL_INPUT * speedFactor;
        final double lengthSquared = input.horizontalDistanceSqr();
        if (lengthSquared <= limit * limit) return input;
        final double scale = limit / Math.sqrt(lengthSquared);
        return input.multiply(scale, 1D, scale);
    }

    public static boolean standardCreativeFlight(final LocalPlayer player) {
        // A Bedrock roster refresh can leave the tab entry used by Player.isCreative() in Survival.
        final var gameMode = Minecraft.getInstance().gameMode;
        return gameMode != null && gameMode.getPlayerMode().isCreative() && player.getAbilities().getFlyingSpeed() == 0.05F
            && !player.isInWater() && !player.isInLava();
    }

    public static Vec3 flightAfterTravel(final Vec3 velocity, final boolean verticalCollision, final boolean steering) {
        // Player.travel restores the pre-impact Y velocity after collision resolution.
        // Carrying it into the next tick delays reversing away from a ceiling or floor.
        if (steering && !verticalCollision) return velocity;
        final double horizontal = steering ? 1D : FLIGHT_BRAKING;
        return velocity.multiply(horizontal, verticalCollision ? 0D : 1D, horizontal);
    }

    public static double flightVerticalMotion(final double velocity, final Input keys) {
        if (keys.jump()) return velocity;
        // With standard creative flight Bedrock adds -0.22 per tick, Java already added -0.15.
        if (keys.shift()) return velocity - 0.07D;
        // Vertical motion coasts while steering, but brakes when hovering.
        final boolean steering = keys.forward() != keys.backward() || keys.left() != keys.right();
        return steering ? velocity : velocity * FLIGHT_BRAKING;
    }

    public static boolean waitingForChunk(final LocalPlayer player) {
        if (!ProtocolTranslator.isBedrock() || player.isPassenger()) {
            return false;
        }
        // ClientLevel.hasChunk can report placeholder air before the destination arrives.
        final var chunk = player.chunkPosition();
        return player.level().getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null;
    }

    public static Input withoutJump(final Input input) {
        return new Input(input.forward(), input.backward(), input.left(), input.right(), false, input.shift(), input.sprint());
    }

    public static Input stationaryInput(final Input input) {
        return input.shift() ? new Input(false, false, false, false, false, true, false) : Input.EMPTY;
    }

}
