package com.example.guideskint;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Окно «Назови путеводный скинт» после установки. */
public class SkintNameScreen extends Screen {
    private final String dim;
    private final BlockPos pos;
    private final String defaultName;
    private EditBox box;

    public SkintNameScreen(String dim, BlockPos pos, String defaultName) {
        super(Component.translatable("gui.guideskint.name_title"));
        this.dim = dim;
        this.pos = pos;
        this.defaultName = defaultName;
    }

    @Override
    protected void init() {
        box = new EditBox(font, width / 2 - 100, height / 2 - 10, 200, 20, Component.empty());
        box.setMaxLength(24);
        box.setValue(defaultName);
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.translatable("gui.guideskint.done"), b -> confirm())
                .bounds(width / 2 - 50, height / 2 + 20, 100, 20).build());
    }

    private void confirm() {
        NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.RenamePacket(dim, pos, box.getValue()));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) { // Enter
            confirm();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private int openTicks = 0;

    @Override
    public void tick() {
        openTicks++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        // анимация: окно выезжает снизу
        float t = Math.min(1.0F, (openTicks + partial) / 6.0F);
        float e = 1.0F - (1.0F - t) * (1.0F - t);
        g.pose().pushPose();
        g.pose().translate(0, (1.0F - e) * 16.0F, 0);
        g.drawCenteredString(font, title, width / 2, height / 2 - 32, 0xFFFFFF);
        super.render(g, mx, my, partial);
        g.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
