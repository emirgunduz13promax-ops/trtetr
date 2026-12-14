package com.example.guideskint;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class ClientEvents {
    private ClientEvents() {}

    /** По умолчанию E (совпадает с инвентарём, но рядом со скинтом открывается список скинтов). */
    public static final KeyMapping OPEN_KEY = new KeyMapping(
            "key.guideskint.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, "key.categories.guideskint");

    private static boolean nearby = false;

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(OPEN_KEY);
        }

        @SubscribeEvent
        public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(GuideSkintMod.GUIDE_SKINT_BE.get(), ctx -> new SkintBlockEntityRenderer());
        }

        @SubscribeEvent
        public static void onOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("press_prompt", (gui, g, partialTick, w, h) -> {
                Minecraft mc = Minecraft.getInstance();
                if (!nearby || mc.screen != null || mc.options.hideGui) return;
                Component text = Component.translatable("message.guideskint.press", OPEN_KEY.getTranslatedKeyMessage());
                int tw = mc.font.width(text);
                int x = w - tw - 12;
                int y = h - 40;
                g.fill(x - 4, y - 3, x + tw + 4, y + mc.font.lineHeight + 3, 0x90000000);
                g.drawString(mc.font, text, x, y, 0xFFFFFF, true);
            });
        }
    }

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            // START: раньше ванильной обработки клавиш (E открывает инвентарь)
            if (event.phase != TickEvent.Phase.START) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                nearby = false;
                while (OPEN_KEY.consumeClick()) { }
                return;
            }
            nearby = mc.screen == null && isNearSkint(mc);
            while (OPEN_KEY.consumeClick()) {
                if (nearby) {
                    // не даём E одновременно открыть инвентарь
                    while (mc.options.keyInventory.consumeClick()) { }
                    NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.RequestListPacket());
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
