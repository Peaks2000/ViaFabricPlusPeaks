/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2027 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2027 ViaVersion and contributors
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

package com.viaversion.viafabricplus.injection.mixin.features.b1_0;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.protocoltranslator.impl.provider.vialegacy.ViaFabricPlusAlphaInventoryProvider;
import com.viaversion.viaversion.api.connection.UserConnection;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayer {

    /**
     * Alpha servers don't know about open containers, so the client has to drop everything which doesn't stay in there.
     */
    @Inject(method = "clientSideCloseContainer", at = @At("HEAD"))
    private void dropRemainingItems(final CallbackInfo ci) {
        final UserConnection connection = ViaFabricPlus.api().protocolTranslation().userConnection();
        if (connection == null || !ViaFabricPlusAlphaInventoryProvider.isInventoryClientSide()) {
            return;
        }

        final AbstractContainerMenu menu = ((LocalPlayer) (Object) this).containerMenu;
        if (menu instanceof final AbstractCraftingMenu craftingMenu) {
            for (final Slot slot : craftingMenu.getInputGridSlots()) {
                if (ViaFabricPlusAlphaInventoryProvider.dropItem(connection, slot.getItem())) {
                    slot.set(ItemStack.EMPTY);
                }
            }
        }
        if (ViaFabricPlusAlphaInventoryProvider.dropItem(connection, menu.getCarried())) {
            menu.setCarried(ItemStack.EMPTY);
        }
    }

}
