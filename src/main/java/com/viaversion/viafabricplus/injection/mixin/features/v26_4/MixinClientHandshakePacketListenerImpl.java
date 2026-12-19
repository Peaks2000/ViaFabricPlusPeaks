/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.injection.mixin.features.v26_4;

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslationImpl;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientHandshakePacketListenerImpl.class)
public abstract class MixinClientHandshakePacketListenerImpl {

    @Shadow
    @Final
    private Connection connection;

    @ModifyArg(method = "handleKey", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/crypto/SessionKeyExchange;createClientSide(Ljava/lang/String;IJZ)Lnet/minecraft/util/crypto/SessionKeyExchange;"), index = 1)
    private int useNegotiatedLoginProtocol(final int nativeProtocol) {
        final var user = ((IConnection) this.connection).viaFabricPlus$getUserConnection();
        final var serverVersion = user == null ? null : user.getProtocolInfo().serverProtocolVersion();
        return ProtocolTranslationImpl.loginProtocolVersion(nativeProtocol, serverVersion);
    }

}
