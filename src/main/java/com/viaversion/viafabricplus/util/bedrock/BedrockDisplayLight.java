/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LightLayer;

public final class BedrockDisplayLight {

    private static final Direction[] FACES = Direction.values();

    public static boolean isModel(final Identifier model) {
        return model != null && model.getNamespace().equals("viabedrock")
            && (model.getPath().startsWith("entities/") || model.getPath().startsWith("custom_blocks/"));
    }

    // An item display's origin can be inside its opaque carrier or the floor.
    // Sample the exposed faces without replacing the world's sky or block light.
    public static int sample(final BlockAndLightGetter level, final BlockPos origin, final int original) {
        int block = LightCoordsUtil.block(original);
        int sky = LightCoordsUtil.sky(original);
        final BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
        for (final Direction direction : FACES) {
            adjacent.setWithOffset(origin, direction);
            if (block < 15) block = Math.max(block, level.getBrightness(LightLayer.BLOCK, adjacent));
            if (sky < 15) sky = Math.max(sky, level.getBrightness(LightLayer.SKY, adjacent));
            if (block == 15 && sky == 15) break;
        }
        return LightCoordsUtil.pack(block, sky);
    }

    private BedrockDisplayLight() { }
}
