/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import java.util.concurrent.CompletableFuture;
import net.jpountz.xxhash.XXHashFactory;
import net.raphimc.viabedrock.protocol.provider.impl.InMemoryBlobCacheProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BlobCacheTest {

    private final BlobCache cache = new BlobCache(null, new InMemoryBlobCacheProvider());
    private final byte[] data = {1, 2, 3};
    private final long hash = XXHashFactory.fastestInstance().hash64().hash(data, 0, data.length, 0);

    @Test
    void repeatedSectionsShareOneValidatedResponseWithoutSharingWritableBytes() {
        final var readers = new CompletableFuture<?>[4096];
        for (int i = 0; i < readers.length; i++) {
            readers[i] = cache.getBlob(hash);
        }
        assertThrows(IllegalStateException.class, () -> cache.addBlob(hash, new byte[]{4}));
        assertFalse(readers[0].isDone());
        cache.addBlob(hash, data);
        for (var reader : readers) {
            final byte[] result = (byte[]) reader.getNow(null);
            assertArrayEquals(data, result);
            assertNotSame(data, result);
            result[0] = 99;
        }
        cache.getBlob(hash).join()[0] = 42;
        assertArrayEquals(new byte[]{1, 2, 3}, cache.getBlob(hash).join());
    }

    @Test
    void overlappingSingleAndCombinedReadsPreserveWireOrder() {
        final byte[] other = {4};
        final long otherHash = XXHashFactory.fastestInstance().hash64().hash(other, 0, other.length, 0);
        final var single = cache.getBlob(hash);
        final var combined = cache.getBlob(otherHash, hash);
        final var later = cache.getBlob(otherHash);
        cache.addBlob(hash, data);
        assertArrayEquals(data, single.getNow(null));
        assertFalse(combined.isDone());
        cache.addBlob(otherHash, other);
        assertArrayEquals(other, later.getNow(null));
        assertArrayEquals(new byte[]{4, 1, 2, 3}, combined.getNow(null));
    }
}
