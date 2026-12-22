/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.injection.access.core.IServerData;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;

/** Bedrock featured servers which can be reached through a public address. */
public final class FeaturedServers {

    // The Hive rejects joins on its current NetherNet entry, so list the address which accepts them.
    public static final List<Server> SERVERS = List.of(
        new Server("The Hive", BedrockHttpSignaling.HIVE_ALTERNATE, "hivebedrock.network"),
        new Server("CubeCraft", "mco.cubecraft.net:19132", "cubecraft.net"),
        new Server("Lifeboat", "mco.lbsg.net:19132", "lbsg.net"),
        new Server("Mineville", "play.inpvp.net:19132", "inpvp.net"),
        new Server("Galaxite", "play.galaxite.net:19132", "galaxite.net"),
        new Server("Enchanted", "play.enchanted.gg:19132", "enchanted.gg")
    );

    private static boolean tabOpen;

    /** Kept outside the multiplayer screen because refreshing the list replaces that screen. */
    public static boolean isTabOpen() {
        return tabOpen;
    }

    public static void setTabOpen(final boolean open) {
        tabOpen = open;
    }

    /** Never save this list, it would replace the player's own servers. */
    public static ServerList createList(final Minecraft client) {
        final ServerList list = new ServerList(client);
        for (final Server server : SERVERS) {
            final ServerData data = new ServerData(server.name(), server.address(), ServerData.Type.OTHER);
            ((IServerData) data).viaFabricPlus$forceVersion(BedrockProtocolVersion.BEDROCK_LATEST);
            list.add(data, false);
        }
        return list;
    }

    static boolean contains(final String normalizedHost) {
        return SERVERS.stream().anyMatch(server ->
            normalizedHost.equals(server.domain()) || normalizedHost.endsWith("." + server.domain()));
    }

    public record Server(String name, String address, String domain) {
    }

    private FeaturedServers() {
    }

}
