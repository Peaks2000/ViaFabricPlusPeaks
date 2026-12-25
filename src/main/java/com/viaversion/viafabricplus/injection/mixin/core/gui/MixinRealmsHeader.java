/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.core.gui;

import com.mojang.realmsclient.gui.RealmsHeader;
import com.viaversion.viafabricplus.screen.impl.realms.BedrockRealmsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RealmsHeader.class)
public abstract class MixinRealmsHeader {

    @Shadow
    @Final
    private Screen screen;

    // Both the list and the trial page use this 90 x 44 slot to the left of the logo.
    @ModifyArg(
        method = "createLayout",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/layouts/FrameLayout;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;Ljava/util/function/Consumer;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
            ordinal = 0
        ),
        index = 0
    )
    private LayoutElement addBedrockRealmsShortcut(final LayoutElement joinRealm) {
        final int width = 86; // Leave four pixels between the buttons and the logo.
        final LinearLayout buttons = LinearLayout.vertical().spacing(2);
        if (joinRealm instanceof Button button) button.setWidth(width);
        buttons.addChild(joinRealm);
        buttons.addChild(Button.builder(BedrockRealmsScreen.INSTANCE.getTitle(), _ -> BedrockRealmsScreen.INSTANCE.open(this.screen))
            .width(width).build());
        return buttons;
    }

}
