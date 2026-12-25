/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.google.gson.JsonObject;
import com.viaversion.viafabricplus.util.JsonSave;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.multiplayer.ServerData;

/** A Realm keeps its ID even when its name, transport and join address change. */
public final class BedrockRealmPacks {
    private final Path path;
    private final Set<Long> accepted = new HashSet<>();

    public BedrockRealmPacks(final Path directory) {
        path = directory.resolve("bedrock_realm_packs.json");
        JsonSave.read(path, object -> object.entrySet().forEach(entry -> {
            final var value = entry.getValue();
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() || !value.getAsBoolean()) return;
            try {
                final long id = Long.parseLong(entry.getKey());
                if (id > 0) accepted.add(id);
            } catch (NumberFormatException ignored) {
                // An invalid entry cannot grant permission.
            }
        }));
    }

    private void save() {
        JsonSave.write(path, () -> {
            final JsonObject object = new JsonObject();
            accepted.forEach(id -> object.addProperty(Long.toString(id), true));
            return object;
        });
    }

    public void clear() {
        accepted.clear();
        save();
    }

    public RealmEntry entry(final long id, final String name, final String host) {
        return new RealmEntry(id, name, host);
    }

    public final class RealmEntry extends ServerData {
        private long id;

        private RealmEntry(final long id, final String name, final String host) {
            super(name == null ? "Bedrock Realm" : name, host, Type.OTHER);
            this.id = id;
            if (accepted.contains(id)) setResourcePackStatus(ServerPackStatus.ENABLED);
        }

        public boolean isRealm() {
            return id > 0;
        }

        // Called from Minecraft's confirmation callback instead of saving a transient address in servers.dat.
        public void rememberChoice() {
            if (isRealm() && getResourcePackStatus() == ServerPackStatus.ENABLED && accepted.add(id)) save();
        }

        // Minecraft reuses the original ServerData on a server-directed transfer.
        public void detachForTransfer() {
            id = 0;
            setResourcePackStatus(ServerPackStatus.PROMPT);
        }
    }
}
