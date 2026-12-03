package com.craisinlord.controlfreak.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class BaseScreen extends Screen {
    BaseScreen(Component title) {
        super(title);
    }

    abstract void paint(GuiGraphics g, int mouseX, int mouseY);

    abstract void scrolled(double mouseX, double mouseY, double scroll);

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // 1.20.1 screens dont draw their own background
        this.renderBackground(g);
        this.paint(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scroll) {
        this.scrolled(mouseX, mouseY, scroll);
        return true;
    }
}
