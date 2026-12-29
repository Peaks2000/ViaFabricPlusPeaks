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

import java.util.List;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.resourcepack.definition.ParticleDefinitions.ParticleDefinition;
import net.raphimc.viabedrock.protocol.storage.ParticleTracker;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BedrockParticleFallbackTest {

    @Test void spriteAndLocalNameWorkAcrossNamespaces() {
        for (String prefix : List.of("town:", "adventure:", "effects:")) {
            assertEquals("minecraft:snowflake_particle", new ParticleDefinition(prefix + "trail.icicles").fallback());
            assertEquals("minecraft:heart_particle", new ParticleDefinition(prefix + "bearpaw").fallback());
            assertEquals("minecraft:glow_particle", new ParticleDefinition(prefix + "trail_aurora").fallback());
            assertEquals("minecraft:endrod", new ParticleDefinition(prefix + "diamond_shine").fallback());
            assertEquals("minecraft:basic_flame_particle", new ParticleDefinition(prefix + "custom", "textures/fx/flames.png").fallback());
        }
    }

    @Test void noGuessFromVanillaNamespaceDirectoryOrPartialWords() {
        assertNull(new ParticleDefinition("minecraft:unknown_snow", "textures/heart.png").fallback());
        assertNull(new ParticleDefinition("flame:cosmetic", "textures/snow/sprite.png").fallback());
        assertNull(new ParticleDefinition("sky:hearth").fallback());
        assertNull(new ParticleDefinition("sky:smokestack").fallback());
        assertNull(new ParticleDefinition("unqualified").fallback());
    }

    @Test void activePackControlsFallbackAndUnknownEffectsStayUnknown() {
        final var storage = new ResourcePackStorage(List.of(pack("snowflake", 1), pack("fire", 2)));
        assertEquals("minecraft:snowflake_particle", storage.getParticles().get("garden:display").fallback());
        assertNull(storage.getParticles().get("garden:absent"));
    }

    private static ResourcePack pack(final String sprite, final int version) {
        final var pack = new InMemoryContent();
        pack.putString("manifest.json", """
            {"format_version":1,"header":{"name":"Test",
            "uuid":"4edbc40b-fecb-4ef9-970b-1268c6883e0%d","version":[1,0,0]}}
            """.formatted(version));
        pack.putString("particles/effect.json", """
            {"particle_effect":{"description":{"identifier":"garden:display",
            "basic_render_parameters":{"texture":"textures/fx/%s"}}}}
            """.formatted(sprite));
        return new ResourcePack(pack);
    }

    @Test void decorativeBurstsAndWarningsRemainBounded() {
        final var tracker = new ParticleTracker();
        for (int i = 0; i < 10; i++) {
            assertEquals(i < 3, tracker.allowDecoration(0));
        }
        assertTrue(tracker.allowDecoration(50_000_000L));
        assertTrue(tracker.firstUnknown("garden:absent"));
        assertFalse(tracker.firstUnknown("garden:absent"));
    }
}
