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

package com.viaversion.viafabricplus.features.global;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket.Action;

/**
 * The "Join without pack" choice. Nothing is saved; it lasts for the connection it was made on.
 */
public final class JoinWithoutPack {

    // Java servers require the pack, so they are told that it loaded
    private static final Set<Connection> PRETENDING = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private JoinWithoutPack() {
    }

    public static boolean isPretending(final Connection connection) {
        return PRETENDING.contains(connection);
    }

    public static void pretendLoaded(final Connection connection, final UUID pack) {
        PRETENDING.add(connection);
        for (final Action action : new Action[]{Action.ACCEPTED, Action.DOWNLOADED, Action.SUCCESSFULLY_LOADED}) {
            connection.send(new ServerboundResourcePackPacket(pack, action));
        }
    }

    // ViaBedrock finishes the Bedrock pack step without downloading when the pack is declined
    public static void decline(final Connection connection, final UUID pack) {
        connection.send(new ServerboundResourcePackPacket(pack, Action.DECLINED));
    }

}
