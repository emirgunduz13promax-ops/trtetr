package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class GuideSkintBlockEntity extends BlockEntity {
    /** Клиентское время, когда блок впервые отрисован (для анимации появления). */
    public long bornTick = -1;

    public GuideSkintBlockEntity(BlockPos pos, BlockState state) {
        super(GuideSkintMod.GUIDE_SKINT_BE.get(), pos, state);
    }

    /** Модель больше блока, поэтому расширяем область отрисовки. */
    @Override
    public AABB getRenderBoundingBox() {
        BlockPos p = getBlockPos();
        return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + 3, p.getZ() + 2);
    }
}
