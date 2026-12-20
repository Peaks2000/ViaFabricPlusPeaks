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

package com.viaversion.viafabricplus;

import com.viaversion.viafabricplus.api.ViaFabricPlusAPI;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.lang.reflect.Proxy;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import sun.misc.Unsafe;

/** Block registration consults VFPP mixins even when a test runs without a game client. */
public final class MinecraftTestBootstrap implements BeforeAllCallback, AfterAllCallback {
    private Minecraft originalMinecraft;
    private Object originalApi;

    @Override
    public void beforeAll(final ExtensionContext context) throws Exception {
        originalMinecraft = Minecraft.getInstance();
        final var unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        final Unsafe unsafe = (Unsafe) unsafeField.get(null);
        final var instanceField = Minecraft.class.getDeclaredField("instance");
        instanceField.setAccessible(true);
        instanceField.set(null, unsafe.allocateInstance(Minecraft.class));
        final var apiField = ViaFabricPlus.class.getDeclaredField("api");
        apiField.setAccessible(true);
        originalApi = apiField.get(null);
        if (originalApi == null) {
            final var api = Proxy.newProxyInstance(
                ViaFabricPlusAPI.class.getClassLoader(),
                new Class<?>[]{ViaFabricPlusAPI.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("targetVersion")) {
                        return ProtocolVersion.v26_3;
                    }
                    throw new UnsupportedOperationException(method.toString());
                });
            apiField.set(null, api);
        }
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Override
    public void afterAll(final ExtensionContext context) throws Exception {
        final var instanceField = Minecraft.class.getDeclaredField("instance");
        instanceField.setAccessible(true);
        instanceField.set(null, originalMinecraft);
        final var apiField = ViaFabricPlus.class.getDeclaredField("api");
        apiField.setAccessible(true);
        apiField.set(null, originalApi);
    }
}
