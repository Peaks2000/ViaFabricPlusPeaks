/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.screen.impl.protocol;

import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class BedrockProtocolPresentationTest {
    @Test
    void bedrockAppearsUnderModernWithItsBlockTexture() {
        assertEquals(ProtocolCategory.MODERN, ProtocolCategory.of(BedrockProtocolVersion.BEDROCK_LATEST));
        assertEquals(ProtocolVersionMetadata.sprite("block/bedrock"),
            ProtocolVersionMetadata.icon(BedrockProtocolVersion.BEDROCK_LATEST));
    }
}
