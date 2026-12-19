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

package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viaversion.api.Via;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.minecraft.util.Util;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.protocol.provider.ResourcePackProvider;
import net.raphimc.viabedrock.protocol.provider.impl.InMemoryResourcePackProvider;

public final class BedrockPackCache {
    private BedrockPackCache() {
    }

    public record Result(int removed, int failed) { }

    public static CompletableFuture<Result> clear(final Executor client) {
        // Both Bedrock runtimes share one disk folder but have separate memory providers.
        return CompletableFuture.supplyAsync(() -> {
            try {
                return clearDisk(ViaBedrock.getPlatform().getServerPacksFolder().toPath());
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.ioPool()).thenApplyAsync(result -> {
            try {
                clearMemory();
                return result;
            } catch (ReflectiveOperationException e) {
                throw new CompletionException(e);
            }
        }, client);
    }

    static Result clearDisk(final Path folder) throws IOException {
        if (Files.isSymbolicLink(folder.getParent()) || Files.isSymbolicLink(folder)) {
            throw new IOException("Refusing to follow a linked Bedrock cache directory");
        }
        int removed = 0, failed = 0;
        try (var entries = Files.newDirectoryStream(folder, "*.mcpack")) {
            for (final Path path : entries) {
                if (!isPackKey(path.getFileName().toString())) continue;
                try {
                    if (Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isRegularFile()
                        && Files.deleteIfExists(path)) removed++;
                } catch (NoSuchFileException ignored) {
                    // Already gone.
                } catch (IOException e) {
                    failed++;
                }
            }
        } catch (NoSuchFileException ignored) {
            // Nothing downloaded yet.
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
        return new Result(removed, failed);
    }

    // DiskResourcePackProvider names downloads <UUID>_<version>.mcpack.
    private static boolean isPackKey(final String name) {
        if (name.length() <= 44 || name.charAt(36) != '_') return false;
        try {
            return UUID.fromString(name.substring(0, 36)).toString().equalsIgnoreCase(name.substring(0, 36));
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private static void clearMemory() throws ReflectiveOperationException {
        final var providers = Via.getManager().getProviders();
        if (providers.get(ResourcePackProvider.class).getClass() == InMemoryResourcePackProvider.class) {
            providers.use(ResourcePackProvider.class, new InMemoryResourcePackProvider());
        }
        CompatibilityViaBedrockRuntime.clearMemoryPackCache();
    }
}
