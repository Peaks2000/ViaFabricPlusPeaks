/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.screen.impl.protocol;

import com.google.gson.JsonObject;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.util.bedrock.BedrockTransport;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.List;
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

    @Test
    void onlyAdvancedBedrockExpandsIntoTransportChoices() {
        final var bedrock = BedrockProtocolVersion.BEDROCK_LATEST;
        final var basic = ProtocolChoice.forVersion(bedrock, false);
        assertEquals(List.of(new ProtocolChoice(bedrock, null)), basic);
        assertEquals(bedrock.getName(), basic.getFirst().label().getString());
        assertEquals(List.of(new ProtocolChoice(ProtocolVersion.v1_21, null)),
            ProtocolChoice.forVersion(ProtocolVersion.v1_21, true));

        final var choices = ProtocolChoice.forVersion(bedrock, true);
        assertEquals(List.of(BedrockTransport.AUTO, BedrockTransport.RAKNET, BedrockTransport.NETHERNET),
            choices.stream().map(ProtocolChoice::transport).toList());
        assertEquals(List.of(choices.get(1)), choices.stream()
            .filter(choice -> AbstractProtocolSelectionScreen.matches(choice, "raknet")).toList());
    }

    @Test
    void selectingAnotherTransportKeepsTheProtocolAndHighlightsOnlyThatRow() {
        final var settings = BedrockSettings.INSTANCE;
        final var original = new JsonObject();
        settings.write(original);
        try {
            settings.advancedMode.setActive(true);
            final var bedrock = BedrockProtocolVersion.BEDROCK_LATEST;
            final var choices = ProtocolChoice.forVersion(bedrock, true);
            for (final var choice : choices) {
                choice.select(version -> assertEquals(bedrock, version));
                assertEquals(choice.transport(), settings.serverTransport());
                assertEquals(List.of(choice), choices.stream().filter(ProtocolChoice::matchesTransport).toList());
            }
            ProtocolChoice.forVersion(bedrock, false).getFirst().select(version -> assertEquals(bedrock, version));
            assertEquals(BedrockTransport.NETHERNET, settings.serverTransport());
            settings.advancedMode.setActive(false);
            assertEquals(BedrockTransport.AUTO, settings.serverTransport());
        } finally {
            settings.read(original);
        }
    }
}
