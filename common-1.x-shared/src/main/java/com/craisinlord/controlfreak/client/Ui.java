package com.craisinlord.controlfreak.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

final class Ui {
    static final int WHITE = 0xFFFFFFFF;
    static final int TEXT = 0xFFE0E0E0;
    static final int ARROW = 0xFFD0D0D0;
    static final int MUTED = 0xFFA8A8A8;
    static final int DIM = 0xFF707070;
    static final int ACCENT = 0xFF8CCFFF;
    static final int RED = 0xFFFF5555;
    static final int YELLOW = 0xFFFFFF55;
    static final int AMBER = 0xFFE0A040;
    static final int GREEN = 0xFF55FF55;

    static final int PANEL = 0x8C000000;
    static final int POPUP = 0xF0101010;
    static final int STICKY = 0xF0141414;
    static final int SHADE = 0x30000000;
    static final int LINE = 0x1AFFFFFF;
    static final int HOVER = 0x14FFFFFF;
    static final int TINT = 0x18FFFFFF;
    static final int SELECTED = 0x20FFFFFF;
    static final int TINT_HOVER = 0x30FFFFFF;
    static final int RAISED = 0x50FFFFFF;
    static final int ACTIVE = 0x408CCFFF;
    static final int TICKED = 0x808CCFFF;

    static final int OUTLINE = 0x40FFFFFF;
    static final int OUTLINE_SOFT = 0x30FFFFFF;
    static final int OUTLINE_POPUP = 0x50FFFFFF;
    static final int OUTLINE_GREY = 0x60FFFFFF;
    static final int OUTLINE_HOVER = 0xA0FFFFFF;
    static final int OUTLINE_BRIGHT = 0xC0FFFFFF;
    static final int OUTLINE_CLASH = 0xC0FF5555;
    static final int OUTLINE_SOFT_CLASH = 0x90E0A040;

    static final int THUMB = 0x90FFFFFF;
    static final int BUTTON = 0x28FFFFFF;
    static final int BUTTON_HOVER = 0x40FFFFFF;
    static final int BUTTON_ON = 0x508CCFFF;

    static final int CAP_FREE = 0x14FFFFFF;
    static final int CAP_CLASH = 0x90C03030;
    static final int CAP_PICKED = 0x608CCFFF;

    static final int ROW = 12;
    static final int LINE_H = 10;
    static final int OVERLAY_Z = 400;

    private Ui() {
    }

    static String trim(Font font, String text, int width) {
        if (width <= 0) {
            return "";
        }
        if (font.width(text) <= width) {
            return text;
        }
        String dots = "…";
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width(dots))) + dots;
    }

    static void border(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static boolean in(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    static void button(GuiGraphics g, Font font, String label, int x, int y, int w, int h, boolean hover, boolean active, boolean on) {
        int fill = BUTTON;
        if (!active) {
            fill = SHADE;
        } else if (on) {
            fill = BUTTON_ON;
        } else if (hover) {
            fill = BUTTON_HOVER;
        }
        g.fill(x, y, x + w, y + h, fill);
        border(g, x, y, w, h, hover && active ? OUTLINE_HOVER : OUTLINE_SOFT);
        String t = trim(font, label, w - 6);
        g.drawString(font, t, x + (w - font.width(t)) / 2, y + (h - 8) / 2, active ? WHITE : DIM);
    }

    static void scaledText(GuiGraphics g, Font font, String text, float x, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    static void overlay(GuiGraphics g, Runnable draw) {
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, OVERLAY_Z);
        draw.run();
        g.pose().popPose();
    }

    static boolean shiftDown() {
        return Screen.hasShiftDown();
    }

    static boolean ctrlDown() {
        return Screen.hasControlDown();
    }
}
