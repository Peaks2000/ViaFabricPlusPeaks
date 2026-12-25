/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.skin_loading;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.viaversion.viafabricplus.injection.access.core.ICustomPolygonCube;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModelPart.Cube.class, priority = 500)
public abstract class MixinModelPart_Cube implements ICustomPolygonCube {

    @Shadow
    @Final
    public ModelPart.Polygon[] polygons;

    @Unique
    private boolean viaFabricPlus$customPolygons;

    @Override
    public void viaFabricPlus$markCustomPolygons() {
        this.viaFabricPlus$customPolygons = true;
    }

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void compileCustomPolygons(final PoseStack.Pose pose, final VertexConsumer vertexConsumer,
                                       final int packedLight, final int packedOverlay, final int color,
                                       final CallbackInfo ci) {
        if (!this.viaFabricPlus$customPolygons) {
            return;
        }
        // Emit directly from this.polygons before renderers that cache ModelPart.Cube geometry at construction time
        // (such as Sodium's CubeMixin) can substitute their cached ModelCuboid.
        final Matrix4f matrix = pose.pose();
        final Vector3f normal = new Vector3f();
        final Vector3f pos = new Vector3f();
        for (final ModelPart.Polygon polygon : this.polygons) {
            pose.transformNormal(polygon.normal(), normal);
            final float nx = normal.x();
            final float ny = normal.y();
            final float nz = normal.z();
            for (final ModelPart.Vertex vertex : polygon.vertices()) {
                matrix.transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), pos);
                vertexConsumer.addVertex(pos.x(), pos.y(), pos.z(), color, vertex.u(), vertex.v(), packedOverlay, packedLight, nx, ny, nz);
            }
        }
        ci.cancel();
    }

}
