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

package com.viaversion.viafabricplus.protocoltranslator.impl.provider.vialegacy;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.raphimc.vialegacy.api.LegacyProtocolVersion;
import net.raphimc.vialegacy.protocol.alpha.a1_2_3_5_1_2_6tob1_0_1_1_1.Protocola1_2_3_5_1_2_6Tob1_0_1_1_1;
import net.raphimc.vialegacy.protocol.alpha.a1_2_3_5_1_2_6tob1_0_1_1_1.provider.AlphaInventoryProvider;

public final class ViaFabricPlusAlphaInventoryProvider extends AlphaInventoryProvider {

    @Override
    public boolean usesInventoryTracker() {
        return false;
    }

    private Item[] convertItems(final List<ItemStack> stacks) {
        final Item[] items = new Item[stacks.size()];

        for (int i = 0; i < items.length; i++) {
            items[i] = convertItem(stacks.get(i));
        }
        return items;
    }

    /**
     * @return true if the server doesn't know the inventory and the client has to keep track of it on its own.
     */
    public static boolean isInventoryClientSide() {
        final ProtocolVersion serverVersion = ViaFabricPlus.api().targetVersion();
        return serverVersion.newerThanOrEqualTo(LegacyProtocolVersion.a1_0_13toa1_0_14) && serverVersion.olderThanOrEqualTo(LegacyProtocolVersion.a1_2_3_5toa1_2_6)
            && !Via.getManager().getProviders().get(AlphaInventoryProvider.class).usesInventoryTracker();
    }

    /**
     * Alpha servers only know about dropped items if the client tells them. The caller has to remove the item from the inventory.
     *
     * @return false if the item doesn't exist on the server and can't be dropped.
     */
    public static boolean dropItem(final UserConnection connection, final ItemStack stack) {
        final Item item = Protocola1_2_3_5_1_2_6Tob1_0_1_1_1.fixItem(convertItem(stack));
        if (item == null) {
            return false;
        }
        connection.getChannel().eventLoop().execute(() -> Protocola1_2_3_5_1_2_6Tob1_0_1_1_1.dropItem(connection, item, false));
        return true;
    }

    private static Item convertItem(final ItemStack stack) {
        if (!stack.isEmpty()) {
            final Item item = ViaFabricPlus.api().conversions().translateItem(stack, LegacyProtocolVersion.b1_8tob1_8_1);
            if (item != null) {
                return item.copy();
            }
        }
        return null;
    }

    @Override
    public Item[] getMainInventoryItems(UserConnection connection) {
        final Player player = Minecraft.getInstance().player;
        if (player == null) {
            return new Item[37];
        } else {
            return convertItems(player.getInventory().getNonEquipmentItems());
        }
    }

    @Override
    public Item[] getCraftingInventoryItems(UserConnection connection) {
        final Player player = Minecraft.getInstance().player;
        if (player == null) {
            return new Item[4];
        } else {
            return convertItems(player.inventoryMenu.getCraftSlots().getItems());
        }
    }

    @Override
    public Item[] getArmorInventoryItems(UserConnection connection) {
        final Player player = Minecraft.getInstance().player;
        final Item[] items = new Item[4];
        if (player != null) {
            final Inventory inventory = player.getInventory();
            items[0] = convertItem(inventory.equipment.get(EquipmentSlot.FEET));
            items[1] = convertItem(inventory.equipment.get(EquipmentSlot.LEGS));
            items[2] = convertItem(inventory.equipment.get(EquipmentSlot.CHEST));
            items[3] = convertItem(inventory.equipment.get(EquipmentSlot.HEAD));
        }

        return items;
    }

    @Override
    public Item[] getContainerItems(UserConnection connection) {
        final Player player = Minecraft.getInstance().player;
        if (player == null) {
            return new Item[37];
        } else {
            return convertItems(player.containerMenu.getItems());
        }
    }

    @Override
    public void addToInventory(UserConnection connection, Item item) {
        final Player player = Minecraft.getInstance().player;
        player.getInventory().add(ViaFabricPlus.api().conversions().translateItem(item, LegacyProtocolVersion.b1_8tob1_8_1));
    }

}
