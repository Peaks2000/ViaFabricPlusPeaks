/*
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import io.netty.buffer.Unpooled;
import net.minecraft.client.waypoints.ClientWaypointManager;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ServerWaypointGroup_Action;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

final class LocatorBarStorageTest {
    @Test
    void readsBedrockMarkerAndVisibilityOnlyUpdatesWithoutLosingAlignment() {
        // Protocol 2259 LAN host. Group handles replaced with a single test UUID.
        final String handle = "00112233445566778899aabbccddeeff";
        final var bytes = Unpooled.wrappedBuffer(HexFormat.of().parseHex("04" + handle
            + "3f0000000101010000003f9f0100470000003f00011d74657874757265732f75692f6c6f6361746f725f6261725f646f745f30010000803f0000803f01ffff54ff010101fbffffff1f01"
            + handle + "02000000010000000000000003"
            + handle + "02000000010100000000000003"
            + handle + "000000000000000000000002"));
        try {
            final var packet = new PacketWrapperImpl(ClientboundBedrockPackets.getPacket(341), bytes, null);
            assertEquals(4, packet.read(BedrockTypes.UNSIGNED_VAR_INT));
            final var add = LocatorBarStorage.Update.read(packet);
            assertEquals(ServerWaypointGroup_Action.Add, add.action());
            assertTrue(add.visible());
            assertTrue(add.followActor());
            assertEquals(0, add.dimension());
            assertEquals(0.5F, add.position().x());
            assertEquals(0x54FFFF, add.color());
            assertEquals(-4294967294L, add.actor());
            final var hide = LocatorBarStorage.Update.read(packet);
            assertEquals(add.handle(), hide.handle());
            assertEquals(ServerWaypointGroup_Action.Update, hide.action());
            assertFalse(hide.visible());
            assertNull(hide.position());
            assertNull(hide.actor());
            assertTrue(LocatorBarStorage.Update.read(packet).visible());
            assertEquals(ServerWaypointGroup_Action.Remove, LocatorBarStorage.Update.read(packet).action());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }

    @Test
    void javaClientTracksUpdatesAndRemovesTheSameHandle() {
        final var manager = new ClientWaypointManager();
        final UUID handle = new UUID(42L, 73L);
        for (int operation : new int[]{0, 2, 1}) {
            final var packet = new PacketWrapperImpl(ClientboundPackets26_4.TRACKED_WAYPOINT, null, null);
            final boolean remove = operation == 1;
            LocatorBarStorage.write(packet, handle, operation, remove ? null : new BlockPosition(-18 + operation, 71, 321),
                remove ? null : 0x54FFFF);
            final var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                packet.writeToBuffer(bytes);
                assertEquals(ClientboundPackets26_4.TRACKED_WAYPOINT.getId(), Types.VAR_INT.readPrimitive(bytes));
                final var decoded = ClientboundTrackedWaypointPacket.STREAM_CODEC.decode(bytes);
                assertEquals(handle, decoded.waypoint().id().left().orElseThrow());
                if (!remove) {
                    assertEquals(0x54FFFF, decoded.waypoint().icon().color.orElseThrow() & 0xFFFFFF);
                }
                decoded.apply(manager);
                assertEquals(!remove, manager.hasWaypoints());
                assertFalse(bytes.isReadable());
            } finally {
                bytes.release();
            }
        }
    }
}
