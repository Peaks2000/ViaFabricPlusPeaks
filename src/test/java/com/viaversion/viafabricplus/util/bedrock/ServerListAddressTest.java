/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ServerListAddressTest {

    private static final ProtocolVersion BEDROCK = BedrockProtocolVersion.BEDROCK_LATEST;
    private static final ProtocolVersion JAVA = ProtocolVersion.v1_21_4;

    private static String joinAddress(final String address, final ProtocolVersion selected, final ProtocolVersion forced, final boolean direct) {
        SharedConstants.tryDetectVersion();
        final IServerData entry = (IServerData) new ServerData("Example", address, ServerData.Type.OTHER);
        entry.viaFabricPlus$forceVersion(forced);
        entry.viaFabricPlus$passDirectConnectScreen(direct);
        return BedrockSettings.replaceDefaultPort(address, entry.viaFabricPlus$effectiveVersion(selected));
    }

    @Test
    void savedAddressInheritsTheSelectedVersion() {
        assertEquals("127.0.0.1:19132", joinAddress("127.0.0.1", BEDROCK, null, false));
        assertEquals("127.0.0.1:19132", joinAddress("127.0.0.1", BEDROCK, null, true));
        assertEquals("127.0.0.1", joinAddress("127.0.0.1", JAVA, null, false));
    }

    @Test
    void onlySavedEntriesHonorVersionOverrides() {
        assertEquals("example.org:19132", joinAddress("example.org", JAVA, BEDROCK, false));
        assertEquals("example.org", joinAddress("example.org", BEDROCK, JAVA, false));
        assertEquals("example.org:19132", joinAddress("example.org", BEDROCK, JAVA, true));
        assertEquals("example.org", joinAddress("example.org", JAVA, BEDROCK, true));
    }

    @Test
    void explicitPortsArePreserved() {
        assertEquals("example.org:25565", joinAddress("example.org:25565", BEDROCK, null, false));
        assertEquals("example.org:19142", joinAddress("example.org:19142", BEDROCK, null, false));
    }
}
