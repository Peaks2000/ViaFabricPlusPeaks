/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static net.minecraft.client.multiplayer.ServerData.ServerPackStatus.*;
import static org.junit.jupiter.api.Assertions.*;

final class BedrockRealmPacksTest {
    @TempDir
    Path directory;

    @BeforeAll
    static void init() {
        SharedConstants.tryDetectVersion();
    }

    @Test
    void acceptanceFollowsOnlyTheRealmAcrossRestarts() throws IOException {
        final var entry = new BedrockRealmPacks(directory).entry(101, "First", "old.example");
        assertEquals(PROMPT, entry.getResourcePackStatus());
        entry.setResourcePackStatus(ENABLED);
        entry.rememberChoice();

        final var restarted = new BedrockRealmPacks(directory);
        assertEquals(ENABLED, restarted.entry(101, "Renamed", "new.example").getResourcePackStatus());
        assertEquals(PROMPT, restarted.entry(102, "First", "old.example").getResourcePackStatus());
        final String json = Files.readString(directory.resolve("bedrock_realm_packs.json"));
        assertFalse(json.contains("First"));
        assertFalse(json.contains("old.example"));

        restarted.clear();
        assertEquals(PROMPT, new BedrockRealmPacks(directory).entry(101, "First", "old.example").getResourcePackStatus());
    }

    @Test
    void skippingOrDecliningDoesNotChangeTheNextJoin() {
        final var packs = new BedrockRealmPacks(directory);
        final var entry = packs.entry(101, "First", "old.example");
        entry.rememberChoice();
        entry.setResourcePackStatus(DISABLED);
        entry.rememberChoice();
        assertEquals(PROMPT, packs.entry(101, "First", "old.example").getResourcePackStatus());
        assertFalse(Files.exists(directory.resolve("bedrock_realm_packs.json")));
    }

    @Test
    void transferDoesNotInheritOrGrantPermission() {
        final var packs = new BedrockRealmPacks(directory);
        final var entry = packs.entry(101, "First", "old.example");
        entry.setResourcePackStatus(ENABLED);
        entry.rememberChoice();
        entry.detachForTransfer();
        assertFalse(entry.isRealm());
        assertEquals(PROMPT, entry.getResourcePackStatus());
        assertEquals(ENABLED, packs.entry(101, "First", "old.example").getResourcePackStatus());

        final var other = packs.entry(102, "Other", "new.example");
        other.detachForTransfer();
        other.setResourcePackStatus(ENABLED);
        other.rememberChoice();
        assertEquals(PROMPT, packs.entry(102, "Other", "new.example").getResourcePackStatus());
    }

    @Test
    void invalidEntriesCannotGrantPermission() throws IOException {
        Files.writeString(directory.resolve("bedrock_realm_packs.json"), """
            {"bad":true,"-1":true,"0":true,"1":"true","2":false,"3":{},"4":true}
            """);
        final var packs = new BedrockRealmPacks(directory);
        for (long id = -1; id <= 3; id++) {
            assertEquals(PROMPT, packs.entry(id, null, "old.example").getResourcePackStatus());
        }
        assertEquals(ENABLED, packs.entry(4, null, "old.example").getResourcePackStatus());
    }
}
