/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BedrockBarrierInteraction {

    public static HitResult pick(final LocalPlayer player, final BlockHitResult barrier, final double reach, final float tickDelta) {
        final Vec3 eye = player.getEyePosition(tickDelta);
        final AABB cell = new AABB(barrier.getBlockPos());
        final Vec3 end = eye.add(player.getViewVector(tickDelta).scale(reach));
        final var target = ProjectileUtil.getEntityHitResult(player, eye, end, cell,
            entity -> entity instanceof Interaction && EntitySelector.CAN_BE_PICKED.test(entity)
                && entity.getBbWidth() > 0 && entity.getBbHeight() > 0, reach * reach);
        if (target != null && overlaps(cell, target.getEntity().getBoundingBox(), target.getLocation(), eye, reach)) {
            return target;
        }
        return barrier;
    }

    // Only accept a real intersection inside the first barrier cell. Never recast
    // through the wall, enlarge the target, or use the longer block reach.
    static boolean overlaps(final AABB cell, final AABB box, final Vec3 hit, final Vec3 eye, final double reach) {
        return cell.intersects(box) && cell.inflate(1.0E-7).contains(hit) && box.inflate(1.0E-7).contains(hit)
            && eye.distanceToSqr(hit) <= reach * reach;
    }

    private BedrockBarrierInteraction() { }
}
