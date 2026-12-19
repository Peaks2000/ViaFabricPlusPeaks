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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BedrockPackCacheTest {
    @TempDir Path root;

    @Test
    void removesOnlyDownloadedBedrockPacksAndCanRunAgain() throws IOException {
        final Path folder = Files.createDirectories(root.resolve("viabedrock/server_packs"));
        Files.createFile(folder.resolve(UUID.randomUUID() + "_1.0.0.mcpack"));
        Files.createFile(folder.resolve(UUID.randomUUID() + "_2.1.mcpack"));
        final Path user = Files.createFile(folder.resolve("personal.mcpack"));
        final Path other = Files.createFile(folder.resolve(UUID.randomUUID() + "_1.0.zip"));
        final Path sub = Files.createDirectory(folder.resolve(UUID.randomUUID() + "_1.mcpack"));
        final Path blob = Files.createFile(folder.getParent().resolve("blob_cache"));
        assertEquals(new BedrockPackCache.Result(2, 0), BedrockPackCache.clearDisk(folder));
        assertEquals(new BedrockPackCache.Result(0, 0), BedrockPackCache.clearDisk(folder));
        assertTrue(Files.exists(user) && Files.exists(other) && Files.exists(sub) && Files.exists(blob));
    }

    @Test
    void missingCacheStaysMissing() throws IOException {
        assertEquals(new BedrockPackCache.Result(0, 0), BedrockPackCache.clearDisk(root.resolve("missing")));
        assertEquals(0, root.toFile().list().length);
    }

    @Test
    void avoidsSymbolicLinks() throws IOException {
        final Path outside = Files.createDirectory(root.resolve("outside"));
        final Path pack = Files.createFile(outside.resolve(UUID.randomUUID() + "_1.0.0.mcpack"));
        final Path folder = Files.createDirectory(root.resolve("packs"));
        final Path link;
        try {
            link = Files.createSymbolicLink(folder.resolve(pack.getFileName()), pack);
        } catch (IOException | UnsupportedOperationException unavailable) {
            org.junit.jupiter.api.Assumptions.abort("Symbolic links unavailable");
            return;
        }
        assertEquals(0, BedrockPackCache.clearDisk(folder).removed());
        final Path alias = Files.createSymbolicLink(root.resolve("alias"), outside);
        assertThrows(IOException.class, () -> BedrockPackCache.clearDisk(alias));
        assertTrue(Files.isSymbolicLink(link) && Files.exists(pack));
    }
}
