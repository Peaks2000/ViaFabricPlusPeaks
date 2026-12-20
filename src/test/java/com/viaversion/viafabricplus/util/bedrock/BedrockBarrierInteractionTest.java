/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BedrockBarrierInteractionTest {

    private static final Vec3 EYE = new Vec3(0.5, 1.6, -2);
    private static final AABB BARRIER = new AABB(0, 1, 0, 1, 2, 1);
    private static final AABB MERCHANT = new AABB(0, 0, 0, 1, 1.8, 1);
    private static final Vec3 FACE = new Vec3(0.5, 1.45, 0);

    @Test
    void acceptsCoincidentFacesAtEitherEdgeOfTheCell() {
        assertTrue(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT, FACE, EYE, 3));
        assertTrue(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT, FACE.add(0, 0, 1), EYE.add(0, 0, 5), 3));
        assertTrue(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT.move(0, 0, 0.2), FACE.add(0, 0, 0.2), EYE, 3));
    }

    @Test
    void rejectsTargetsBeyondTheFirstBarrierOrBeyondEntityReach() {
        assertFalse(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT.move(0, 0, 1), FACE.add(0, 0, 1), EYE, 4));
        assertFalse(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT, FACE, EYE.add(0, 0, -1.5), 3));
        assertFalse(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT, FACE.add(0, 0.45, 0), EYE, 3));
        assertFalse(BedrockBarrierInteraction.overlaps(BARRIER, MERCHANT.move(0, 0, 0.4), FACE.add(0, 0, 1.4), EYE, 4));
    }
}
