/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundMountScreenOpenPacket;
import net.raphimc.viabedrock.api.model.container.HorseContainer;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

final class HorseInventoryTest {
    @Test
    void opensTheJavaMountMenuWithoutBlockOrChestSlots() throws Exception {
        final var horse = new HorseContainer(null, (byte) 7, new CompoundTag());
        assertEquals(2, horse.size());
        assertNull(horse.position());
        final var packet = new PacketWrapperImpl(ClientboundPackets26_4.MOUNT_SCREEN_OPEN, null, null);
        horse.writeOpenScreen(packet, 715);
        final var bytes = Unpooled.buffer();
        try {
            packet.writeToBuffer(bytes);
            assertEquals(ClientboundPackets26_4.MOUNT_SCREEN_OPEN.getId(), Types.VAR_INT.readPrimitive(bytes));
            final var open = ClientboundMountScreenOpenPacket.STREAM_CODEC.decode(new FriendlyByteBuf(bytes));
            assertEquals(7, open.getContainerId());
            assertEquals(0, open.getInventoryColumns());
            assertEquals(715, open.getEntityId());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }

    @Test
    void shiftClickUsesAdvertisedEquipmentSlotsEvenWhenBothAreEmpty() {
        final var definition = new CompoundTag();
        definition.put("slots", new ListTag<>(List.of(
            slot(1, "minecraft:horsearmoriron"), slot(0, "minecraft:saddle"), slot(2, "unexpected"))));
        final var horse = new HorseContainer(null, (byte) 2, definition);
        assertEquals(1, horse.equipmentSlot("minecraft:iron_horse_armor"));
        assertEquals(0, horse.equipmentSlot("minecraft:saddle"));
        assertEquals(-1, horse.equipmentSlot("minecraft:stone"));
        assertEquals(-1, horse.equipmentSlot("unexpected"));
        for (int slot = 0; slot < 2; slot++) {
            assertEquals(ContainerEnumName.HorseEquipContainer, horse.getFullContainerName(slot).name());
            assertEquals(slot, horse.stackRequestSlot(slot));
            assertEquals(slot, horse.stackResponseSlot(slot));
        }
    }

    private static CompoundTag slot(final int index, final String name) {
        final var item = new CompoundTag();
        item.putString("Name", name);
        final var accepted = new CompoundTag();
        accepted.put("slotItem", item);
        final var slot = new CompoundTag();
        slot.putInt("slotNumber", index);
        slot.put("acceptedItems", new ListTag<>(List.of(accepted)));
        return slot;
    }
}
