package com.craisinlord.controlfreak.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

interface Page {
    void render(GuiGraphicsExtractor g, int mouseX, int mouseY);

    void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY);

    default void scroll(double amount) {
    }

    default void opened() {
    }
}
