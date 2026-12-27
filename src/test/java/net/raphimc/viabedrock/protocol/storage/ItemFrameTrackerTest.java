/* SPDX-License-Identifier: GPL-3.0-or-later */
package net.raphimc.viabedrock.protocol.storage;

import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;
import net.raphimc.viabedrock.protocol.rewriter.BlockEntityRewriter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ItemFrameTrackerTest {

    @Test
    void frameSpawnsMustNotBeConsumedByTheJavaBlockEntityPath() {
        assertFalse(BlockEntityRewriter.isBlockEntity(CustomBlockTags.ITEM_FRAME));
        assertTrue(BlockEntityRewriter.isBlockEntity(CustomBlockTags.CHEST));
    }

    @Test
    void bedrockDegreesWrapAtEightJavaItemRotations() {
        for (int step = 0; step < 8; step++) {
            assertEquals(step, ItemFrameTracker.rotation(step * 45F));
        }
        assertEquals(0, ItemFrameTracker.rotation(360F));
        assertEquals(7, ItemFrameTracker.rotation(-45F));
    }
}
