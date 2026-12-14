package com.example.guideskint;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Рисует модель из Blockbench (запечённые квады со всеми поворотами). */
public final class SkintRenderer {
    public static final ResourceLocation TEXTURE =
            new ResourceLocation(GuideSkintMod.MODID, "textures/block/guide_skint.png");

    /** Размер модели: 1.0 = влезает в один блок, 1.93 = примерно рост игрока (~1.7 блока). */
    public static final float SCALE = 1.93F;

    private SkintRenderer() {}

    public static void render(PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.scale(SCALE, SCALE, SCALE);
        ps.translate(-0.5, 0, -0.5);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose pose = ps.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float[] q = SkintModelData.QUADS;
        for (int i = 0; i < q.length; i += 23) {
            float nx = q[i + 20], ny = q[i + 21], nz = q[i + 22];
            for (int v = 0; v < 4; v++) {
                int o = i + v * 5;
                vc.vertex(m, q[o], q[o + 1], q[o + 2])
                        .color(255, 255, 255, 255)
                        .uv(q[o + 3], q[o + 4])
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(n, nx, ny, nz)
                        .endVertex();
            }
        }
        ps.popPose();
    }
}
