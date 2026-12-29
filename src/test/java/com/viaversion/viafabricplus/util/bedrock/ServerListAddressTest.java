/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.google.gson.JsonObject;
import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void confirmedRakNetRetryDoesNotAffectTransfersOrFutureJoins() {
        SharedConstants.tryDetectVersion();
        final String address = "example.invalid:24819";
        final var retry = new BedrockRakNetRetry(address);
        assertEquals(address, retry.ip);
        assertEquals(BedrockTransport.RAKNET, BedrockRakNetRetry.transportFor(retry, false, BedrockTransport.AUTO));
        assertEquals(BedrockTransport.AUTO, BedrockRakNetRetry.transportFor(retry, false, BedrockTransport.AUTO));
        assertEquals(BedrockTransport.NETHERNET, BedrockRakNetRetry.transportFor(new BedrockRakNetRetry(address), true, BedrockTransport.NETHERNET));
        final var saved = new ServerData("Example", address, ServerData.Type.OTHER);
        for (final BedrockTransport transport : BedrockTransport.values()) {
            assertEquals(transport, BedrockRakNetRetry.transportFor(saved, false, transport));
        }
    }

    @Test
    void explicitPortsArePreserved() {
        for (final boolean direct : new boolean[]{false, true}) {
            for (final String address : new String[]{
                "example.org:25565", "example.org:19142", "example.org:19132",
                "[::1]:25565", "lobby@example.org:25565?key=a:b",
            }) {
                assertEquals(address, joinAddress(address, BEDROCK, null, direct));
            }
        }
    }

    @Test
    void malformedPortSuffixesStayUntouched() {
        assertEquals("example.org:", joinAddress("example.org:", BEDROCK, null, false));
        assertEquals("[::1]:", joinAddress("[::1]:", BEDROCK, null, false));
    }

    @Test
    void addressPropertiesAndIpv6DoNotCountAsExplicitPorts() {
        assertEquals("[2001:db8::1]:19132", joinAddress("2001:db8::1", BEDROCK, null, false));
        assertEquals("[::1]:19132", joinAddress("[::1]", BEDROCK, null, false));
        assertEquals("[2001:db8::]:19132", joinAddress("2001:db8::", BEDROCK, null, false));
        assertEquals("lobby@example.org:19132?key=a:b", joinAddress("lobby@example.org?key=a:b", BEDROCK, null, false));
        assertEquals("example.org:abc", joinAddress("example.org:abc", BEDROCK, null, false));
        assertEquals("[::1]", joinAddress("[::1]", JAVA, null, false));
    }

    @Test
    void switchingVersionsAndReloadingThePreferenceDoesNotChangeTheSavedAddress() {
        SharedConstants.tryDetectVersion();
        final ServerData data = new ServerData("Example", "example.org", ServerData.Type.OTHER);
        final IServerData entry = (IServerData) data;
        final var setting = BedrockSettings.INSTANCE.replaceDefaultPort;
        final boolean previous = setting.getValue();
        try {
            assertTrue(setting.defaultValue());
            setting.setValue(true);
            for (final ProtocolVersion selected : new ProtocolVersion[]{BEDROCK, JAVA, BEDROCK, JAVA}) {
                final String result = BedrockSettings.replaceDefaultPort(data.ip, entry.viaFabricPlus$effectiveVersion(selected));
                assertEquals(selected == BEDROCK ? "example.org:19132" : "example.org", result);
            }
            setting.setValue(false);
            final JsonObject saved = new JsonObject();
            setting.write(saved);
            setting.setValue(true);
            setting.read(saved);
            assertEquals("example.org", BedrockSettings.replaceDefaultPort(data.ip, BEDROCK));
            assertEquals("example.org", BedrockSettings.replaceDefaultPort(data.ip, JAVA));
            assertEquals("example.org", data.ip);
        } finally {
            setting.setValue(previous);
        }
    }
}
