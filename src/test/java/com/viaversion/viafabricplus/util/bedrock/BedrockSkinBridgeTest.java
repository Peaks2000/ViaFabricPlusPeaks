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

import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.raphimc.viabedrock.protocol.model.SkinData;
import net.raphimc.viabedrock.protocol.storage.AuthData;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import net.raphimc.viabedrock.protocol.types.primitive.ImageType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class BedrockSkinBridgeTest {

    @Test
    public void remoteCapeUsesJavaFaceCoordinatesAcrossCanvasSizes() {
        for (final int scale : new int[]{1, 2}) {
            for (final int[] size : new int[][]{{22, 17}, {32, 32}, {64, 32}, {64, 64}}) {
                final BufferedImage image = new BufferedImage(size[0] * scale, size[1] * scale, BufferedImage.TYPE_INT_ARGB);
                image.setRGB(scale, scale, 0xFF012345);
                image.setRGB(21 * scale, 16 * scale, 0xABCDEF12);
                final BufferedImage cape = BedrockSkinBridge.normalizeBedrockCape(image);
                assertNotNull(cape);
                assertEquals(64, cape.getWidth());
                assertEquals(32, cape.getHeight());
                assertEquals(0xFF012345, cape.getRGB(1, 1));
                assertEquals(0xABCDEF12, cape.getRGB(21, 16));
                assertEquals(0, cape.getRGB(22, 16));
            }
        }
    }

    @Test
    public void remoteCapeKeepsImageLimitsAndDoesNotChangeJavaLoginTextures() {
        assertNull(BedrockSkinBridge.normalizeBedrockCape(null));
        assertNull(BedrockSkinBridge.normalizeBedrockCape(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeBedrockCape(new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeBedrockCape(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeBedrockCape(new BufferedImage(22, 16, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeBedrockCape(new BufferedImage(1056, 1056, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeCape(new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)));
    }

    @Test
    public void oversizedSkinImagePreservesTheFollowingPacketFields() {
        final var bytes = Unpooled.buffer();
        try {
            bytes.writeIntLE(2049).writeIntLE(1);
            BedrockTypes.BYTE_ARRAY.write(bytes, new byte[2049 * 4]);
            BedrockTypes.STRING.write(bytes, "following-field");

            assertNull(new ImageType(2048).read(bytes));
            assertEquals("following-field", BedrockTypes.STRING.read(bytes));
            assertEquals(0, bytes.readableBytes());
        } finally {
            bytes.release();
        }
    }

    @Test
    public void highResolutionClassicTextureIsReducedToAnOpaqueStandardJavaModel() {
        final BufferedImage classicSkin = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        classicSkin.setRGB(20, 20, 0xFF112233);
        classicSkin.setRGB(80, 16, 0x00445566);
        classicSkin.setRGB(80, 64, 0xFFCA8642); // right-arm overlay

        final BufferedImage normalized = BedrockSkinBridge.normalizeSkin(classicSkin);

        assertNotNull(normalized);
        assertEquals(64, normalized.getWidth());
        assertEquals(64, normalized.getHeight());
        assertEquals(0xFF112233, normalized.getRGB(10, 10));
        assertEquals(0x00445566, normalized.getRGB(40, 8));
        assertEquals(0xFFCA8642, normalized.getRGB(40, 16));
        assertEquals(0xFF000000, normalized.getRGB(20, 52) & 0xFF000000);
        assertTrue((normalized.getRGB(20, 52) & 0x00FFFFFF) != 0);
    }

    @Test
    public void absentModernLeftLimbsMirrorRightBaseAndOverlayFaces() {
        final BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        skin.setRGB(0, 20, 0xFF102030);  // right-leg base side
        skin.setRGB(4, 36, 0xFF405060);  // right-leg overlay side
        skin.setRGB(40, 20, 0xFF708090); // right-arm base side
        skin.setRGB(44, 36, 0xFFA0B0C0); // right-arm overlay side

        final BufferedImage normalized = BedrockSkinBridge.normalizeSkin(skin);

        assertNotNull(normalized);
        assertEquals(0xFF102030, normalized.getRGB(27, 52));
        assertEquals(0xFF405060, normalized.getRGB(7, 52));
        assertEquals(0xFF405060, normalized.getRGB(23, 52));
        assertEquals(0xFF708090, normalized.getRGB(43, 52));
        assertEquals(0xFFA0B0C0, normalized.getRGB(55, 52));
        assertEquals(0xFFA0B0C0, normalized.getRGB(39, 52));
    }

    @Test
    public void existingAsymmetricLeftLimbPixelsAreNeverMirroredOver() {
        final BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        skin.setRGB(40, 20, 0xFF112233);
        skin.setRGB(32, 52, 0xFFABCDEF);

        final BufferedImage normalized = BedrockSkinBridge.normalizeSkin(skin);

        assertNotNull(normalized);
        assertEquals(0xFFABCDEF, normalized.getRGB(32, 52));
    }

    @Test
    public void personaAtlasUsesBundledFallbackWithoutChangingClassicNormalization() {
        final BufferedImage atlas = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        final SkinData creator = skinData(atlas, true, List.of());
        final SkinData creatorWithPieces = skinData(atlas, false, List.of(
                new SkinData.PersonaPieceData("piece", "Body", UUID.randomUUID().toString(), false, "product")));
        final SkinData classic = skinData(atlas, false, List.of());

        assertTrue(BedrockSkinBridge.requiresPersonaFallback(creator));
        assertTrue(BedrockSkinBridge.requiresPersonaFallback(creatorWithPieces));
        assertFalse(BedrockSkinBridge.requiresPersonaFallback(classic));
        assertNotNull(BedrockSkinBridge.normalizeSkin(classic.skinData()));
    }

    @Test
    public void nonSkinPersonaAtlasFallsBackInsteadOfRegisteringIllegalGeometry() {
        assertNull(BedrockSkinBridge.normalizeSkin(
                new BufferedImage(96, 64, BufferedImage.TYPE_INT_ARGB)));
        assertNull(BedrockSkinBridge.normalizeSkin(
                new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_ARGB)));
    }

    @Test
    public void signedJavaSkinBecomesTrustedStandardBedrockClaims() {
        final BufferedImage javaSkin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        javaSkin.setRGB(1, 1, 0xFF123456);
        final Map<String, Object> claims = new HashMap<>();
        claims.put("SkinGeometryData", "preserved-standard-geometry");

        assertTrue(BedrockSkinBridge.applyClientSkinClaims(claims, javaSkin, true, true, null));
        assertEquals(true, claims.get("TrustedSkin"));
        assertEquals(false, claims.get("PersonaSkin"));
        assertEquals(true, claims.get("OverrideSkin"));
        assertEquals("slim", claims.get("ArmSize"));
        assertEquals(64, claims.get("SkinImageWidth"));
        assertEquals(64, claims.get("SkinImageHeight"));
        assertEquals("preserved-standard-geometry", claims.get("SkinGeometryData"));

        final String resourcePatch = new String(Base64.getDecoder().decode(
                (String) claims.get("SkinResourcePatch")), StandardCharsets.UTF_8);
        assertTrue(resourcePatch.contains("geometry.humanoid.customSlim"));
    }

    @Test
    public void theSameJavaPixelsUseDistinctWideAndSlimBedrockSkinIds() {
        final BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        final Map<String, Object> wide = new HashMap<>();
        final Map<String, Object> slim = new HashMap<>();
        assertTrue(BedrockSkinBridge.applyClientSkinClaims(wide, skin, false, true, null));
        assertTrue(BedrockSkinBridge.applyClientSkinClaims(slim, skin, true, true, null));
        assertFalse(wide.get("SkinId").equals(slim.get("SkinId")));
    }

    @Test
    public void authenticatedPlayFabIdentityIsAvailableForTheLoginSkin() {
        final String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{}".getBytes(StandardCharsets.UTF_8));
        final String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"mid\":\"ABCDEF0123456789\"}".getBytes(StandardCharsets.UTF_8));

        assertEquals("ABCDEF0123456789", new AuthData(header + "." + payload, null).getPlayFabId());
    }

    @Test
    public void unsignedJavaTextureCannotClaimBedrockTrust() {
        final BufferedImage javaSkin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        final Map<String, Object> claims = new HashMap<>();

        assertFalse(BedrockSkinBridge.applyClientSkinClaims(claims, javaSkin, false, false, null));
        assertFalse(claims.containsKey("TrustedSkin"));
    }

    @Test
    public void bundledDefaultSkinIsAValidOfflineTrustedSource() {
        assertTrue(BedrockSkinBridge.isTrustedClientSource(false, false, true));
        assertTrue(BedrockSkinBridge.isTrustedClientSource(true, true, false));
        assertFalse(BedrockSkinBridge.isTrustedClientSource(false, true, false));
        assertFalse(BedrockSkinBridge.isTrustedClientSource(true, false, false));
    }

    @Test
    public void preparedJavaSkinWinsOnlyForTheLocalPlayer() {
        final UUID profileId = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
        assertTrue(BedrockSkinBridge.shouldPreferPreparedClientSkin(profileId, profileId));
        assertFalse(BedrockSkinBridge.shouldPreferPreparedClientSkin(
                profileId, UUID.fromString("fedcba98-7654-3210-fedc-ba9876543210")));
    }

    @Test
    public void highResolutionRenderingPreservesSubpixelAndAsymmetricLimbDetail() {
        final BufferedImage source = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(2, 2, 0xFF123456);
        source.setRGB(3, 2, 0xFFABCDEF);
        source.setRGB(72, 104, 0xFF112233); // real left-arm face prevents replacement
        source.setRGB(88, 40, 0xFF445566);
        final BufferedImage result = BedrockSkinBridge.prepareClassicRenderTexture(source);
        assertEquals(128, result.getWidth());
        assertEquals(0xFF123456, result.getRGB(2, 2));
        assertEquals(0xFFABCDEF, result.getRGB(3, 2));
        assertEquals(0xFF112233, result.getRGB(72, 104));
        assertEquals(0, source.getRGB(32, 96)); // repairs never mutate input
    }

    @Test
    public void highResolutionLegacyLegIsMirroredAtItsOriginalResolution() {
        final BufferedImage source = new BufferedImage(128, 64, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(8, 40, 0xFF102030);
        source.setRGB(9, 40, 0xFF405060);
        final BufferedImage result = BedrockSkinBridge.prepareClassicRenderTexture(source);
        assertEquals(128, result.getHeight());
        assertEquals(0xFF102030, result.getRGB(47, 104));
        assertEquals(0xFF405060, result.getRGB(46, 104));
    }

    private static SkinData skinData(final BufferedImage skin, final boolean persona,
                                     final List<SkinData.PersonaPieceData> pieces) {
        return new SkinData("skin", "", skin, List.of(), null, "", "", "",
                false, persona, false, false, "", "", "Wide", "", pieces, List.of(), false);
    }

}
