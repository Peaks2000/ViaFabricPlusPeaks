/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PackType;
import net.raphimc.viabedrock.protocol.storage.ResourcePackDownloadTracker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BedrockPackTransferTest {

    @Test
    void countsAcceptedChunksAcrossPacksAndIsolatesConnections() {
        final var tracker = new ResourcePackDownloadTracker();
        final var channel = new EmbeddedChannel();
        final var other = new EmbeddedChannel();
        try {
            final var first = tracker.add("one", 423, 1, null, false, PackType.Resources);
            final var second = tracker.add("two", 3, 1, null, false, PackType.Resources);
            tracker.publishProgress(channel);
            assertEquals(new ResourcePackDownloadTracker.Progress(0, 426), ResourcePackDownloadTracker.progress(channel));
            for (int index : new int[]{220, 219, 127, 48}) {
                tracker.processChunk(first, index, new byte[1]);
            }
            assertThrows(IllegalStateException.class, () -> tracker.processChunk(first, 127, new byte[1]));
            tracker.processChunk(second, 2, new byte[1]);
            tracker.publishProgress(channel);
            assertEquals(new ResourcePackDownloadTracker.Progress(5, 426), ResourcePackDownloadTracker.progress(channel));
            assertNull(ResourcePackDownloadTracker.progress(other));
            ResourcePackDownloadTracker.clearProgress(channel);
            assertNull(ResourcePackDownloadTracker.progress(channel));
        } finally {
            other.finishAndReleaseAll();
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void restartingOnePackResetsOnlyItsOwnProgress() {
        final var tracker = new ResourcePackDownloadTracker();
        final var channel = new EmbeddedChannel();
        try {
            tracker.publishProgress(channel);
            assertNull(ResourcePackDownloadTracker.progress(channel));
            final var first = tracker.add("first", 7, 2, null, false, PackType.Resources);
            final var second = tracker.add("second", 3, 1, null, false, PackType.Resources);
            tracker.processChunk(first, 0, new byte[2]);
            tracker.processChunk(second, 0, new byte[1]);
            tracker.add("first", 5, 2, null, false, PackType.Resources);
            tracker.publishProgress(channel);
            assertEquals(new ResourcePackDownloadTracker.Progress(1, 6), ResourcePackDownloadTracker.progress(channel));
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
