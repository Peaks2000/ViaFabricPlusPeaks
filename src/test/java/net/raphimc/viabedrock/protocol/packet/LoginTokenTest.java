/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.packet;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.gson.io.GsonDeserializer;
import io.jsonwebtoken.gson.io.GsonSerializer;
import io.jsonwebtoken.security.SignatureException;
import java.security.KeyPair;
import java.util.Base64;
import java.util.Map;
import net.raphimc.viabedrock.api.util.CryptUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class LoginTokenTest {

    private static final GsonSerializer<Map<String, ?>> SERIALIZER = new GsonSerializer<>();
    private static final GsonDeserializer<Map<String, ?>> DESERIALIZER = new GsonDeserializer<>();

    private final KeyPair keys = CryptUtil.generateEcdsa384KeyPair();

    private JwtBuilder signedToken() {
        return Jwts.builder()
            .json(SERIALIZER)
            .header().add("x5u", Base64.getEncoder().encodeToString(keys.getPublic().getEncoded())).and()
            .claim("salt", "AQID")
            .signWith(keys.getPrivate(), Jwts.SIG.ES384);
    }

    @Test
    void verifiesOrdinaryHandshakeAndSessionSignatures() {
        final String token = signedToken().compact();
        final var handshake = LoginPackets.loginParser().json(DESERIALIZER).keyLocator(CryptUtil.X5U_KEY_LOCATOR).build();
        final var session = LoginPackets.loginParser().json(DESERIALIZER).verifyWith(keys.getPublic()).build();
        assertEquals("AQID", handshake.parseSignedClaims(token).getPayload().get("salt"));
        assertEquals("AQID", session.parseSignedClaims(token).getPayload().get("salt"));
        final var other = LoginPackets.loginParser().json(DESERIALIZER).verifyWith(CryptUtil.generateEcdsa384KeyPair().getPublic()).build();
        assertThrows(SignatureException.class, () -> other.parseSignedClaims(token));
    }

    @Test
    void rejectsCompressedSignedTokensEvenWithValidSignatures() {
        final var handshake = LoginPackets.loginParser().json(DESERIALIZER).keyLocator(CryptUtil.X5U_KEY_LOCATOR).build();
        final var session = LoginPackets.loginParser().json(DESERIALIZER).verifyWith(keys.getPublic()).build();
        for (final var compression : Jwts.ZIP.get().values()) {
            final String token = signedToken().compressWith(compression).compact();
            assertThrows(UnsupportedJwtException.class, () -> handshake.parseSignedClaims(token));
            assertThrows(UnsupportedJwtException.class, () -> session.parseSignedClaims(token));
        }
    }

    @Test
    void disablesJweAndCompressedJweEvenIfADecryptionKeyIsProvided() {
        final var key = Jwts.ENC.A128GCM.key().build();
        final var decryptParser = LoginPackets.loginParser().json(DESERIALIZER).decryptWith(key).build();
        final var handshake = LoginPackets.loginParser().json(DESERIALIZER).keyLocator(CryptUtil.X5U_KEY_LOCATOR).build();

        final String plainJwe = Jwts.builder().json(SERIALIZER).claim("salt", "AQID").encryptWith(key, Jwts.ENC.A128GCM).compact();
        assertThrows(UnsupportedJwtException.class, () -> decryptParser.parseEncryptedClaims(plainJwe));
        assertThrows(UnsupportedJwtException.class, () -> handshake.parseEncryptedClaims(plainJwe));
        assertThrows(UnsupportedJwtException.class, () -> handshake.parseSignedClaims(plainJwe));

        for (final var compression : Jwts.ZIP.get().values()) {
            final String compressedJwe = Jwts.builder()
                .json(SERIALIZER)
                .claim("salt", "AQID")
                .compressWith(compression)
                .encryptWith(key, Jwts.ENC.A128GCM)
                .compact();
            assertThrows(UnsupportedJwtException.class, () -> decryptParser.parseEncryptedClaims(compressedJwe));
            assertThrows(UnsupportedJwtException.class, () -> handshake.parseEncryptedClaims(compressedJwe));
            assertThrows(UnsupportedJwtException.class, () -> handshake.parseSignedClaims(compressedJwe));
        }
    }
}