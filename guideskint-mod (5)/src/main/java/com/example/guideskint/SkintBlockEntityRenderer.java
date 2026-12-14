package com.example.guideskint;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public class SkintBlockEntityRenderer implements BlockEntityRenderer<GuideSkintBlockEntity> {
    private static final float POP_TICKS = 10.0F;

    /** Плавное «выпрыгивание» с небольшим перелётом. */
    private static float easeOutBack(float t) {
        float c1 = 1.70158F, c3 = c1 + 1.0F;
        float u = t - 1.0F;
        return 1.0F + c3 * u * u * u + c1 * u * u;
    }

    @Override
    public void render(GuideSkintBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = be.getLevel();
        float time = level != null ? level.getGameTime() + partialTick : 0.0F;
        if (be.bornTick < 0 && level != null) {
            be.bornTick = level.getGameTime();
        }

        // анимация появления
        float age = time - be.bornTick;
        float pop = age >= POP_TICKS ? 1.0F : Math.max(0.01F, easeOutBack(Math.max(0.0F, age) / POP_TICKS));
        // лёгкое парение вверх-вниз
        float bob = Mth.sin(time * 0.1F) * 0.03F;

        Direction facing = be.getBlockState().getValue(GuideSkintBlock.FACING);
        ps.pushPose();
        ps.translate(0.5, bob, 0.5);
        ps.scale(pop, pop, pop);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        ps.translate(-0.5, 0, -0.5);
        SkintRenderer.render(ps, buffers, light, overlay);
        ps.popPose();
    }
}
