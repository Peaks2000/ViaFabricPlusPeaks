/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.multiplayer.ServerData;

/** A user-confirmed retry has its own entry and never changes the saved transport. */
public final class BedrockRakNetRetry extends ServerData {

    private final AtomicBoolean pending = new AtomicBoolean(true);

    public BedrockRakNetRetry(final String address) {
        super(address, address, Type.OTHER);
    }

    // Minecraft can reuse ServerData on reconnect and transfer. Only the confirmed attempt uses the override.
    public static BedrockTransport transportFor(final ServerData entry, final boolean transfer, final BedrockTransport configured) {
        if (entry instanceof BedrockRakNetRetry retry && retry.pending.getAndSet(false) && !transfer) {
            return BedrockTransport.RAKNET;
        }
        return configured;
    }
}
