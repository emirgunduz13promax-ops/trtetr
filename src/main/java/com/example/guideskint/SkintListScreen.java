package com.example.guideskint;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Окно со всеми скинтами: выбираешь, куда телепортироваться. */
public class SkintListScreen extends Screen {
    private static final int PER_PAGE = 6;
    private static final int WIDTH = 240;

    private final List<NetworkHandler.Info> list;
    private final int current;
    private int page = 0;

    public SkintListScreen(List<NetworkHandler.Info> list, int current) {
        super(Component.translatable("gui.guideskint.list_title"));
        this.list = list;
        this.current = current;
        this.page = Math.max(0, current) / PER_PAGE;
    }

    private int pages() {
        return Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
    }

    private static String dimName(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> "Верхний мир";
            case "minecraft:the_nether" -> "Незер";
            case "minecraft:the_end" -> "Энд";
            default -> dim;
        };
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int top = height / 2 - 80;
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < list.size(); i++) {
            int idx = start + i;
            NetworkHandler.Info info = list.get(idx);
            String label = info.name() + "  (" + dimName(info.dim()) + ", "
                    + info.pos().getX() + " " + info.pos().getY() + " " + info.pos().getZ() + ")";
            if (idx == current) {
                label = info.name() + "  - " + Component.translatable("gui.guideskint.here").getString();
            }
            label = font.plainSubstrByWidth(label, WIDTH - 12);
            Button b = Button.builder(Component.literal(label), btn -> {
                NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.TeleportToPacket(info.dim(), info.pos()));
                onClose();
            }).bounds(x, top + i * 24, WIDTH, 20).build();
            b.active = idx != current;
            addRenderableWidget(b);
        }
        int by = top + PER_PAGE * 24 + 4;
        Button prev = Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
                .bounds(x, by, 40, 20).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        Button next = Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
                .bounds(x + WIDTH - 40, by, 40, 20).build();
        next.active = page < pages() - 1;
        addRenderableWidget(next);
    }

    private int openTicks = 0;

    @Override
    public void tick() {
        openTicks++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        // анимация: список выезжает снизу
        float t = Math.min(1.0F, (openTicks + partial) / 6.0F);
        float e = 1.0F - (1.0F - t) * (1.0F - t);
        int top = height / 2 - 80;
        g.pose().pushPose();
        g.pose().translate(0, (1.0F - e) * 16.0F, 0);
        g.drawCenteredString(font, title, width / 2, top - 18, 0xFFFFFF);
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, (page + 1) + " / " + pages(), width / 2, top + PER_PAGE * 24 + 10, 0xAAAAAA);
        g.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
