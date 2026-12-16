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

package com.viaversion.viafabricplus.injection.mixin.core.integration.bedrock;

import com.viaversion.viafabricplus.injection.access.core.IServerData;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockServerStatus;
import java.io.IOException;
import java.net.UnknownHostException;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerStatusPinger.class)
public abstract class MixinServerStatusPinger {

    @Inject(method = "pingServer", at = @At("HEAD"), cancellable = true)
    private void pingBedrockServer(final ServerData data, final Runnable onIcon, final Runnable onPong,
                                   final EventLoopGroupHolder group, final CallbackInfo ci) throws IOException {
        final IServerData entry = (IServerData) data;
        final var forced = entry.viaFabricPlus$passedDirectConnectScreen() ? null : entry.viaFabricPlus$forcedVersion();
        final var version = forced != null ? forced : ProtocolTranslator.getTargetVersion();
        if (!ProtocolTranslator.isBedrock(version)) return;

        // Keep the normal resolver and the server list worker's failure handling.
        final ServerAddress address = ServerAddress.parseString(BedrockSettings.replaceDefaultPort(data.ip, version));
        final var resolved = ServerNameResolver.DEFAULT.resolveAddress(address).orElseThrow(UnknownHostException::new);
        BedrockServerStatus.ping(data, resolved.asInetSocketAddress(), BedrockSettings.INSTANCE.serverTransport());
        onPong.run();
        ci.cancel();
    }

}
