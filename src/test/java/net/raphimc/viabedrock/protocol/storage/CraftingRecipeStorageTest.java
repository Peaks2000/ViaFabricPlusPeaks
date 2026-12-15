/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectOpenHashMap;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.types.item.BedrockItemType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class CraftingRecipeStorageTest {
    // Synthetic 1x1 grid recipes encoded with the protocol 2259 codec in Geyser 2.12.2.
    // Only the first packet resets the catalog. The second adds an unrelated recipe.
    private static final byte[] CHERRY = HexFormat.of().parseHex(
        "010a666978747572653a343102020101046e616d65146d696e6563726166743a6368657272795f6c6f67000201b108040000000a00000000000000000000000000000000000000000000000000000e6372616674696e675f7461626c65000001000100290000000000000000000001");
    private static final byte[] ADD = HexFormat.of().parseHex(
        "010a666978747572653a343202020101046e616d65116d696e6563726166743a6f616b5f6c6f670002010a040000000a00000000000000000000000000000000000000000000000000000e6372616674696e675f7461626c650000010001002a0000000000000000000000");
    private final CraftingRecipeStorage recipes = new CraftingRecipeStorage(null);
    private final BedrockItemType itemType = new BedrockItemType(0, new Int2ObjectOpenHashMap<>());

    @Test
    void updatesBetweenPreviewAndClickKeepEveryCherryLogPosition() {
        read(CHERRY);
        for (int width : new int[]{2, 3}) {
            for (int index = 0; index < width * width; index++) {
                final BedrockItem[] grid = new BedrockItem[width * width];
                Arrays.fill(grid, BedrockItem.empty());
                final int[] slots = new int[grid.length];
                for (int i = 0; i < slots.length; i++) {
                    slots[i] = (width == 2 ? 28 : 32) + i;
                }
                grid[index] = new BedrockItem(-536, (short) 0, (byte) 8);
                final BedrockItem result = recipes.find(grid, slots, width).output();
                assertEquals(-537, result.identifier());
                assertEquals(4, result.amount());
                for (int i = 0; i < 10; i++) {
                    read(ADD);
                    read(new byte[12]); // empty incremental update
                }
                final var click = recipes.find(result, grid, slots, width);
                assertNotNull(click);
                assertEquals(41, click.networkId());
                assertEquals(List.of(new CraftingRecipeStorage.ConsumedSlot(slots[index], 1)), click.consumedSlots());
                grid[index] = new BedrockItem(17, (short) 0, (byte) 1);
                assertNull(recipes.find(result, grid, slots, width));
                assertEquals(42, recipes.find(grid, slots, width).networkId());
            }
        }
    }

    @Test
    void reusedNetworkIdReplacesItsRecipeAndResetRemovesOldEntries() {
        final BedrockItem[] grid = {new BedrockItem(-536, (short) 0, (byte) 1), BedrockItem.empty(), BedrockItem.empty(), BedrockItem.empty()};
        final int[] slots = {28, 29, 30, 31};
        read(CHERRY);
        final byte[] replacement = ADD.clone();
        replacement[replacement.length - 12] = 41;
        read(replacement);
        assertNull(recipes.find(grid, slots, 2));
        grid[0] = new BedrockItem(17, (short) 0, (byte) 1);
        assertEquals(41, recipes.find(grid, slots, 2).networkId());
        read(CHERRY);
        assertNull(recipes.find(grid, slots, 2));
        grid[0] = new BedrockItem(-536, (short) 0, (byte) 1);
        assertEquals(41, recipes.find(grid, slots, 2).networkId());
        final byte[] reset = new byte[12];
        reset[11] = 1;
        read(reset);
        assertNull(recipes.find(grid, slots, 2));
    }

    @Test
    void truncatedUpdateCannotPartiallyReplaceActiveRecipes() {
        read(CHERRY);
        assertThrows(Exception.class, () -> read(Arrays.copyOf(ADD, ADD.length - 1)));
        final BedrockItem[] grid = {new BedrockItem(-536, (short) 0, (byte) 1), BedrockItem.empty(), BedrockItem.empty(), BedrockItem.empty()};
        final int[] slots = {28, 29, 30, 31};
        assertEquals(41, recipes.find(grid, slots, 2).networkId());
        grid[0] = new BedrockItem(17, (short) 0, (byte) 1);
        assertNull(recipes.find(grid, slots, 2));
    }

    private void read(final byte[] data) {
        final var buffer = Unpooled.wrappedBuffer(data);
        try {
            recipes.read(new PacketWrapperImpl(-1, buffer, null), itemType, Map.of(-536, "minecraft:cherry_log", 17, "minecraft:oak_log"));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
