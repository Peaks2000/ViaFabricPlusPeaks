/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.packet;

import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InventorySourceFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InventorySourceType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class HotbarDropTest {

    @Test
    void repeatedDropsKeepTheSelectedSlotAndConserveTheStack() {
        final BedrockItem held = new BedrockItem(17, (short) 0, (byte) 5);
        held.setNetId(100);
        held.setBlockRuntimeId(825916963);
        BedrockItem next = held;
        for (int count = 5; count > 0; count--) {
            final var actions = InteractionPackets.hotbarDrop(7, next, false);
            assertEquals(2, actions.size());
            final var slot = actions.get(0);
            final var drop = actions.get(1);
            assertEquals(InventorySourceType.Container_Inventory, slot.source().type());
            assertEquals(7, slot.slot());
            assertEquals(count, slot.fromItem().amount());
            assertEquals(InventorySourceType.World_Interaction, drop.source().type());
            assertEquals(InventorySourceFlags.No_Flag, drop.source().flags());
            assertTrue(drop.fromItem().isEmpty());
            assertEquals(1, drop.toItem().amount());
            assertEquals(held.blockRuntimeId(), drop.toItem().blockRuntimeId());
            next = slot.toItem();
            assertEquals(count - 1, next.amount());
            if (count > 1) assertEquals(held.netId(), next.netId());
            else assertTrue(next.isEmpty());
        }
        assertEquals(5, held.amount());
    }

    @Test
    void controlQTransfersTheEntireStackOnce() {
        final BedrockItem held = new BedrockItem(17, (short) 0, (byte) 64);
        final var actions = InteractionPackets.hotbarDrop(0, held, true);
        assertTrue(actions.get(0).toItem().isEmpty());
        assertEquals(64, actions.get(1).toItem().amount());
        assertNotSame(held, actions.get(1).toItem());
    }
}
