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

    // The Hive rejects joins on its current NetherNet entry, so list the address which accepts them.
    public static final List<Server> SERVERS = List.of(
        new Server("The Hive", BedrockHttpSignaling.HIVE_ALTERNATE, "hivebedrock.network", BanRisk.HIGH),
        new Server("CubeCraft", "mco.cubecraft.net:19132", "cubecraft.net", BanRisk.MEDIUM),
        new Server("Lifeboat", "mco.lbsg.net:19132", "lbsg.net", BanRisk.NOT_TESTED),
        new Server("Mineville", "play.inpvp.net:19132", "inpvp.net", BanRisk.LOW),
        new Server("Galaxite", "play.galaxite.net:19132", "galaxite.net", BanRisk.NOT_TESTED),
        new Server("Enchanted", "play.enchanted.gg:19132", "enchanted.gg", BanRisk.NOT_TESTED)
    );

    static boolean contains(final String normalizedHost) {
        return SERVERS.stream().anyMatch(server ->
            normalizedHost.equals(server.domain()) || normalizedHost.endsWith("." + server.domain()));
    }

    public record Server(String name, String address, String domain, BanRisk banRisk) {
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
