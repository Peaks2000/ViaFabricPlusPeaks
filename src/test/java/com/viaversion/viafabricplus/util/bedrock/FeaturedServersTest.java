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

import com.google.common.net.HostAndPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class FeaturedServersTest {

    @Test
    void minevilleShowsLowBanRisk() {
        final var mineville = FeaturedServers.SERVERS.stream().filter(server -> server.name().equals("Mineville")).findFirst().orElseThrow();
        assertEquals(FeaturedServers.BanRisk.LOW, mineville.banRisk());
    }

    @Test
    void everyFeaturedServerUsesTheProtectionWarning() {
        for (final FeaturedServers.Server server : FeaturedServers.SERVERS) {
            final String host = HostAndPort.fromString(server.address()).getHost();
            assertTrue(CompatibilityViaBedrockRuntime.isProtectedServer(host, true), host);
            assertTrue(CompatibilityViaBedrockRuntime.isProtectedServer(host.toUpperCase(java.util.Locale.ROOT) + ".", true), host);
            assertFalse(CompatibilityViaBedrockRuntime.isProtectedServer(host, false), host);
            for (final String domain : server.domains()) {
                assertTrue(CompatibilityViaBedrockRuntime.isProtectedServer("region." + domain, true), domain);
                assertFalse(CompatibilityViaBedrockRuntime.isProtectedServer("not" + domain, true), domain);
                assertFalse(CompatibilityViaBedrockRuntime.isProtectedServer(domain + ".example.org", true), domain);
            }
        }
    }

}
