package com.example.guideskint;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class GuideSkintItem extends BlockItem {
    public static final int MAX_PER_PLAYER = 2;

    public GuideSkintItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        if (!ctx.getLevel().isClientSide && player instanceof ServerPlayer sp) {
            SkintData data = SkintData.get(sp.server);
            data.prune(sp.server);
            if (data.count(sp.getUUID()) >= MAX_PER_PLAYER) {
                sp.displayClientMessage(Component.translatable("message.guideskint.limit"), true);
                return InteractionResult.FAIL;
            }
        }
        return super.place(ctx);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private SkintItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new SkintItemRenderer();
                }
                return renderer;
            }
        });
    }
}
