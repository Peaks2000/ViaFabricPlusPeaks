/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.injection.mixin.features.bedrock.movement;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractHorse.class)
public abstract class MixinAbstractHorse extends Entity {

    public MixinAbstractHorse(final EntityType<?> type, final Level level) {
        super(type, level);
    }

    // A Bedrock horse turns gradually towards its rider's view, faster as it closes the last
    // 45 degrees. Java snaps to it at once. Measured on Bedrock Dedicated Server 1.26.70.
    @ModifyReturnValue(method = "getRiddenRotation", at = @At("RETURN"))
    private Vec2 turnGradually(final Vec2 rotation, final LivingEntity controller) {
        if (!ProtocolTranslator.isBedrock()) {
            return rotation;
        }
        final float remaining = Mth.wrapDegrees(rotation.y - this.getYRot());
        final float rate = Math.max(0.126F, 0.35F * (1F - Math.abs(remaining) / 45F));
        return new Vec2(rotation.x, this.getYRot() + remaining * rate);
    }

    // Java dampens the keys to 98% before they reach the horse. Bedrock uses them in full, which
    // makes fast horses drift far enough from the server to be corrected.
    @ModifyReturnValue(method = "getRiddenInput", at = @At("RETURN"))
    private Vec3 useFullInput(final Vec3 input) {
        return ProtocolTranslator.isBedrock() ? input.scale(1D / 0.98D) : input;
    }

}
