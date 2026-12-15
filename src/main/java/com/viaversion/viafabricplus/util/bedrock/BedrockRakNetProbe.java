/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet6Address;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import org.cloudburstmc.netty.channel.raknet.RakConstants;

/** One bounded, unauthenticated request to the selected server. No login or discovery broadcasts. */
final class BedrockRakNetProbe {
    private static final int MTU = 1200;
    private static final byte[] MAGIC = RakConstants.DEFAULT_UNCONNECTED_MAGIC;

    private BedrockRakNetProbe() {
    }

    static boolean accepts(final InetSocketAddress address) {
        if (address.isUnresolved() || address.getAddress().isMulticastAddress() || address.getAddress().isAnyLocalAddress()) {
            return false;
        }
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(false);
            socket.connect(address);
            socket.setSoTimeout(450);
            final int header = address.getAddress() instanceof Inet6Address ? 40 : 20;
            final byte[] request = ByteBuffer.allocate(MTU - header - RakConstants.UDP_HEADER_SIZE)
                .put((byte) RakConstants.ID_OPEN_CONNECTION_REQUEST_1).put(MAGIC)
                .put((byte) ProtocolConstants.BEDROCK_RAKNET_PROTOCOL_VERSION).array();
            socket.send(new DatagramPacket(request, request.length));
            final DatagramPacket reply = new DatagramPacket(new byte[64], 64);
            socket.receive(reply);
            return validReply(ByteBuffer.wrap(reply.getData(), 0, reply.getLength()));
        } catch (IOException | SecurityException ignored) {
            return false;
        }
    }

    static boolean validReply(final ByteBuffer reply) {
        if (reply.remaining() < 28 || reply.get() != RakConstants.ID_OPEN_CONNECTION_REPLY_1) return false;
        final byte[] magic = new byte[MAGIC.length];
        reply.get(magic);
        if (!Arrays.equals(MAGIC, magic)) return false;
        reply.getLong(); // server GUID
        final byte security = reply.get();
        if (security == 1 && reply.remaining() == 6) {
            reply.getInt(); // server cookie
        } else if (security != 0 || reply.remaining() != 2) {
            return false;
        }
        final int mtu = Short.toUnsignedInt(reply.getShort());
        return mtu >= RakConstants.MINIMUM_MTU_SIZE && mtu <= RakConstants.MAXIMUM_MTU_SIZE;
    }
}
