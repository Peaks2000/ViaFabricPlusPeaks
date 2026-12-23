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
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MixinMultiPlayerGameMode {

    @Shadow
    protected abstract void ensureHasSentCarriedItem();

    /**
     * Alpha servers don't know the inventory of the player, nothing would ever remove the dropped item if the client doesn't do it.
     * The item has to be passed on directly, because reading it from the inventory later would lose the last one of a stack.
     */
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void dropFromClientSideInventory(final LocalPlayer player, final boolean all, final CallbackInfo ci) {
        final UserConnection connection = ViaFabricPlus.api().protocolTranslation().userConnection();
        if (connection == null || !ViaFabricPlusAlphaInventoryProvider.isInventoryClientSide()) {
            return;
        }

        ci.cancel();
        this.ensureHasSentCarriedItem();
        if (ViaFabricPlusAlphaInventoryProvider.dropItem(connection, player.getInventory().getSelectedItem().copyWithCount(1))) {
            player.getInventory().removeFromSelected(false);
        }
    }

}
