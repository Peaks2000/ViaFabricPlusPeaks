/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viaversion.api.minecraft.data.StructuredData;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectOpenHashMap;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.UnlockedRecipesPacketPayload_PacketType;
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

    @Test
    void unlocksUseNamesAcrossCatalogUpdatesAndRespectRemovals() {
        final var book = recipes.book();
        book.update(UnlockedRecipesPacketPayload_PacketType.InitiallyUnlockedRecipes, new String[]{"fixture:41"});
        read(CHERRY);
        read(ADD);
        final var iterator = recipes.recipes().iterator();
        final var cherry = iterator.next();
        final var oak = iterator.next();
        assertEquals("crafting_table", cherry.station());
        assertTrue(book.unlocked(cherry, true));
        assertFalse(book.unlocked(oak, true));
        assertTrue(book.unlocked(oak, false));
        book.update(UnlockedRecipesPacketPayload_PacketType.NewlyUnlockedRecipes, new String[]{"fixture:42"});
        assertTrue(book.unlocked(oak, true));
        book.update(UnlockedRecipesPacketPayload_PacketType.RemoveUnlockedRecipes, new String[]{"fixture:41"});
        assertFalse(book.unlocked(cherry, true));
        assertTrue(book.unlocked(oak, true));
        book.update(UnlockedRecipesPacketPayload_PacketType.RemoveAllUnlockedRecipes, new String[0]);
        assertFalse(book.unlocked(oak, true));
    }

    @Test
    void sameOutputSharesOneButtonWithoutCombiningDifferentStationsOrStacks() {
        final var book = recipes.book();
        final int group = book.group(1, 0, new StructuredItem(5, 4));
        assertEquals(group, book.group(1, 0, new StructuredItem(5, 4)));
        assertNotEquals(group, book.group(1, 0, new StructuredItem(6, 4)));
        assertNotEquals(group, book.group(1, 0, new StructuredItem(5, 1)));
        assertNotEquals(group, book.group(2, 0, new StructuredItem(5, 4)));
        assertNotEquals(group, book.group(1, 3, new StructuredItem(5, 4)));
        final var custom = new StructuredItem(5, 4);
        custom.dataContainer().data().put(StructuredDataKey.DAMAGE, StructuredData.of(StructuredDataKey.DAMAGE, 1, 0));
        assertNotEquals(group, book.group(1, 0, custom));
    }

    @Test
    void repeatedLocatorMapLoreGroupsByContent() {
        final var book = recipes.book();
        final var first = locatorMap("Empty Locator Map");
        final var second = locatorMap("Empty Locator Map");
        assertEquals(book.group(1, 3, first), book.group(1, 3, second));
        assertNotEquals(book.group(1, 3, first), book.group(1, 3, locatorMap("Custom map")));
    }

    private static StructuredItem locatorMap(final String lore) {
        final var map = new StructuredItem(7, 1);
        map.dataContainer().data().put(StructuredDataKey.LORE, StructuredData.of(StructuredDataKey.LORE, new Tag[]{new StringTag(lore)}, 1));
        return map;
    }

    @Test
    void comparesTranslatedSlotsByContentAcrossNetworkIds() {
        read(CHERRY);
        read(ADD);
        final var iterator = recipes.recipes().iterator();
        final var first = iterator.next();
        final var second = iterator.next();
        final var layout = new BedrockRecipeBook.Layout(7, first, List.of(new int[]{1, 2}));
        final var alias = new BedrockRecipeBook.Layout(7, second, List.of(new int[]{1, 2}));
        assertEquals(layout, alias);
        assertEquals(layout.hashCode(), alias.hashCode());
        assertNotEquals(layout, new BedrockRecipeBook.Layout(7, second, List.of(new int[]{1})));
        assertNotEquals(layout, new BedrockRecipeBook.Layout(8, second, List.of(new int[]{1, 2})));
    }

    @Test
    void layoutsKeepGridShapePositionsAndEmptySlots() {
        final List<int[]> slots = List.of(new int[]{1}, new int[0], new int[]{2});
        final var row = new CraftingRecipeStorage.Recipe(1, "row", "crafting_table", 0, 3, 1, List.of(), new BedrockItem(5), true, false);
        final var column = new CraftingRecipeStorage.Recipe(2, "column", "crafting_table", 0, 1, 3, List.of(), new BedrockItem(5), true, false);
        final var layout = new BedrockRecipeBook.Layout(1, row, slots);
        assertNotEquals(layout, new BedrockRecipeBook.Layout(1, column, slots));
        assertNotEquals(layout, new BedrockRecipeBook.Layout(1, row, List.of(new int[0], new int[]{1}, new int[]{2})));
        assertNotEquals(layout, new BedrockRecipeBook.Layout(1, row, List.of(new int[]{2}, new int[0], new int[]{1})));
    }

    @Test
    void bookPlacesOneOrAllAndCentersSingleIngredientsOnTheTable() {
        read(ADD);
        final var recipe = recipes.recipes().iterator().next();
        final var planner = new RecipePlacement(recipes, item -> 64);
        final var grid = empty(4);
        assertEquals(List.of(new RecipePlacement.Move(0, 0, 1, true)), planner.plan(recipe, logs(4), grid, 2, false));
        grid[0] = logs(2)[0];
        assertEquals(List.of(new RecipePlacement.Move(0, 0, 1, true)), planner.plan(recipe, logs(4), grid, 2, false));
        assertEquals(List.of(new RecipePlacement.Move(0, 4, 4, true)), planner.plan(recipe, logs(4), empty(9), 3, true));
        assertTrue(planner.plan(recipe, empty(36), empty(4), 2, false).isEmpty());
    }

    @Test
    void replacementNeedsRoomForTheOldGridAndDoesNotDropItems() {
        read(ADD);
        final var recipe = recipes.recipes().iterator().next();
        final var planner = new RecipePlacement(recipes, item -> 64);
        final var grid = empty(4);
        grid[3] = new BedrockItem(-536);
        assertTrue(planner.plan(recipe, logs(64), grid, 2, false).isEmpty());
        assertEquals(List.of(new RecipePlacement.Move(1, 3, 1, false), new RecipePlacement.Move(0, 0, 1, true)),
            planner.plan(recipe, new BedrockItem[]{new BedrockItem(17), BedrockItem.empty()}, grid, 2, false));
    }

    @Test
    void shapedRecipesKeepHolesAndDoNotFitInSmallerMenus() {
        read(ADD);
        final var ingredient = recipes.recipes().iterator().next().ingredients().get(0);
        final var emptySlot = new CraftingRecipeStorage.Ingredient(CraftingRecipeStorage.IngredientType.EMPTY, null, 0, 0);
        final var recipe = new CraftingRecipeStorage.Recipe(11, "test", "crafting_table", 0, 3, 1,
            List.of(ingredient, emptySlot, ingredient), new BedrockItem(5), true, false);
        final var planner = new RecipePlacement(recipes, item -> 64);
        assertTrue(planner.plan(recipe, logs(8), empty(4), 2, false).isEmpty());
        assertEquals(List.of(new RecipePlacement.Move(0, 3, 4, true), new RecipePlacement.Move(0, 5, 4, true)),
            planner.plan(recipe, logs(9), empty(9), 3, true));
    }

    @Test
    void embeddedMetadataMatchesTheRegisteredNameWithoutLosingVariants() {
        final var item = CraftingRecipeStorage.IngredientType.ITEM;
        assertEquals(new CraftingRecipeStorage.Ingredient(item, "minecraft:sand", 0, 1),
            new CraftingRecipeStorage.Ingredient(item, "minecraft:sand:0", 32767, 1));
        assertEquals(3, new CraftingRecipeStorage.Ingredient(item, "minecraft:arrow:3", 0, 1).aux());
        assertEquals(5, new CraftingRecipeStorage.Ingredient(item, "minecraft:arrow:0", 5, 1).aux());
        assertEquals("pack:tool", new CraftingRecipeStorage.Ingredient(item, "pack:tool", 0, 1).value());
    }

    @Test
    void aFurnaceInputDoesNotCreateAHandCraftingOutput() {
        read(ADD);
        final String packet = HexFormat.of().formatHex(ADD);
        read(HexFormat.of().parseHex(packet.replace("0e6372616674696e675f7461626c65", "076675726e616365")));
        assertEquals("furnace", recipes.recipes().iterator().next().station());
        final BedrockItem[] grid = empty(4);
        grid[0] = new BedrockItem(17);
        assertNull(recipes.find(grid, new int[]{28, 29, 30, 31}, 2));
    }

    private static BedrockItem[] logs(final int count) {
        return new BedrockItem[]{new BedrockItem(17, (short) 0, (byte) count)};
    }

    private static BedrockItem[] empty(final int size) {
        final BedrockItem[] items = new BedrockItem[size];
        Arrays.setAll(items, i -> BedrockItem.empty());
        return items;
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
