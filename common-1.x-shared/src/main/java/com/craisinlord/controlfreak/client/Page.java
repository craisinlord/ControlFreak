package com.craisinlord.controlfreak.client;

import net.minecraft.client.gui.GuiGraphics;

interface Page {
    void render(GuiGraphics g, int mouseX, int mouseY);

    void details(GuiGraphics g, int x, int y, int w, int maxY);

    default void scroll(double amount) {
    }

    default void opened() {
    }
}
