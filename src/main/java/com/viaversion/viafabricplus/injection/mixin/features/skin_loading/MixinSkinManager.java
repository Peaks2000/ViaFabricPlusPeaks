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

package com.viaversion.viafabricplus.injection.mixin.features.skin_loading;

import com.viaversion.viafabricplus.injection.access.core.ISkinManager;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkinManager.class)
public abstract class MixinSkinManager implements ISkinManager {

    @Unique
    private Path viaFabricPlus$cacheDirectory;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void captureCacheDirectory(final Path root, final Services services,
                                       final SkinTextureDownloader downloader, final Executor executor,
                                       final CallbackInfo ci) {
        this.viaFabricPlus$cacheDirectory = root;
    }

    @Override
    public Path viaFabricPlus$cacheDirectory() {
        return this.viaFabricPlus$cacheDirectory;
    }
}
