package com.example.guideskint;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class SkintSelectScreen extends Screen {
    private final List<SkintData.Entry> targets;
    private int scroll;

    public SkintSelectScreen(List<SkintData.Entry> entries, BlockPos nearPos, String nearDim) {
        super(Component.translatable("gui.guideskint.select_title"));
        this.targets = new ArrayList<>();
        for (SkintData.Entry e : entries) {
            if (e.dim().equals(nearDim) && e.pos().equals(nearPos)) continue;
            this.targets.add(e);
        }
    }

    @Override
    protected void init() {
        scroll = 0;
        rebuildButtons();
    }

    private void rebuildButtons() {
        clearWidgets();
        int cx = width / 2;
        int startY = 50;
        int maxVisible = 8;

        int from = Math.max(0, Math.min(scroll, Math.max(0, targets.size() - maxVisible)));
        int to = Math.min(from + maxVisible, targets.size());

        for (int i = from; i < to; i++) {
            SkintData.Entry e = targets.get(i);
            int y = startY + (i - from) * 24;
            String dimShort = e.dim().replace("minecraft:", "");
            String label = e.name() + "  [" + dimShort + "  "
                    + e.pos().getX() + ", " + e.pos().getY() + ", " + e.pos().getZ() + "]";
            final SkintData.Entry target = e;
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.TeleportToPacket(target.dim(), target.pos()));
                onClose();
            }).bounds(cx - 150, y, 300, 20).build());
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.guideskint.cancel"), b -> onClose())
                .bounds(cx - 50, height - 40, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 20, 0xFFFFFF);

        if (targets.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("gui.guideskint.no_targets"), width / 2, height / 2, 0xAAAAAA);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (targets.size() > 8) {
            scroll = (int) Math.max(0, Math.min(targets.size() - 8, scroll - (int) Math.signum(delta)));
            rebuildButtons();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
