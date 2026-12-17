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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BedrockTerrain {

    // At the surface the standing probe clears first. A swimmer can still take
    // one last stroke at 0.635 blocks, but is airborne at 0.682 in host traces.
    private static final double WATER_CONTACT_HEIGHT = 0.6D;
    private static final double SWIMMING_CONTACT_HEIGHT = 0.65D;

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

    public static boolean glancingCollision(final Vec3 requested, final Vec3 travel) {
        // Compare directions in the horizontal plane before friction. A wall that
        // turns travel by more than 45 degrees stops a held sprint jump.
        final double dot = requested.x * travel.x + requested.z * travel.z;
        return dot > 0D && dot * dot >= 0.5D * requested.horizontalDistanceSqr() * travel.horizontalDistanceSqr();
    }

    public static boolean slidingSprintJump(final Input input, final boolean glancing) {
        return input.forward() && !input.backward() && input.sprint() && input.jump() && !input.shift() && glancing;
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

    public static boolean finishingStroke(final double feet) {
        return feet > WATER_CONTACT_HEIGHT && feet <= SWIMMING_CONTACT_HEIGHT;
    }

    public static boolean reenteringWater(final double previousFeet, final double feetInBlock) {
        return previousFeet > WATER_CONTACT_HEIGHT && previousFeet < 1D
            && feetInBlock >= 0D && feetInBlock <= WATER_CONTACT_HEIGHT;
    }

    public static double ladderVerticalLimit(final boolean jumping) {
        // Jump starts the ascent immediately. Forward alone requires contact first.
        return jumping ? 0.2F : -0.2F;
    }

    public static double flightVerticalMotion(final double velocity, final Input keys) {
        if (keys.jump()) return velocity;
        // With standard creative flight Bedrock adds -0.22 per tick, Java already added -0.15.
        // Releasing descend brakes downward motion before the usual 0.6 flight drag.
        if (keys.shift()) return velocity - 0.07D;
        return velocity < 0D ? velocity * 0.375D : velocity;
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
