package com.example.guideskint;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class SkintItemRenderer extends BlockEntityWithoutLevelRenderer {
    public SkintItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buffers,
                             int light, int overlay) {
        // в руке и в инвентаре предмет остаётся небольшим
        float k = 1.0F / SkintRenderer.SCALE;
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.scale(k, k, k);
        ps.translate(-0.5, 0, -0.5);
        SkintRenderer.render(ps, buffers, light, overlay);
        ps.popPose();
    }
}
