package com.example.guideskint;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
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

    /** B: сесть на скинт рядом. */
    public static final KeyMapping SIT_KEY = new KeyMapping(
            "key.guideskint.sit", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.guideskint");

    /** E: использовать (открыть список), только пока сидишь на скинте. */
    public static final KeyMapping OPEN_KEY = new KeyMapping(
            "key.guideskint.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, "key.categories.guideskint");

    private static boolean nearby = false;
    private static boolean seated = false;
    private static float sitAnim = 0, useAnim = 0;

    // затемнение экрана при телепорте
    private static float fadeAlpha = 0, fadePrev = 0;
    private static int fadeDir = 0, fadeHold = 0;

    public static void startFade(boolean out) {
        fadeDir = out ? 1 : -1;
        fadeHold = 0;
    }

    private static float approach(float v, float target) {
        return v < target ? Math.min(target, v + 0.2F) : Math.max(target, v - 0.2F);
    }

    private static void drawPrompt(GuiGraphics g, Minecraft mc, Component text, int w, int y, float anim) {
        int a = (int) (anim * 255);
        if (a < 8) return;
        int tw = mc.font.width(text);
        int x = w - tw - 12 + (int) ((1.0F - anim) * 24); // выезжает справа
        g.fill(x - 4, y - 3, x + tw + 4, y + mc.font.lineHeight + 3, ((int) (anim * 0x90)) << 24);
        g.drawString(mc.font, text, x, y, (a << 24) | 0xFFFFFF, true);
    }

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(SIT_KEY);
            event.register(OPEN_KEY);
        }

        @SubscribeEvent
        public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(GuideSkintMod.GUIDE_SKINT_BE.get(), ctx -> new SkintBlockEntityRenderer());
            event.registerEntityRenderer(GuideSkintMod.SEAT.get(), NoopRenderer::new);
        }

        @SubscribeEvent
        public static void onOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("press_prompt", (gui, g, partialTick, w, h) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.screen != null || mc.options.hideGui) return;
                drawPrompt(g, mc, Component.translatable("message.guideskint.sit", SIT_KEY.getTranslatedKeyMessage()),
                        w, h - 40, sitAnim);
                drawPrompt(g, mc, Component.translatable("message.guideskint.use", OPEN_KEY.getTranslatedKeyMessage()),
                        w, h - 58, useAnim);
                drawPrompt(g, mc, Component.translatable("message.guideskint.stand", mc.options.keyShift.getTranslatedKeyMessage()),
                        w, h - 40, useAnim);
            });
            event.registerAboveAll("fade", (gui, g, partialTick, w, h) -> {
                float a = Mth.lerp(partialTick, fadePrev, fadeAlpha);
                if (a > 0.003F) {
                    g.fill(0, 0, w, h, ((int) (Mth.clamp(a, 0, 1) * 255)) << 24);
                }
            });
        }
    }

    @Mod.EventBusSubscriber(modid = GuideSkintMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            // START: раньше ванильной обработки клавиш (E открывает инвентарь)
            if (event.phase != TickEvent.Phase.START) return;

            // быстрое затемнение (~0.3 с) и осветление (~0.4 с)
            fadePrev = fadeAlpha;
            if (fadeDir > 0) {
                fadeAlpha = Math.min(1.0F, fadeAlpha + 1.0F / 6.0F);
                if (fadeAlpha >= 1.0F && ++fadeHold > 60) fadeDir = -1; // страховка
            } else if (fadeDir < 0) {
                fadeAlpha = Math.max(0.0F, fadeAlpha - 1.0F / 8.0F);
                if (fadeAlpha <= 0.0F) fadeDir = 0;
            }

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                nearby = false;
                seated = false;
                sitAnim = approach(sitAnim, 0);
                useAnim = approach(useAnim, 0);
                while (SIT_KEY.consumeClick()) { }
                while (OPEN_KEY.consumeClick()) { }
                return;
            }

            seated = mc.player.getVehicle() instanceof SeatEntity;
            nearby = mc.screen == null && isNearSkint(mc);
            sitAnim = approach(sitAnim, nearby && !seated ? 1 : 0);
            useAnim = approach(useAnim, seated ? 1 : 0);

            while (SIT_KEY.consumeClick()) {
                if (nearby && !seated) {
                    NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.SitPacket());
                }
            }
            while (OPEN_KEY.consumeClick()) {
                if (seated && mc.screen == null) {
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
