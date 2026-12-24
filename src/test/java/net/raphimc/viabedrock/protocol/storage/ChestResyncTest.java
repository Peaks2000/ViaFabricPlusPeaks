/* SPDX-License-Identifier: GPL-3.0-or-later */
package net.raphimc.viabedrock.protocol.storage;

import com.google.common.collect.HashBiMap;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectOpenHashMap;
import com.viaversion.viaversion.libs.fastutil.ints.IntOpenHashSet;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.api.chunk.BlockEntityWithBlockState;
import net.raphimc.viabedrock.api.chunk.datapalette.BedrockDataPalette;
import net.raphimc.viabedrock.api.model.BedrockBlockState;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;
import net.raphimc.viabedrock.protocol.data.generated.java.RegistryKeys;
import net.raphimc.viabedrock.protocol.model.BlockProperties;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.protocol.rewriter.blockentity.ChestBlockEntityRewriter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChestResyncTest {

    @Test
    void openingEitherHalfKeepsItsPairAfterResyncAndRepeatedBlockUpdates() throws ReflectiveOperationException {
        Class.forName("com.viaversion.viaversion.api.minecraft.data.StructuredDataKey");
        final var air = block("air");
        final var chest = block("chest");
        final var water = block("water");
        final var single = BlockState.fromString("minecraft:chest[facing=north,type=single,waterlogged=false]");
        final var wet = single.withProperty("waterlogged", "true");
        final var states = HashBiMap.create(Map.of(air, 0, single, 1, single.withProperty("type", "left"), 2,
            single.withProperty("type", "right"), 3, wet, 4, wet.withProperty("type", "left"), 5,
            wet.withProperty("type", "right"), 6, water, 7));
        final Map<Field, Object> previous = new HashMap<>();
        final var mappings = BedrockProtocol.MAPPINGS;
        try {
            for (var entry : Map.of("javaBlockStates", states, "bedrockEntities", HashBiMap.create(),
                "bedrockBlockStates", Set.of(air, chest, water), "dataDrivenBedrockBlocks", Set.of(),
                "bedrockToJavaBlockStates", Map.of(air, air, chest, single, water, water),
                "bedrockCustomBlockTags", Map.of("minecraft:chest", CustomBlockTags.CHEST, "minecraft:water", CustomBlockTags.WATER),
                "javaPreWaterloggedBlockStates", new IntOpenHashSet(),
                "bedrockLegacyBlockStates", new Int2ObjectOpenHashMap<>()).entrySet()) {
                final Field field = mappings.getClass().getDeclaredField(entry.getKey());
                field.setAccessible(true);
                previous.put(field, field.get(mappings));
                field.set(mappings, entry.getValue());
            }
            final var rewriter = new BlockStateRewriter(new BlockProperties[0], false);
            final int id = rewriter.bedrockId(chest);
            final Map<Class<?>, Object> storage = new HashMap<>();
            storage.put(BlockStateRewriter.class, rewriter);
            storage.put(ClientSettingsStorage.class, new ClientSettingsStorage("en_us", 8, 0, true, (short) 0, 0, false, true, 0));
            storage.put(GameSessionStorage.class, new GameSessionStorage(null) {
                @Override public CompoundTag getJavaRegistries() {
                    final var dimension = new CompoundTag();
                    dimension.putInt("min_y", 0);
                    dimension.putInt("height", 256);
                    final var dimensions = new CompoundTag();
                    dimensions.put(Dimension.OVERWORLD.getKey(), dimension);
                    final var registries = new CompoundTag();
                    registries.put(RegistryKeys.DIMENSION_TYPE, dimensions);
                    registries.put(RegistryKeys.WORLDGEN_BIOME, new CompoundTag());
                    return registries;
                }
            });
            final UserConnection user = (UserConnection) Proxy.newProxyInstance(UserConnection.class.getClassLoader(),
                new Class<?>[]{UserConnection.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "isClientSide" -> false;
                    case "get" -> storage.get(args[0]);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
            final var chunks = new ChunkTracker(user, Dimension.OVERWORLD);
            storage.put(ChunkTracker.class, chunks);
            for (int half = 0; half < 2; half++) {
                final var pos = new BlockPosition(15 + half, 5, 4);
                final var palette = new BedrockDataPalette();
                palette.addId(chunks.bedrockAirId());
                palette.setIdAt(pos.x() & 15, 5, 4, id);
                chunks.createChunk(half, 0, 0).getSections()[0].addPalette(PaletteType.BLOCKS, palette);
                final var tag = new CompoundTag();
                tag.putInt("pairx", 16 - half);
                tag.putInt("pairz", 4);
                final var entity = new BedrockBlockEntity(pos, tag);
                chunks.addBlockEntity(entity);
                final var initial = (BlockEntityWithBlockState) new ChestBlockEntityRewriter().toJava(user, entity);
                assertEquals(2 + half, initial.blockState());

                final var predictions = new BlockPlacementPredictionTracker(10);
                predictions.track(1, pos, new BlockPosition(pos.x(), 6, 4), 0);
                assertEquals(initial.blockState(), chunks.getJavaBlockState(predictions.expire(10).resyncPositions().getFirst()));
                assertEquals(initial.blockState(), chunks.handleBlockChange(pos, 0, id).keyInt());
                assertEquals(5 + half, chunks.handleBlockChange(pos, 1, rewriter.bedrockId(water)).keyInt());
                assertEquals(5 + half, chunks.getJavaBlockState(pos));
                assertEquals(initial.blockState(), chunks.handleBlockChange(pos, 1, chunks.bedrockAirId()).keyInt());
                chunks.addBlockEntity(new BedrockBlockEntity(pos, new CompoundTag()));
                assertEquals(1, chunks.getJavaBlockState(pos));
            }
        } finally {
            for (var entry : previous.entrySet()) entry.getKey().set(mappings, entry.getValue());
        }
    }

    private static BedrockBlockState block(final String name) {
        final var tag = new CompoundTag();
        tag.putString("name", name);
        tag.put("states", new CompoundTag());
        return BedrockBlockState.fromNbt(tag);
    }
}
