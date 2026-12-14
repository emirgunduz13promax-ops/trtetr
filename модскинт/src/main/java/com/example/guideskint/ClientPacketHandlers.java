package com.example.guideskint;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Клиентские обработчики сетевых пакетов (только Dist.CLIENT). */
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {}

    public static void openNameScreen(BlockPos pos, String dim) {
        Minecraft.getInstance().setScreen(new SkintNameScreen(pos, dim));
    }

    public static void openSelectScreen(List<SkintData.Entry> entries, BlockPos nearPos, String nearDim) {
        Minecraft.getInstance().setScreen(new SkintSelectScreen(entries, nearPos, nearDim));
    }
}
