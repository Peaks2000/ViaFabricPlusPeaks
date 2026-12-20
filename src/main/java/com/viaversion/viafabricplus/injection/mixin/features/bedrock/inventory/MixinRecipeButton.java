/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RecipeButton.class)
public abstract class MixinRecipeButton {

    // Vanilla uses this flag to draw a second, offset result icon. Leave the collection
    // and its multiple-recipe indicator intact so right-click still opens every variant.
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeButton;allRecipesHaveSameResultDisplay(Ljava/util/List;)Z"))
    private boolean singleBedrockResultIcon(final boolean sameResult) {
        if (!sameResult || ProtocolTranslator.isBedrock()) {
            return false;
        }
        // A ViaProxyPeaks connection uses Java on this side and forwards ViaBedrock's brand.
        final var connection = Minecraft.getInstance().getConnection();
        final String brand = connection != null ? connection.serverBrand() : null;
        if (brand == null) {
            return true;
        }
        final int prefix = brand.startsWith("ViaProxy (") ? brand.indexOf(") -> ") : -1;
        final String serverBrand = prefix == -1 ? brand : brand.substring(prefix + ") -> ".length());
        return !(serverBrand.startsWith("Bedrock v: ") || serverBrand.startsWith("Bedrock @") && serverBrand.contains(" v: "));
    }

}
