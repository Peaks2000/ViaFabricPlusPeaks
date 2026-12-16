/*
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.api.resourcepack.content;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

final class SharedLanguageCacheTest {
    @Test
    void simultaneousLoginsShareOneParsedLanguageFile() throws Exception {
        final var pack = new InMemoryContent();
        final String path = "texts/en_US.lang";
        pack.putString(path, "## shared vanilla pack\njoin=Joined\nleave=Left\n".repeat(100));
        final int clients = 8;
        final var start = new CyclicBarrier(clients);
        try (var pool = Executors.newFixedThreadPool(clients)) {
            final var reads = new ArrayList<Future<Map<String, String>>>();
            for (int i = 0; i < clients; i++) {
                reads.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return pack.getLang(path);
                }));
            }
            for (var read : reads) {
                final var messages = read.get(10, TimeUnit.SECONDS);
                assertEquals(Map.of("join", "Joined", "leave", "Left"), messages);
                assertSame(pack.getLang(path), messages);
            }
        }
    }
}
