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
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        // paint here so vanilla widgets draw on top
        this.paint(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrolled(mouseX, mouseY, scrollY);
        return true;
    }
}
