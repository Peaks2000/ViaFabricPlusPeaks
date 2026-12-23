/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2027 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2027 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.viaversion.viafabricplus.injection.access.core;

import com.viaversion.viafabricplus.features.rendering.ShaderDisabler.ConnectionType;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;

public interface IServerData {

    ProtocolVersion viaFabricPlus$forcedVersion();

    void viaFabricPlus$forceVersion(final ProtocolVersion version);

    boolean viaFabricPlus$passedDirectConnectScreen();

    void viaFabricPlus$passDirectConnectScreen(final boolean state);

    /** Saved servers inherit the selected version unless overridden. Direct Connect always uses the selection. */
    default ProtocolVersion viaFabricPlus$effectiveVersion(final ProtocolVersion selected) {
        final ProtocolVersion forced = viaFabricPlus$forcedVersion();
        return forced != null && !viaFabricPlus$passedDirectConnectScreen() ? forced : selected;
    }

    ProtocolVersion viaFabricPlus$translatingVersion();

    void viaFabricPlus$setTranslatingVersion(final ProtocolVersion version);

    int viaFabricPlus$bedrockWireProtocol();

    void viaFabricPlus$setBedrockWireProtocol(final int protocolVersion);

    boolean viaFabricPlus$useBedrockAccount();

    void viaFabricPlus$setUseBedrockAccount(final boolean useBedrockAccount);

    String viaFabricPlus$clientHostedNonce();

    void viaFabricPlus$setClientHostedNonce(final String nonce);

    String viaFabricPlus$classiCubeSaveAddress();

    void viaFabricPlus$setClassiCubeSaveAddress(final String address);

    ConnectionType viaFabricPlus$shaderConnectionType();

    void viaFabricPlus$setShaderConnectionType(final ConnectionType connectionType);

}
