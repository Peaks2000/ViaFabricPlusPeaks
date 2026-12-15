/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class InventoryRequestTrackerTest {

    @Test
    @SuppressWarnings("unchecked")
    void closeWaitsForQueuedPlacementAndRunsOnce() throws ReflectiveOperationException {
        final InventoryRequestTracker tracker = new InventoryRequestTracker(null);
        final var field = InventoryRequestTracker.class.getDeclaredField("pendingRequests");
        field.setAccessible(true);
        final var pending = (Map<Integer, InventoryRequestTracker.PendingRequest>) field.get(tracker);
        final var request = new InventoryRequestTracker.PendingRequest(Map.of(), List.of(), false, null);
        final List<String> events = new ArrayList<>();

        pending.put(-1, request);
        tracker.executeWhenIdle(() -> {
            events.add("place");
            pending.put(-3, request);
        });
        assertTrue(tracker.deferClose(() -> events.add("close")));
        tracker.runQueuedRequests();
        assertTrue(events.isEmpty());

        tracker.remove(-1);
        tracker.runQueuedRequests();
        assertEquals(List.of("place"), events);
        tracker.remove(-3);
        tracker.runQueuedRequests();
        tracker.runQueuedRequests();
        assertEquals(List.of("place", "close"), events);
    }

    @Test
    void idleCloseUsesNormalPacketPath() {
        final InventoryRequestTracker tracker = new InventoryRequestTracker(null);
        assertFalse(tracker.deferClose(() -> fail("Idle close must not be queued")));
        tracker.runQueuedRequests();
    }
}
