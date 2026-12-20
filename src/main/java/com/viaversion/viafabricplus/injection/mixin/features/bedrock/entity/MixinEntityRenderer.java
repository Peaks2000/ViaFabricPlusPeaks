/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.entity;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockDisplayLight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
    private int sampleBedrockModelLight(final int light, final Entity entity, final float partialTick,
                                         @Local final BlockPos origin) {
        if (!(entity instanceof Display.ItemDisplay display) || display.itemRenderState() == null
            || !BedrockDisplayLight.isModel(display.itemRenderState().itemStack().get(DataComponents.ITEM_MODEL))) {
            return light;
        }
        final var listener = Minecraft.getInstance().getConnection();
        if (listener == null || !ProtocolTranslator.isBedrock(((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion())) {
            return light;
        }
        return BedrockDisplayLight.sample(display.level(), origin, light);
    }

    @Inject(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
        at = @At("RETURN"))
    private void hideBedrockDefaultEntityNames(final Entity entity, final EntityRenderState state,
                                                final float partialTick, final double nameRange,
                                                final double scoreRange, final CallbackInfo ci) {
        if (state.nameTag == null || entity instanceof Player || entity.hasCustomName()) {
            return;
        }

        final var listener = Minecraft.getInstance().getConnection();
        if (listener != null && ProtocolTranslator.isBedrock(((IConnection) listener.getConnection()).viaFabricPlus$getTargetVersion())) {
            state.nameTag = null;
        }
    }

}
