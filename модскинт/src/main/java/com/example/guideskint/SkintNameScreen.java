package com.example.guideskint;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class SkintNameScreen extends Screen {
    private final BlockPos pos;
    private final String dim;
    private EditBox nameBox;

    public SkintNameScreen(BlockPos pos, String dim) {
        super(Component.translatable("gui.guideskint.name_title"));
        this.pos = pos;
        this.dim = dim;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int cy = height / 2;
        nameBox = new EditBox(font, cx - 100, cy - 10, 200, 20, Component.translatable("gui.guideskint.name_hint"));
        nameBox.setMaxLength(32);
        nameBox.setValue("Skint");
        nameBox.setFocused(true);
        addRenderableWidget(nameBox);
        setInitialFocus(nameBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.guideskint.confirm"), b -> confirm())
                .bounds(cx - 50, cy + 20, 100, 20).build());
    }

    private void confirm() {
        String name = nameBox.getValue().trim();
        if (name.isEmpty()) name = "Skint";
        NetworkHandler.CHANNEL.sendToServer(new NetworkHandler.SetNamePacket(pos, dim, name));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) { // Enter
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
