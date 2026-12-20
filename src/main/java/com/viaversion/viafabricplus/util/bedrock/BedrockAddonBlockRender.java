/*
 * This file is part of ViaFabricPlusPeaks.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import io.netty.util.AttributeKey;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

public final class BedrockAddonBlockRender {

    private static final AttributeKey<Set<Long>> SLAB_CARRIERS = AttributeKey.valueOf("viafabricplus:bedrock_addon_slab_carriers");

    // ChunkBlockModels reserves harp/0 (both powered states) for actual Bedrock note blocks.
    public static boolean isTerrainCarrier(final BlockState state) {
        return state.is(Blocks.NOTE_BLOCK) && (state.getValue(NoteBlock.NOTE) != 0
            || state.getValue(NoteBlock.INSTRUMENT) != NoteBlock.DEFAULT_INSTRUMENT);
    }

    public static RenderShape renderShape(final BlockState state, final BlockPos position, final RenderShape original) {
        if (state.is(Blocks.PETRIFIED_OAK_SLAB)) {
            final var user = ProtocolTranslator.getPlayNetworkUserConnection();
            final var carriers = user == null ? null : user.getChannel().attr(SLAB_CARRIERS).get();
            if (carriers != null && carriers.contains(position.asLong())) return RenderShape.INVISIBLE;
        }
        return original;
    }

    private BedrockAddonBlockRender() { }
}
