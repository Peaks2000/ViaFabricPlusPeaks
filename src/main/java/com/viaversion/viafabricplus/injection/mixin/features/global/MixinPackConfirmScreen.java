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

package com.viaversion.viafabricplus.injection.mixin.features.global;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.viaversion.viafabricplus.features.global.JoinWithoutPack;
import com.viaversion.viafabricplus.injection.access.core.IPackListener;
import com.viaversion.viafabricplus.injection.access.core.IPendingPack;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockRealmPacks;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl$PackConfirmScreen")
public abstract class MixinPackConfirmScreen extends ConfirmScreen {

    @Shadow
    @Final
    private List<?> requests;

    @Shadow
    @Final
    private Screen parentScreen;

    @Shadow
    @Final
    ClientCommonPacketListenerImpl this$0;

    public MixinPackConfirmScreen(BooleanConsumer callback, Component title, Component message) {
        super(callback, title, message);
    }

    @WrapWithCondition(method = "lambda$new$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ServerList;saveSingleServer(Lnet/minecraft/client/multiplayer/ServerData;)V"))
    private static boolean savePackChoice(final ServerData server) {
        if (!(server instanceof BedrockRealmPacks.RealmEntry realm)) return true;
        realm.rememberChoice();
        return false;
    }

    @Override
    protected void addButtons(LinearLayout layout) {
        final Component label = Component.translatable("resource_pack.viafabricplus.join_without_pack");
        if (this.noButtonComponent == CommonComponents.GUI_DISCONNECT) { // The server requires the pack
            super.addButtons(layout);
            // Three buttons have to fit a 320 pixel wide screen
            this.yesButton.setWidth(100);
            this.noButton.setWidth(100);
            layout.addChild(Button.builder(label, button -> this.viaFabricPlus$join(false)).width(100).build());
        } else if (ProtocolTranslator.isBedrock()) {
            // Takes the place of "No", which would also save the choice for the server
            this.yesButton = layout.addChild(Button.builder(this.yesButtonComponent, button -> this.callback.accept(true)).build());
            this.noButton = layout.addChild(Button.builder(label, button -> this.viaFabricPlus$join(true)).build());
        } else {
            super.addButtons(layout);
        }
    }

    @Unique
    private void viaFabricPlus$join(final boolean bedrock) {
        final Connection connection = ((IPackListener) this.this$0).viaFabricPlus$packConnection();
        this.minecraft.gui.setScreen(this.parentScreen);
        for (final Object request : this.requests) {
            if (bedrock) {
                JoinWithoutPack.decline(connection, ((IPendingPack) request).viaFabricPlus$id());
            } else {
                JoinWithoutPack.pretendLoaded(connection, ((IPendingPack) request).viaFabricPlus$id());
            }
        }
    }

}
