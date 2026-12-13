package com.craisinlord.controlfreak.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class Popup {
    record Entry(String label, Runnable run, boolean enabled, int color) {
        static Entry of(String label, Runnable run) {
            return new Entry(label, run, true, Ui.WHITE);
        }
    }

    static final int ROW = 12;
    final String title;
    final List<Entry> entries;
    List<FormattedCharSequence> body = List.of();
    int x;
    int y;
    int w;
    int h;

    Popup(Font font, String title, List<Entry> entries, int ax, int ay, int screenW, int screenH) {
        this.title = title;
        this.entries = new ArrayList<>(entries);
        int width = title == null ? 0 : font.width(title);
        for (Entry e : entries) {
            width = Math.max(width, font.width(e.label));
        }
        this.w = Math.min(width + 12, screenW - 8);
        this.h = entries.size() * ROW + this.titleH() + 4;
        this.x = Math.max(4, Math.min(ax, screenW - this.w - 4));
        this.y = Math.max(4, Math.min(ay, screenH - this.h - 4));
    }

    static Popup centered(Font font, String title, List<Entry> entries, int screenW, int screenH) {
        Popup p = new Popup(font, title, entries, 0, 0, screenW, screenH);
        p.x = (screenW - p.w) / 2;
        p.y = (screenH - p.h) / 2;
        return p;
    }

    static Popup help(Font font, String title, String text, String done, int screenW, int screenH) {
        Popup popup = centered(font, title, List.of(Entry.of(done, () -> {})), screenW, screenH);
        popup.w = Math.min(288, screenW - 8);
        popup.body = font.split(Component.literal(text), Math.max(1, popup.w - 12));
        popup.h += popup.bodyHeight();
        popup.x = (screenW - popup.w) / 2;
        popup.y = Math.max(4, (screenH - popup.h) / 2);
        return popup;
    }

    private int bodyHeight() {
        return this.body.isEmpty() ? 0 : this.body.size() * 10 + 4;
    }

    private int titleH() {
        return this.title == null ? 0 : ROW + 2;
    }

    void render(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        g.fill(this.x, this.y, this.x + this.w, this.y + this.h, Ui.POPUP);
        Ui.border(g, this.x, this.y, this.w, this.h, Ui.OUTLINE_POPUP);
        int ty = this.y + 3;
        if (this.title != null) {
            g.text(font, Ui.trim(font, this.title, this.w - 12), this.x + 6, ty + 2, Ui.MUTED);
            ty += this.titleH();
            g.fill(this.x + 1, ty - 2, this.x + this.w - 1, ty - 1, Ui.LINE);
        }
        for (FormattedCharSequence line : this.body) {
            g.text(font, line, this.x + 6, ty + 2, Ui.WHITE);
            ty += 10;
        }
        if (!this.body.isEmpty()) ty += 4;
        for (Entry e : this.entries) {
            if (e.enabled && Ui.in(mouseX, mouseY, this.x, ty, this.w, ROW)) {
                g.fill(this.x + 1, ty, this.x + this.w - 1, ty + ROW, Ui.TINT_HOVER);
            }
            g.text(font, Ui.trim(font, e.label, this.w - 12), this.x + 6, ty + 2, e.enabled ? e.color : Ui.DIM);
            ty += ROW;
        }
    }

    Entry at(double mouseX, double mouseY) {
        int ty = this.y + 3 + this.titleH() + this.bodyHeight();
        for (Entry e : this.entries) {
            if (Ui.in(mouseX, mouseY, this.x, ty, this.w, ROW)) {
                return e.enabled ? e : null;
            }
            ty += ROW;
        }
        return null;
    }

    int entryY(int index) {
        return this.y + 3 + this.titleH() + this.bodyHeight() + index * ROW + ROW / 2;
    }
}
