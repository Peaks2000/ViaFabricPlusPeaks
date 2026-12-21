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

package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.viaversion.viafabricplus.injection.access.v26_2.IBlockStatePredictionHandler;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.util.bedrock.BedrockBridge;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class MixinCamera {

    @Shadow
    private Entity entity;

    @Unique
    private double viaFabricPlus$previousRise;

    @Unique
    private int viaFabricPlus$takeoffTicks;

    // Camera.tick runs before the level advances its entities. A placement
    // arriving near the apex must never start easing an in-flight jump.
    @Inject(method = "tick", at = @At("HEAD"))
    private void rememberTowerRise(final CallbackInfo ci) {
        if (!(this.entity instanceof LocalPlayer player)) {
            this.viaFabricPlus$takeoffTicks = 0;
            return;
        }
        this.viaFabricPlus$previousRise = player.getY() - player.yo;
        if (this.viaFabricPlus$takeoffTicks > 0) this.viaFabricPlus$takeoffTicks--;
        if (!player.onGround() || !BedrockBridge.straightDown(player.getXRot(), player.getDeltaMovement())
            || !(player.getMainHandItem().getItem() instanceof BlockItem) || !ProtocolTranslator.isBedrock()) return;

        final Minecraft game = Minecraft.getInstance();
        if (game.player != player || game.level == null || !game.options.keyUse.isDown() || !game.options.keyJump.isDown()
            || !game.options.getCameraType().isFirstPerson()) return;
        final var tower = ((IBlockStatePredictionHandler) game.level.getBlockStatePredictionHandler()).viaFabricPlus$tower();
        if (tower.canPredict(player.blockPosition().below(), player.tickCount)) {
            this.viaFabricPlus$takeoffTicks = 3;
            this.viaFabricPlus$previousRise = 0D;
        }
    }

    @ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/Mth;lerp(DDD)D", ordinal = 1))
    private double easeTowerTakeoff(final double y, final float partial) {
        if (this.viaFabricPlus$takeoffTicks == 0 || !(this.entity instanceof LocalPlayer player) || player.getY() <= player.yo
            || !BedrockBridge.straightDown(player.getXRot(), player.getDeltaMovement())
            || player.isPassenger() || player.getAbilities().flying || player.isInWater() || player.isInLava() || !ProtocolTranslator.isBedrock()) return y;

        final Minecraft game = Minecraft.getInstance();
        if (game.player != player || game.level == null || !game.options.getCameraType().isFirstPerson()) return y;
        final var tower = ((IBlockStatePredictionHandler) game.level.getBlockStatePredictionHandler()).viaFabricPlus$tower();
        return tower.cameraY(player.blockPosition(), player.tickCount, y, this.viaFabricPlus$previousRise, player.getY() - player.yo, partial);
    }

}
