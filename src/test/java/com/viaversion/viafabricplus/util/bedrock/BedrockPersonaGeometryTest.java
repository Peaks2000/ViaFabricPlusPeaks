/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.raphimc.viabedrock.protocol.model.SkinData;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BedrockPersonaGeometryTest {
    private static final String BODY = "{\"name\":\"body\",\"pivot\":[0,12,0],\"cubes\":[{\"origin\":[-4,0,-2],\"size\":[8,12,4],\"uv\":[16,16]}]}";
    private static final String HEAD = "{\"name\":\"head\",\"parent\":\"body\",\"pivot\":[0,24,0],\"cubes\":[{\"origin\":[-4,24,-4],\"size\":[8,8,8],\"uv\":[0,0],\"rotation\":[0,45,0]}]}";

    @Test void preservesCreatorAtlasAndBakesTheParentSkeleton() {
        final SkinData skin = skin(BODY + "," + HEAD);
        skin.skinData().setRGB(44, 44, 0xFF778899);
        final var geometry = BedrockPersonaGeometry.parse(skin);
        assertNotNull(geometry);
        assertFalse(BedrockSkinBridge.requiresPersonaFallback(skin));
        assertArrayEquals(new float[]{0,28,0}, geometry.bones().get("head").cubes().getFirst().pivot());
        final var body = geometry.bake(false).root().getChild("body");
        assertEquals(12, body.y);
        assertEquals(-12, body.getChild("head").y);
        final var cube = body.getChild("head").getChild("cube_0");
        assertEquals(-4, cube.y);
        assertEquals((float) (Math.PI / 4), cube.yRot, 0.00001);
        assertEquals(6, cube.getRandomCube(RandomSource.create(1)).polygons.length);
    }

    @Test void mirroredPerFaceUvChangesTextureAndKeepsOutwardNormals() {
        final var geometry = BedrockPersonaGeometry.parse(skin("{\"name\":\"body\",\"cubes\":[{\"origin\":[0,0,0],\"size\":[4,4,4],\"mirror\":true,\"uv\":{\"east\":{\"uv\":[8,12],\"uv_size\":[4,4]}}}]}"));
        assertNotNull(geometry);
        final var cube = geometry.bake(false).root().getChild("body").getChild("cube_0").getRandomCube(RandomSource.create(1));
        assertEquals(1, cube.polygons.length);
        final var polygon = cube.polygons[0];
        assertEquals(-1, polygon.normal().x());
        float minU = 1, maxU = 0;
        for (var vertex : polygon.vertices()) { minU = Math.min(minU, vertex.u()); maxU = Math.max(maxU, vertex.u()); }
        assertEquals(8F / 64, minU);
        assertEquals(12F / 64, maxU);
    }

    @Test void rendersDressingRoomGeometryWithoutThePersonaFlag() {
        final var skin = skin(BODY);
        final var appearance = new BedrockSkinAppearance(skin.skinData(), null, skin.skinResourcePatch(),
            skin.geometryData(), "wide", false, false, List.of());
        assertTrue(BedrockPersonaGeometry.usesCustomGeometry(appearance));
        assertNotNull(BedrockPersonaGeometry.parse(appearance));

        final var classic = new BedrockSkinAppearance(skin.skinData(), null,
            "{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}", skin.geometryData(), "wide", false, false, List.of());
        assertFalse(BedrockPersonaGeometry.usesCustomGeometry(classic));
    }

    @Test void serverMeshWithClassicNameNeedsNeitherPremiumNorPersonaFlags() {
        final var original = skin(BODY + "," + meshBone("head", 1));
        for (String id : List.of("geometry.humanoid", "geometry.humanoid.custom", "geometry.humanoid.customSlim")) {
            final String patch = original.skinResourcePatch().replace("geometry.creator", id);
            final String data = original.geometryData().replace("geometry.creator", id);
            final var mesh = new BedrockSkinAppearance(original.skinData(), null, patch, data, "wide", false, false, List.of());
            final var geometry = BedrockPersonaGeometry.forRendering(mesh, false, false);
            assertNotNull(geometry);
            assertEquals(1, geometry.bones().get("head").polygons().size());
            assertEquals(1, geometry.bones().get("body").cubes().size());

            final var classic = new BedrockSkinAppearance(original.skinData(), null, patch,
                skin(BODY).geometryData().replace("geometry.creator", id), "wide", false, false, List.of());
            assertNull(BedrockPersonaGeometry.forRendering(classic, false, false));
            final var unselected = new BedrockSkinAppearance(original.skinData(), null, patch,
                original.geometryData(), "wide", false, false, List.of());
            assertNull(BedrockPersonaGeometry.forRendering(unselected, false, false));
        }
    }

    @Test void creatorMeshSurvivesEmptyOptionalArraysAndIndependentAtlasScales() {
        final String head = meshBone("head", 1).replace("\"poly_mesh\"", "\"cubes\":[],\"texture_meshes\":[],\"poly_mesh\"");
        final var skin = skin(BODY + "," + head);
        final var appearance = new BedrockSkinAppearance(skin.skinData(), null, skin.skinResourcePatch(),
            skin.geometryData().replace("\"texture_width\":64", "\"texture_width\":256"), "wide", true, false, List.of());
        final var geometry = BedrockPersonaGeometry.parse(appearance);
        assertNotNull(geometry);
        assertEquals(1, geometry.bones().get("head").polygons().size());
        final var cube = geometry.bake(false).root().getChild("body").getChild("cube_0").getRandomCube(RandomSource.create(1));
        final var front = java.util.Arrays.stream(cube.polygons).filter(p -> p.normal().z() == -1).findFirst().orElseThrow();
        assertEquals(28F / 256, front.vertices()[0].u());
        assertEquals(20F / 64, front.vertices()[0].v());
        assertNull(BedrockPersonaGeometry.parse(skin(head.replace("\"texture_meshes\":[]", "\"texture_meshes\":[{}]"))));
    }

    @Test void ignoresOnlyTheOutOfAtlasSideOfAServerCostume() {
        final String side = """
            {"north":{"uv":[4,8],"uv_size":[4,4]},"south":{"uv":[4,63],"uv_size":[4,4]}}
            """;
        final var geometry = BedrockPersonaGeometry.parse(skin(BODY.replace("[16,16]", side)));
        assertNotNull(geometry);
        final var cube = geometry.bake(false).root().getChild("body").getChild("cube_0").getRandomCube(RandomSource.create(1));
        assertEquals(1, cube.polygons.length);
        assertEquals(-1F, cube.polygons[0].normal().z());
    }

    @Test void rotatesNamedMaterialFacesUsingTheSerializedAtlas() {
        final String bone = "{\"name\":\"body\",\"cubes\":[{\"origin\":[0,0,0],\"size\":[4,4,4],"
            + "\"uv\":{\"north\":{\"uv\":[8,12],\"uv_size\":[4,4],\"material_instance\":\"skin\"%s}}}]}";
        final var before = BedrockPersonaGeometry.parse(skin(bone.formatted("")));
        final var rotated = BedrockPersonaGeometry.parse(skin(bone.formatted(",\"uv_rotation\":90")));
        assertNotNull(before);
        assertNotNull(rotated);
        final var originalFace = before.bake(false).root().getChild("body").getChild("cube_0")
            .getRandomCube(RandomSource.create(1)).polygons[0];
        final var rotatedFace = rotated.bake(false).root().getChild("body").getChild("cube_0")
            .getRandomCube(RandomSource.create(1)).polygons[0];
        assertEquals(originalFace.vertices()[1].u(), rotatedFace.vertices()[0].u());
        assertEquals(originalFace.vertices()[1].v(), rotatedFace.vertices()[0].v());
        assertEquals(originalFace.vertices()[0].x(), rotatedFace.vertices()[0].x());
    }

    @Test void rejectsMissingPiecesCyclesAndInvalidAtlasBounds() {
        assertNull(BedrockPersonaGeometry.parse(skin(HEAD)));
        assertNull(BedrockPersonaGeometry.parse(skin(BODY.replace("\"body\"", "\"body\",\"parent\":\"head\"") + "," + HEAD)));
        assertNull(BedrockPersonaGeometry.parse(skin(BODY.replace("[16,16]", "[63,63]"))));
        assertNull(BedrockPersonaGeometry.parse(skin(BODY.replace("\"uv\":[16,16]", "\"inflate\":-8,\"uv\":[16,16]"))));
    }

    @Test void usesOnlyResourcePatchSelectedGeometry() {
        SkinData original = skin(BODY);
        SkinData missing = new SkinData(original.skinId(), "{\"geometry\":{\"default\":\"missing\"}}", original.skinData(), List.of(), null, original.geometryData(), "", "", false, true, false, false, "", "", "Wide", "#FFFFFFFF", List.of(), List.of(), false);
        assertNull(BedrockPersonaGeometry.parse(missing));
    }

    @Test void bakesLargeIndexedSkinsInOrderWithoutPaddingTheLastBatch() {
        final var source = skin(meshBone("body", 4097) + "," + meshBone("head", 2048));
        final var geometry = BedrockPersonaGeometry.parse(source);
        assertNotNull(geometry);
        final var polygons = geometry.bones().get("body").polygons();
        assertEquals(4097, polygons.size());
        assertEquals(2048, geometry.bones().get("head").polygons().size());
        final var batches = BedrockPersonaGeometry.bakeMesh(polygons);
        assertEquals(683, batches.size());
        int index = 0;
        for (var batch : batches) {
            for (var polygon : batch.polygons) {
                assertSame(polygons.get(index++), polygon);
            }
        }
        assertEquals(polygons.size(), index);
        final int[] vertices = {0};
        final VertexConsumer sink = (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
            new Class<?>[]{VertexConsumer.class}, (proxy, method, args) -> {
                if (method.getName().equals("addVertex")) vertices[0]++;
                return proxy;
            });
        geometry.bake(false).renderToBuffer(new PoseStack(), sink, 0, 0, -1);
        assertEquals((4097 + 2048) * 4, vertices[0]);
    }

    @Test void meshWindingFollowsTheNormalAfterChangingCoordinateSystems() {
        final String triangle = meshBone("head", 1);
        for (String bone : List.of(triangle, triangle.replace("[1,0,1],[2,0,2]", "[2,0,2],[1,0,1]"))) {
            final var polygon = BedrockPersonaGeometry.parse(skin(bone)).bones().get("head").polygons().getFirst();
            final var vertices = polygon.vertices();
            assertEquals(1, polygon.normal().z());
            assertEquals(-1, vertices[1].y());
            assertEquals(0, vertices[1].v());
            assertEquals(1, vertices[2].x());
            assertEquals(1, vertices[2].u());
            assertSame(vertices[2], vertices[3]);
        }
    }

    @Test void keepsAnEmptyMeshParentButRequiresVisibleGeometry() {
        final String empty = "{\"name\":\"body\",\"poly_mesh\":{\"polys\":[]}}";
        assertNull(BedrockPersonaGeometry.parse(skin(empty)));
        final var geometry = BedrockPersonaGeometry.parse(skin(empty + "," + HEAD));
        assertNotNull(geometry);
        assertNotNull(geometry.bake(true).root().getChild("body").getChild("head"));
    }

    @Test void rejectsInvalidMeshIndicesAndAppliesTheFaceLimitAcrossBones() {
        assertNull(BedrockPersonaGeometry.parse(skin(meshBone("body", 1).replace("[2,0,2]", "[3,0,2]"))));
        assertNull(BedrockPersonaGeometry.parse(skin(meshBone("body", 8192) + "," + meshBone("head", 8193))));
    }

    private static String meshBone(final String name, final int count) {
        final String triangle = "[[0,0,0],[1,0,1],[2,0,2]]";
        return """
            {"name":"%s","poly_mesh":{"normalized_uvs":true,"positions":[[0,0,0],[1,0,0],[0,1,0]],
            "normals":[[0,0,1]],"uvs":[[0,0],[1,0],[0,1]],"polys":[%s]}}
            """.formatted(name, (triangle + ",").repeat(count - 1) + triangle);
    }

    private static SkinData skin(final String bones) {
        return new SkinData("creator", "{\"geometry\":{\"default\":\"geometry.creator\"}}", new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB), List.of(), null,
            "{\"format_version\":\"1.12.0\",\"minecraft:geometry\":[{\"description\":{\"identifier\":\"geometry.creator\",\"texture_width\":64,\"texture_height\":64},\"bones\":[" + bones + "]}]}", "1.12.0", "", false, true, false, false, "", "", "Wide", "#FFFFFFFF", List.of(), List.of(), false);
    }
}
