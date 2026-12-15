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

package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

public final class BedrockTerrain {

    public interface ShoreJump {
        boolean viaFabricPlus$waitingForShoreJump();
    }

    private BedrockTerrain() {
    }

    public static boolean waitingForChunk(final LocalPlayer player) {
        if (!ProtocolTranslator.isBedrock() || player.isPassenger()) {
            return false;
        }
        // ClientLevel.hasChunk can report placeholder air before the destination arrives.
        final var chunk = player.chunkPosition();
        return player.level().getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null;
    }

    public static Input withoutJump(final Input input) {
        return new Input(input.forward(), input.backward(), input.left(), input.right(), false, input.shift(), input.sprint());
    }

    public static Input stationaryInput(final Input input) {
        return input.shift() ? new Input(false, false, false, false, false, true, false) : Input.EMPTY;
    }

}
