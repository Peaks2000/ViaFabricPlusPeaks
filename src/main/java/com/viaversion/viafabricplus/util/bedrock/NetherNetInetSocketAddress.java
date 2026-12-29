/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2026 ViaVersion and contributors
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

package com.viaversion.viafabricplus.util.bedrock;

import dev.kastle.netty.channel.nethernet.config.NetherNetAddress;
import java.net.InetSocketAddress;
import java.net.URI;

public final class NetherNetInetSocketAddress extends InetSocketAddress {

    private final NetherNetAddress netherNetAddress;
    private final URI httpEndpoint;
    private final InetSocketAddress fallback;
    private final String advertisedServerName;

    public NetherNetInetSocketAddress(final NetherNetAddress netherNetAddress) {
        super(netherNetAddress.getNetworkId() + ".nethernet.viafabricplus.localhost", 0);
        this.netherNetAddress = netherNetAddress;
        this.httpEndpoint = null;
        this.fallback = null;
        this.advertisedServerName = null;
    }

    public NetherNetInetSocketAddress(final InetSocketAddress discoveryAddress) {
        this(discoveryAddress, (String) null);
    }

    public NetherNetInetSocketAddress(final InetSocketAddress discoveryAddress, final String advertisedServerName) {
        super(discoveryAddress.getAddress(), discoveryAddress.getPort());
        this.netherNetAddress = null;
        this.httpEndpoint = null;
        this.fallback = null;
        this.advertisedServerName = advertisedServerName;
    }

    public NetherNetInetSocketAddress(final InetSocketAddress address, final URI httpEndpoint) {
        this(address, httpEndpoint, false);
    }

    public NetherNetInetSocketAddress(final InetSocketAddress address, final URI httpEndpoint, final boolean automatic) {
        super(address.getAddress(), address.getPort());
        this.netherNetAddress = null;
        this.httpEndpoint = httpEndpoint;
        this.fallback = automatic ? address : null;
        this.advertisedServerName = null;
    }

    public String advertisedServerName() {
        return this.advertisedServerName;
    }

    public InetSocketAddress rakNetFallback() {
        return this.fallback;
    }

    public URI httpEndpoint() {
        return this.httpEndpoint;
    }

    public NetherNetAddress getNetherNetAddress() {
        return this.netherNetAddress;
    }

    public boolean isDiscoveryAddress() {
        return this.netherNetAddress == null && this.httpEndpoint == null;
    }

}
