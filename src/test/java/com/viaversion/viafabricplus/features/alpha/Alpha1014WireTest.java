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
import net.raphimc.vialegacy.protocol.alpha.a1_0_15toa1_0_16_2.packet.ServerboundPacketsa1_0_15;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * a1.0.14 uses eye heights where a1.0.15 uses the feet. Getting it wrong leaves players frozen or floating.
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
    void confirmsTeleportWithTheExactServerPositionOnlyOnce() throws Exception {
        final ByteBuf teleport = this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.PLAYER_POSITION, position(-10.5D, EYES, 18.5D));
        assertEquals(-10.5D, teleport.readDouble());
        assertEquals(EYES, teleport.readDouble());
        final double feet = teleport.readDouble();
        assertEquals(64D, feet, 0.001D);
        assertEquals(18.5D, teleport.readDouble());
        teleport.skipBytes(9);
        assertFalse(teleport.isReadable());

        assertMovement(-10.5D, EYES, 18.5D, this.transform(Direction.SERVERBOUND, ServerboundPacketsa1_0_15.MOVE_PLAYER_POS_ROT, movement(-10.5D, feet, 18.5D)));
        assertMovement(-10.5D, feet, 18.5D, this.transform(Direction.SERVERBOUND, ServerboundPacketsa1_0_15.MOVE_PLAYER_POS_ROT, movement(-10.5D, feet, 18.5D)));
    }

    @Test
    void keepsUnrelatedMovementWhileATeleportIsPending() throws Exception {
        this.transform(Direction.CLIENTBOUND, ClientboundPacketsa1_0_13.PLAYER_POSITION, position(100D, EYES, 100D));
        assertMovement(1D, 70D, 1D, this.transform(Direction.SERVERBOUND, ServerboundPacketsa1_0_15.MOVE_PLAYER_POS_ROT, movement(1D, 70D, 1D)));
        assertMovement(100D, EYES, 100D, this.transform(Direction.SERVERBOUND, ServerboundPacketsa1_0_15.MOVE_PLAYER_POS_ROT, movement(100D, 64D, 100D)));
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

    private static ByteBuf position(final double x, final double y, final double z) {
        return Unpooled.buffer().writeDouble(x).writeDouble(y).writeDouble(z).writeFloat(0F).writeFloat(0F).writeByte(0);
    }

    private static ByteBuf movement(final double x, final double y, final double z) {
        return Unpooled.buffer().writeDouble(x).writeDouble(y).writeDouble(y + 1.62D).writeDouble(z).writeFloat(0F).writeFloat(0F).writeByte(0);
    }

    private static ByteBuf entityTeleport(final int entityId) {
        return Unpooled.buffer().writeInt(entityId).writeInt(32).writeInt(2100).writeInt(64).writeByte(0).writeByte(0);
    }

    private static void assertMovement(final double x, final double y, final double z, final ByteBuf movement) {
        assertEquals(x, movement.readDouble());
        assertEquals(y, movement.readDouble());
        assertEquals(z, movement.readDouble());
        assertEquals(9, movement.readableBytes());
    }

}
