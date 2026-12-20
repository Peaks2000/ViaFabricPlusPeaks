/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.protocoltranslator;

import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import com.viaversion.viafabricplus.save.impl.SettingsSave;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

final class ProtocolSelectionTest {

    private static final ProtocolVersion JAVA = ProtocolVersion.v26_4_1;
    private static final ProtocolVersion BEDROCK = BedrockProtocolVersion.BEDROCK_LATEST;
    private final ProtocolTranslationImpl translation = new ProtocolTranslationImpl();

    @Test
    void onlyTranslated26_4LoginUsesTheServerProtocolForKeyExchange() {
        assertEquals(778, ProtocolTranslationImpl.loginProtocolVersion(779, ProtocolVersion.v26_4));
        assertEquals(779, ProtocolTranslationImpl.loginProtocolVersion(779, JAVA));
        assertEquals(779, ProtocolTranslationImpl.loginProtocolVersion(779, ProtocolVersion.v26_3));
        assertEquals(779, ProtocolTranslationImpl.loginProtocolVersion(779, BEDROCK));
        assertEquals(779, ProtocolTranslationImpl.loginProtocolVersion(779, null));
        assertEquals(777, ProtocolTranslationImpl.loginProtocolVersion(777, ProtocolVersion.v26_4));
    }

    @Test
    void selectingTheActiveJavaVersionCancelsThePendingBedrockRestore() {
        final List<ProtocolVersion> changes = new ArrayList<>();
        translation.addChangeProtocolVersionListener((_, next) -> changes.add(next));
        translation.setTargetVersion(BEDROCK);
        translation.setTargetVersion(JAVA, true);
        final EmbeddedChannel channel = new EmbeddedChannel();
        translation.injectionPreviousVersionHandler(channel);
        translation.setTargetVersion(JAVA);
        channel.finishAndReleaseAll();

        assertSame(JAVA, translation.targetVersion());
        assertSame(JAVA, translation.selectedVersion());
        assertEquals(List.of(BEDROCK, JAVA), changes);
    }

    @Test
    void unresolvedJoinKeepsInputHandlingOnTheSelectedVersion() {
        translation.setTargetVersion(ProtocolVersion.v1_12_2);
        final Runnable restore = translation.beginConnection(null);
        assertSame(ProtocolVersion.v1_12_2, translation.targetVersion());
        translation.setTargetVersion(null, false);
        restore.run();
        assertSame(ProtocolTranslationImpl.NATIVE_VERSION, translation.targetVersion());
        assertSame(ProtocolTranslationImpl.NATIVE_VERSION, translation.selectedVersion());
    }

    @Test
    void temporaryBedrockJoinDoesNotChangeTheVersionSavedForRestart() {
        translation.setTargetVersion(JAVA);
        final Runnable disconnect = translation.beginConnection(BEDROCK);
        assertSame(BEDROCK, translation.targetVersion());
        assertSame(JAVA, SettingsSave.protocolVersionByName(translation.selectedVersion().getName()));
        disconnect.run();
        assertSame(JAVA, translation.targetVersion());
    }

    @Test
    void lateDisconnectCannotUndoAnExplicitChange() {
        translation.setTargetVersion(BEDROCK);
        final Runnable disconnect = translation.beginConnection(ProtocolVersion.v1_21_4);
        translation.setTargetVersion(JAVA);
        disconnect.run();
        assertSame(JAVA, translation.targetVersion());
        assertSame(JAVA, translation.selectedVersion());
    }

    @Test
    void retryWithSameRouteOwnsItsOwnDisconnect() {
        translation.setTargetVersion(ProtocolTranslation.AUTO_DETECT_VERSION);
        final Runnable first = translation.beginConnection(JAVA);
        final Runnable retry = translation.beginConnection(JAVA);
        first.run();
        assertSame(JAVA, translation.targetVersion());
        retry.run();
        assertSame(ProtocolTranslation.AUTO_DETECT_VERSION, translation.targetVersion());
    }

    @Test
    void overlappingConnectionsRestoreTheMenuChoiceInsteadOfTheOtherRoute() {
        translation.setTargetVersion(BEDROCK);
        final Runnable first = translation.beginConnection(JAVA);
        final Runnable next = translation.beginConnection(ProtocolVersion.v1_21_4);
        next.run();
        first.run();
        assertSame(BEDROCK, translation.targetVersion());
        assertSame(BEDROCK, translation.selectedVersion());
    }
}
