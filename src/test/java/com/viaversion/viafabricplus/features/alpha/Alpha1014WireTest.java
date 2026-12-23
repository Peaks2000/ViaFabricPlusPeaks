/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.features.alpha;

import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.util.ProtocolLogger;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.raphimc.vialegacy.protocol.alpha.a1_0_13_1_0_14toa1_0_15.Protocola1_0_13_1_0_14Toa1_0_15;
import net.raphimc.vialegacy.protocol.alpha.a1_0_13_1_0_14toa1_0_15.packet.ClientboundPacketsa1_0_13;
import net.raphimc.vialegacy.protocol.alpha.a1_0_13_1_0_14toa1_0_15.storage.TeleportStorage;
import net.raphimc.vialegacy.protocol.alpha.a1_0_15toa1_0_16_2.packet.ServerboundPacketsa1_0_15;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * a1.0.14 uses eye heights where a1.0.15 uses the feet. Getting it wrong leaves players frozen or floating.
 * Its server also sends the ground only after a teleport was confirmed, so players would fall into it.
 */
final class Alpha1014WireTest {

    private static final double EYES = 65.62D;

    private Protocola1_0_13_1_0_14Toa1_0_15 protocol;
    private UserConnection user;

    @BeforeEach
    void setUp() {
        this.protocol = new Protocola1_0_13_1_0_14Toa1_0_15() {
            @Override
            protected ProtocolLogger createLogger() {
                return null; // Needs a loaded ViaVersion platform
            }

            @Override
            protected void applySharedRegistrations() {
                // Needs the versions the protocol is registered for
            }
        };
        this.protocol.initialize();
        this.user = connection();
        this.protocol.init(this.user);
    }

    @Test
    void onlyAcceptsMovementFromTheTeleportTarget() {
        final TeleportStorage storage = new TeleportStorage();
        assertTrue(storage.canMove(1D, 70D, 1D));

        storage.setTeleport(new TeleportStorage.Teleport(-10.5D, EYES, 18.5D, 0F, 0F, false));
        assertFalse(storage.canMove(-10.5D, EYES, 18.5D));
        storage.loadChunk(-1, 1);
        assertNotNull(storage.pollReadyTeleport());
        assertFalse(storage.canMove(1D, 70D, 1D));
        assertTrue(storage.canMove(-10.5D, 64D + 1.62F, 18.5D));
        assertTrue(storage.canMove(1D, 70D, 1D));
    }

    @Test
    void holdsTheTeleportUntilTheGroundIsLoaded() {
        final TeleportStorage storage = new TeleportStorage();
        storage.setTeleport(new TeleportStorage.Teleport(-10.5D, EYES, 18.5D, 0F, 0F, false));
        assertTrue(storage.isWaitingForChunk(-1, 1));
        assertNull(storage.pollReadyTeleport());
        storage.loadChunk(0, 1);
        assertNull(storage.pollReadyTeleport());
        storage.loadChunk(-1, 1);
        assertNotNull(storage.pollReadyTeleport());
        assertNull(storage.pollReadyTeleport());
        assertFalse(storage.isWaitingForChunk(-1, 1));

        storage.unloadChunk(-1, 1);
        storage.setTeleport(new TeleportStorage.Teleport(-10.5D, EYES, 18.5D, 0F, 0F, false));
        assertNull(storage.pollReadyTeleport());
    }

    @Test
    void movesOnlyPlayersToTheirFeet() throws Exception {
        final ByteBuf spawn = Unpooled.buffer().writeInt(7).writeShort(4);
        spawn.writeCharSequence("Test", StandardCharsets.UTF_8);
        spawn.writeInt(32).writeInt(2100).writeInt(64).writeByte(0).writeByte(0).writeShort(0);
        final ByteBuf player = this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.ADD_PLAYER, spawn);
        assertEquals(2048, player.getInt(14));
        assertEquals(26, player.readableBytes());

        assertEquals(2048, this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.TELEPORT_ENTITY, entityTeleport(7)).getInt(8));
        assertEquals(2100, this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.TELEPORT_ENTITY, entityTeleport(8)).getInt(8));

        this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.REMOVE_ENTITIES, Unpooled.buffer().writeInt(7));
        assertEquals(2100, this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.TELEPORT_ENTITY, entityTeleport(7)).getInt(8));
    }

    @Test
    void handlesSwingsWhichTheServerDoesNotKnow() {
        assertTrue(this.protocol.hasRegisteredServerbound(ServerboundPacketsa1_0_15.SWING));
    }

    private ByteBuf transform(final Direction direction, final PacketType type, final ByteBuf input) throws Exception {
        final PacketWrapper wrapper = new PacketWrapperImpl(type, input, this.user);
        this.protocol.transform(direction, State.PLAY, wrapper);
        final ByteBuf output = Unpooled.buffer();
        wrapper.setPacketType(null);
        wrapper.writeToBuffer(output);
        assertFalse(input.isReadable());
        return output;
    }

    private static UserConnection connection() {
        final Map<Class<?>, Object> storage = new HashMap<>();
        return (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(), new Class<?>[]{UserConnection.class}, (_, method, args) -> switch (method.getName()) {
            case "get" -> storage.get((Class<?>) args[0]);
            case "put" -> {
                storage.put(((StorableObject) args[0]).getClass(), args[0]);
                yield null;
            }
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }

    private static ByteBuf entityTeleport(final int entityId) {
        return Unpooled.buffer().writeInt(entityId).writeInt(32).writeInt(2100).writeInt(64).writeByte(0).writeByte(0);
    }

}
