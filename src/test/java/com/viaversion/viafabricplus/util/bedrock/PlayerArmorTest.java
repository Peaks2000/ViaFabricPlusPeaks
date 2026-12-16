/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.util.Set;
import net.raphimc.viabedrock.api.model.container.player.ArmorContainer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class PlayerArmorTest {

    private static final Set<String> ARMOR = Set.of("minecraft:is_armor");

    @Test
    public void armorUsesBedrockHeadToFeetOrder() {
        assertEquals(0, ArmorContainer.equipmentSlot("minecraft:turtle_helmet", ARMOR));
        assertEquals(1, ArmorContainer.equipmentSlot("minecraft:elytra", ARMOR));
        assertEquals(1, ArmorContainer.equipmentSlot("minecraft:copper_chestplate", ARMOR));
        assertEquals(2, ArmorContainer.equipmentSlot("minecraft:iron_leggings", ARMOR));
        assertEquals(3, ArmorContainer.equipmentSlot("minecraft:golden_boots", ARMOR));
    }

    @Test
    public void unknownOrNonPlayerEquipmentStaysInInventory() {
        assertEquals(-1, ArmorContainer.equipmentSlot("minecraft:iron_horse_armor", Set.of("minecraft:horse_armor")));
        assertEquals(-1, ArmorContainer.equipmentSlot("example:decorative_helmet", null));
        assertEquals(-1, ArmorContainer.equipmentSlot("minecraft:diamond_boots", Set.of()));
        assertEquals(-1, ArmorContainer.equipmentSlot("example:unknown", ARMOR));
        assertEquals(-1, ArmorContainer.equipmentSlot(null, null));
    }
}
