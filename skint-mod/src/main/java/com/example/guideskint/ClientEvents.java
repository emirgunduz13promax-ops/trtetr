package com.example.guideskint;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}

    public static final KeyMapping TELEPORT_KEY = new KeyMapping(
            "key.guideskint.teleport", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, "key.categories.guideskint");

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(TELEPORT_KEY);
        }

        @SubscribeEvent
        public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(GuideSkintMod.GUIDE_SKINT_BE.get(), ctx -> new SkintBlockEntityRenderer());
        }
    }

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            // START: раньше, чем ванильная обработка клавиш (F по умолчанию меняет руки)
            if (event.phase != TickEvent.Phase.START) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) {
                while (TELEPORT_KEY.consumeClick()) { }
                return;
            }
            while (TELEPORT_KEY.consumeClick()) {
                if (isNearSkint(mc)) {
                    // не даём F одновременно поменять предметы в руках
                    while (mc.options.keySwapOffhand.consumeClick()) { }
                    NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.TeleportPacket());
                }
            }
        }

        private static boolean isNearSkint(Minecraft mc) {
            BlockPos p = mc.player.blockPosition();
            int r = SkintTeleport.RADIUS;
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (mc.level.getBlockState(p.offset(dx, dy, dz)).is(GuideSkintMod.GUIDE_SKINT.get())) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }
}
