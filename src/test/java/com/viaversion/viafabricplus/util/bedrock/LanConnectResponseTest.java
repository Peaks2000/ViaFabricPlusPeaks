/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.util.bedrock;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.netty.nethernet.LanConnectResponse;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

final class LanConnectResponseTest {

    private static final long HOST = -3;
    private static final long GUEST = -4;
    private static final String ANSWER = "CONNECTRESPONSE 18446744073709551615 v=0\r\n"
            + "a=ice-ufrag:fixture\r\na=ice-pwd:fixture\r\na=fingerprint:fixture\r\na=setup:active\r\n";

    @Test
    void normalizesAnExtendedDedicatedServerAnswer() {
        verifyFrame(ANSWER, ANSWER.length());
    }

    @Test
    void retainsTheFullIPhoneAnswerWhenTheNestedLengthIsCapped() {
        verifyFrame(ANSWER + "a=fixture:" + "f".repeat(1300) + "\r\n", 1140);
    }

    @Test
    void rejectsUnrelatedAddressesAndInconsistentLengths() {
        final ByteBuf input = frame(ANSWER, ANSWER.length());
        try {
            assertNull(LanConnectResponse.read(input, GUEST + 1));
            input.setLongLE(input.readerIndex() + 62, GUEST + 1);
            assertNull(LanConnectResponse.read(input, GUEST));
            input.setLongLE(input.readerIndex() + 62, GUEST);
            input.setIntLE(input.readerIndex() + 70, ANSWER.length() - 1);
            assertNull(LanConnectResponse.read(input, GUEST));
            input.setIntLE(input.readerIndex() + 70, ANSWER.length());
            input.setShortLE(input.readerIndex(), 2);
            assertNull(LanConnectResponse.read(input, GUEST));
        } finally {
            input.release();
        }
    }

    private static void verifyFrame(final String answer, final int length) {
        final ByteBuf input = frame(answer, length);
        try {
            final LanConnectResponse response = LanConnectResponse.read(input, GUEST);
            assertNotNull(response);
            assertEquals(-1L, response.connectionId());
            final ByteBuf normalized = response.toDiscoveryMessage(input, GUEST);
            try {
                assertEquals(2, normalized.readUnsignedShortLE());
                assertEquals(HOST, normalized.readLongLE());
                normalized.skipBytes(8);
                assertEquals(GUEST, normalized.readLongLE());
                assertEquals(answer.length(), normalized.readIntLE());
                assertEquals(answer, normalized.toString(StandardCharsets.UTF_8));
                assertEquals(1, input.readerIndex());
            } finally {
                normalized.release();
            }
        } finally {
            input.release();
        }
    }

    private static ByteBuf frame(final String answer, final int length) {
        final ByteBuf input = Unpooled.buffer().writeByte(42)
                .writeShortLE(3).writeLongLE(HOST).writeLongLE(1).writeLongLE(GUEST)
                .writeZero(36).writeLongLE(GUEST).writeIntLE(length);
        input.writeCharSequence(answer, StandardCharsets.UTF_8);
        return input.readerIndex(1);
    }

}
