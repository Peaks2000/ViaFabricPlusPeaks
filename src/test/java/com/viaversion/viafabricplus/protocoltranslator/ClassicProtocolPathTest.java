/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.protocoltranslator;

import com.viaversion.viafabricplus.protocoltranslator.impl.platform.ViaFabricPlusViaLegacyPlatform;
import com.viaversion.viaversion.ViaManagerImpl;
import com.viaversion.viaversion.api.platform.ViaPlatformLoader;
import com.viaversion.viaversion.commands.ViaCommandHandler;
import com.viaversion.viaversion.platform.NoopInjector;
import com.viaversion.viaversion.platform.UserConnectionViaVersionPlatform;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.net.URLClassLoader;
import java.util.logging.Logger;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.raphimc.vialegacy.api.LegacyProtocolVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ClassicProtocolPathTest {

    @Test
    void classicIsReachableWhenLoadedBeforeTheFirstVersionScan(@TempDir File folder) throws Exception {
        // Via owns a process-wide singleton. Keep its protocol registry separate from other tests.
        final var urls = new ArrayList<URL>();
        for (final var path : FabricLauncherBase.getLauncher().getClassPath()) {
            urls.add(path.toUri().toURL());
        }
        try (var isolated = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            final Class<?> probe = isolated.loadClass(ClassicProtocolPathTest.class.getName());
            assertTrue((boolean) probe.getMethod("hasClassicPath", File.class).invoke(null, folder));
        }
    }

    public static boolean hasClassicPath(File folder) {
        // Loading Classic early makes it the lowest version during ViaVersion's startup scan.
        final var target = LegacyProtocolVersion.c0_0_15a_1;
        final var platform = new UserConnectionViaVersionPlatform(folder) {
            @Override public Logger createLogger(String name) { return Logger.getLogger(name); }
            @Override public String getPlatformName() { return "ClassicTest"; }
            @Override public String getPlatformVersion() { return "1"; }
        };
        final var manager = ViaManagerImpl.initAndLoad(platform, new NoopInjector(), new ViaCommandHandler(),
            ViaPlatformLoader.NOOP, ViaFabricPlusViaLegacyPlatform::new);
        try {
            final var path = manager.getProtocolManager().getProtocolPath(ProtocolTranslationImpl.NATIVE_VERSION, target);
            return path != null && !path.isEmpty() && path.getLast().outputProtocolVersion().equals(target);
        } finally {
            ((ViaManagerImpl) manager).destroy();
        }
    }
}
