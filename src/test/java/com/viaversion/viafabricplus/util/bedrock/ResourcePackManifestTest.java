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

import com.viaversion.viaversion.libs.gson.JsonSyntaxException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.zip.ZipException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.resourcepack.content.ZipContent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PackType;
import net.raphimc.viabedrock.protocol.storage.ResourcePackDownloadTracker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ResourcePackManifestTest {
    private static final UUID ID = UUID.fromString("e962aad6-901f-4a97-bfa7-95d9ffeed1bd");
    private static final String MANIFEST = """
            {"format_version":2,"header":{"uuid":"%s","version":[1,2,3],"name":"https://example.org/*x*/"}
            """.formatted(ID) + "\n".repeat(24) + "}\n";

    @Test
    void acceptsStoredEntriesWithDataDescriptorsAndChecksTheirCrc() throws Exception {
        // Python zipfile writing a STORED manifest and DEFLATED texture to a non-seekable stream.
        byte[] archive = Base64.getMimeDecoder().decode("""
                UEsDBBQACAAAAAAAIQAAAAAAAAAAAAAAAAANAAAAbWFuaWZlc3QuanNvbnsiZm9ybWF0X3ZlcnNp
                b24iOjIsImhlYWRlciI6eyJ1dWlkIjoiZTk2MmFhZDYtOTAxZi00YTk3LWJmYTctOTVkOWZmZWVk
                MWJkIiwidmVyc2lvbiI6WzEsMiwzXSwibmFtZSI6IlN0b3JlZCJ9fVBLBwj+/ekwbwAAAG8AAABQ
                SwMEFAAIAAgAAAAhAAAAAAAAAAAAAAAAABUAAAB0ZXh0dXJlcy9leGFtcGxlLmpzb26rrgUAUEsH
                CEO/pqMEAAAAAgAAAFBLAQIUAxQACAAAAAAAIQD+/ekwbwAAAG8AAAANAAAAAAAAAAAAAACAAQAA
                AABtYW5pZmVzdC5qc29uUEsBAhQDFAAIAAgAAAAhAEO/pqMEAAAAAgAAABUAAAAAAAAAAAAAAIAB
                qgAAAHRleHR1cmVzL2V4YW1wbGUuanNvblBLBQYAAAAAAgACAH4AAADxAAAAAAA=
                """);
        assertEquals(ID, new ResourcePack(new ZipContent(archive)).id());
        var download = new ResourcePackDownloadTracker().add("test", archive.length, archive.length,
                MessageDigest.getInstance("SHA-256").digest(archive), false, PackType.Resources);
        var pack = download.processDataChunk(0, archive);
        assertEquals(ID, pack.id());
        assertEquals("{}", pack.content().getString("textures/example.json"));

        archive[50] ^= 1; // Flip one byte inside the stored manifest.
        assertThrows(ZipException.class, () -> new ZipContent(archive));
    }

    @Test
    void validManifestUsesOriginalContentReaderOnce() {
        final var content = new InMemoryContent() {
            int reads;

            @Override
            public String getString(String path) {
                assertEquals("manifest.json", path);
                reads++;
                return super.getString(path);
            }
        };
        content.putString("manifest.json", MANIFEST);
        assertEquals(ID, new ResourcePack(content).id());
        assertEquals(1, content.reads);
    }

    @Test
    void acceptsCommentsAfterCompleteManifestOnFinalDownloadChunk() throws Exception {
        for (String suffix : List.of("", "// comment", "/* } */", "// first\r\n /* second */  ")) {
            final var content = new InMemoryContent();
            content.putString("manifest.json", MANIFEST + suffix);
            content.putString("textures/example.json", "{}");
            byte[] archive = content.toZip();
            int split = archive.length / 2 + 1;
            var download = new ResourcePackDownloadTracker().add("test", archive.length, split,
                    MessageDigest.getInstance("SHA-256").digest(archive), false, PackType.Resources);
            assertNull(download.processDataChunk(0, Arrays.copyOf(archive, split)));
            ResourcePack pack = download.processDataChunk(1, Arrays.copyOfRange(archive, split, archive.length));
            assertEquals(ID, pack.id());
            assertEquals("1.2.3", pack.version());
            assertEquals("https://example.org/*x*/", pack.name());
            assertEquals(MANIFEST + suffix, pack.content().getString("manifest.json"));
            assertEquals("{}", pack.content().getString("textures/example.json"));
            assertEquals(pack.key(), new ResourcePack(pack.content()).key());
        }
    }

    @Test
    void preservesNestedLegacyManifestAndVersionThreeHandling() {
        final var content = new InMemoryContent();
        content.putString("sub/pack_manifest.json", MANIFEST.replace(":2,", ":3,").replace("[1,2,3]", "\"1.2.3\"") + "// note");
        assertEquals("1.2.3", new ResourcePack(content).version());
    }

    @Test
    void rejectsBrokenDocumentsAndExtraData() {
        for (String value : List.of(MANIFEST + "{}", MANIFEST + "/* unfinished", MANIFEST + "// note\n{}",
                MANIFEST + "/junk", MANIFEST + "/* note */ false", "{\"header\": // truncated",
                MANIFEST.replace(":2,", ":99,") + "// note", MANIFEST.replace(ID.toString(), "bad-id") + "// note")) {
            final var content = new InMemoryContent();
            content.putString("manifest.json", value);
            assertThrows(RuntimeException.class, () -> new ResourcePack(content), value);
        }
    }

    @Test
    void leavesOtherJsonAndHashVerificationUnchanged() throws Exception {
        final var content = new InMemoryContent();
        content.putString("manifest.json", MANIFEST + "// note");
        content.putString("textures/example.json", "{} // note");
        assertThrows(JsonSyntaxException.class, () -> content.getJson("textures/example.json"));
        byte[] archive = content.toZip();
        var download = new ResourcePackDownloadTracker().add("test", archive.length, archive.length,
                new byte[32], false, PackType.Resources);
        RuntimeException error = assertThrows(RuntimeException.class, () -> download.processDataChunk(0, archive));
        assertEquals("Hash mismatch", error.getCause().getMessage());
    }
}
