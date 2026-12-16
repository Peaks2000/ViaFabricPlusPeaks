/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.screen.impl.protocol;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockTransport;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Transport choices share one Bedrock version. Per-server overrides store only the version. */
public record ProtocolChoice(ProtocolVersion version, @Nullable BedrockTransport transport) {

    public static List<ProtocolChoice> forVersion(final ProtocolVersion version, final boolean showTransports) {
        if (showTransports && ProtocolTranslator.isBedrock(version)) {
            return Arrays.stream(BedrockTransport.values()).map(mode -> new ProtocolChoice(version, mode)).toList();
        }
        return List.of(new ProtocolChoice(version, null));
    }

    public Component label() {
        final var label = Component.literal(version.getName());
        return transport == null ? label : label.append(" — ").append(transport.component());
    }

    public boolean matchesTransport() {
        return transport == null || transport == BedrockSettings.INSTANCE.serverTransport();
    }

    public void select(final Consumer<ProtocolVersion> selectVersion) {
        if (transport != null) {
            BedrockSettings.INSTANCE.setServerTransport(transport);
        }
        selectVersion.accept(version);
    }
}
