package com.example.guideskint;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;

public class SkintBlockEntityRenderer implements BlockEntityRenderer<GuideSkintBlockEntity> {
    @Override
    public void render(GuideSkintBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = be.getBlockState().getValue(GuideSkintBlock.FACING);
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        ps.translate(-0.5, 0, -0.5);
        SkintRenderer.render(ps, buffers, light, overlay);
        ps.popPose();
    }
}
