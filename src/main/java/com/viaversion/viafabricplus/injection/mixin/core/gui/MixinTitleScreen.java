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

package com.viaversion.viafabricplus.injection.mixin.core.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viaversion.viafabricplus.screen.impl.realms.BedrockRealmsScreen;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TitleScreen.class)
public abstract class MixinTitleScreen extends Screen {

    @Unique
    private Button viaFabricPlus$realmsButton;

    protected MixinTitleScreen(final Component title) {
        super(title);
    }

    @WrapOperation(
        method = "createNormalMenuOptions",
        slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=menu.online")),
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;",
            ordinal = 0
        )
    )
    private Button.Builder replaceRealmsAction(final Component message, final Button.OnPress onPress, final Operation<Button.Builder> original) {
        if (!BedrockSettings.INSTANCE.showBedrockRealmsOnMainMenu.getValue()) {
            return original.call(message, onPress);
        }
        // Keep the original message here so other mods hooking createNormalMenuOptions can still locate the Realms button.
        return original.call(message, (Button.OnPress) _ -> BedrockRealmsScreen.INSTANCE.open(this));
    }

    @WrapOperation(
        method = "createNormalMenuOptions",
        slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=menu.online")),
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/Button$Builder;build()Lnet/minecraft/client/gui/components/Button;",
            ordinal = 0
        )
    )
    private Button captureRealmsButton(final Button.Builder instance, final Operation<Button> original) {
        final Button button = original.call(instance);
        this.viaFabricPlus$realmsButton = BedrockSettings.INSTANCE.showBedrockRealmsOnMainMenu.getValue() ? button : null;
        return button;
    }

    // Mod Menu locates menu.online in Fabric's AFTER_INIT event, after TitleScreen.init has returned.
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void renameRealmsButton(final CallbackInfo ci) {
        if (this.viaFabricPlus$realmsButton != null) {
            this.viaFabricPlus$realmsButton.setMessage(BedrockRealmsScreen.INSTANCE.getTitle());
            this.viaFabricPlus$realmsButton = null;
        }
    }

    @Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true)
    private void disableJavaRealmsNotifications(final CallbackInfoReturnable<Boolean> cir) {
        if (BedrockSettings.INSTANCE.showBedrockRealmsOnMainMenu.getValue()) {
            cir.setReturnValue(false);
        }
    }

}
