package com.example.guideskint;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}

    public static final KeyMapping TELEPORT_KEY = new KeyMapping(
            "key.guideskint.teleport", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, "key.categories.guideskint");

    /** Кэш: рядом ли скинт (обновляется каждый тик). */
    private static boolean nearSkint = false;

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
            // START: раньше ванильной обработки клавиш
            if (event.phase != TickEvent.Phase.START) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                nearSkint = false;
                return;
            }
            nearSkint = isNearSkint(mc);

            if (mc.screen != null) {
                while (TELEPORT_KEY.consumeClick()) { }
                return;
            }
            while (TELEPORT_KEY.consumeClick()) {
                if (nearSkint) {
                    // Не даём E открыть инвентарь
                    while (mc.options.keyInventory.consumeClick()) { }
                    NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.RequestListPacket());
                }
            }
        }

        @SubscribeEvent
        public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
            if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
            if (!nearSkint) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) return;

            GuiGraphics g = event.getGuiGraphics();
            Component text = Component.translatable("message.guideskint.press_e");
            int x = 8;
            int y = mc.getWindow().getGuiScaledHeight() - 60;
            g.drawString(mc.font, text, x, y, 0xFFFFFF, true);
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
