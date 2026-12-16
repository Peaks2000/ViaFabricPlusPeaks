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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BedrockBridge {

    private BedrockBridge() {
    }

    public static BlockHitResult faceHit(final BlockPos support, final Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(support).relative(side, 0.5D), side, support, false);
    }

    public static boolean approachingEdge(final BlockHitResult hit, final Vec3 feet, final Vec3 movement) {
        final Direction side = hit.getDirection();
        final double forward = movement.x * side.getStepX() + movement.z * side.getStepZ();
        final double distance = (hit.getLocation().x - feet.x) * side.getStepX()
            + (hit.getLocation().z - feet.z) * side.getStepZ();
        return forward > 0 && distance <= 0.3D;
    }
}
