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

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Bedrock featured servers which can be reached through a public address. */
public final class FeaturedServers {

    public static final List<Server> SERVERS = List.of(
        new Server("The Hive", "hivebedrock.network:19132", BanRisk.HIGH,
            List.of("hivebedrock.network", "nethernet.playhive.com", "hivebedrock.cloud")),
        new Server("CubeCraft", "mco.cubecraft.net:19132", BanRisk.MEDIUM, List.of("cubecraft.net")),
        new Server("Lifeboat", "mco.lbsg.net:19132", BanRisk.NOT_TESTED, List.of("lbsg.net")),
        new Server("Mineville", "play.inpvp.net:19132", BanRisk.LOW, List.of("inpvp.net")),
        new Server("Galaxite", "play.galaxite.net:19132", BanRisk.NOT_TESTED, List.of("galaxite.net")),
        new Server("Enchanted", "play.enchanted.gg:19132", BanRisk.NOT_TESTED, List.of("enchanted.gg"))
    );

    static boolean contains(final String normalizedHost) {
        return SERVERS.stream().flatMap(server -> server.domains().stream()).anyMatch(domain ->
            normalizedHost.equals(domain) || normalizedHost.endsWith("." + domain));
    }

    public record Server(String name, String address, BanRisk banRisk, List<String> domains) {
    }

    public enum BanRisk {
        HIGH("high", ChatFormatting.RED),
        MEDIUM("medium", ChatFormatting.GOLD),
        LOW("low", ChatFormatting.GREEN),
        NOT_TESTED("not_tested", ChatFormatting.GRAY);

        private final String key;
        private final ChatFormatting color;

        BanRisk(final String key, final ChatFormatting color) {
            this.key = key;
            this.color = color;
        }

        public Component component() {
            return Component.translatable("featured_servers.viafabricplus.ban_risk",
                Component.translatable("featured_servers.viafabricplus.ban_risk." + this.key)).withStyle(this.color);
        }
    }

    private FeaturedServers() {
    }

}
