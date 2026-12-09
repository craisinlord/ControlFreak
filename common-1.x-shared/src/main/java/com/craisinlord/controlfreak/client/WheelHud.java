package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Wheels;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class WheelHud {
    static final int BOX = 22;
    static final int DIM_BG = 0x60000000;
    static final int CELL = 0xB0101010;
    static final int CELL_HOVER = 0xD0284860;

    private WheelHud() {
    }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !State.I.loaded) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (WheelRun.open != null) {
            wheel(g, font, w, h);
            return;
        }
        if (mc.options.hideGui) {
            return;
        }
        holdRing(g, w, h);
        primed(g, font, w, h);
        if (WheelRun.flashTicks > 0 && !WheelRun.flash.isEmpty()) {
            int alpha = Mth.clamp(WheelRun.flashTicks * 255 / 10, 20, 255);
            g.drawCenteredString(font, WheelRun.flash, w / 2, h / 2 + 14, (alpha << 24) | 0xFFFFFF);
        }
    }

    private static void holdRing(GuiGraphics g, int w, int h) {
        double progress = State.I.holdRing ? TapHoldRun.ringProgress() : 0;
        int count = (int) Math.ceil(progress * 40);
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i / 40) - Math.PI / 2;
            int x = w / 2 + (int) Math.round(Math.cos(angle) * 10);
            int y = h / 2 + (int) Math.round(Math.sin(angle) * 10);
            g.fill(x - 1, y - 1, x + 2, y + 2, Ui.ACCENT);
        }
    }

    private static void primed(GuiGraphics g, Font font, int w, int h) {
        int y = h - 52;
        for (Map.Entry<Integer, Wheels.Notch> e : WheelRun.primed.entrySet()) {
            Wheels.Wheel wheel = State.I.wheels.find(e.getKey());
            if (wheel == null) {
                continue;
            }
            Wheels.Notch n = e.getValue();
            String key = Keys.label(Keys.current(ControlFreak.WHEEL_FIRE[wheel.slot - 1]));
            String text = I18n.get("control_freak.wheel.hud.primed", WheelRun.label(n, 0), key);
            int tw = font.width(text);
            ItemStack icon = Mc.item(n.icon);
            int iw = icon.isEmpty() ? 0 : 18;
            int x = w - 6 - tw - iw;
            g.fill(x - 3, y - 3, w - 3, y + 15, CELL);
            if (!icon.isEmpty()) {
                g.renderItem(icon, x, y - 1);
            }
            g.drawString(font, text, x + iw, y + 3, Ui.ACCENT);
            y -= 20;
        }
    }

    private static void wheel(GuiGraphics g, Font font, int w, int h) {
        Wheels.Wheel wheel = WheelRun.open;
        List<Wheels.Notch> notches = WheelRun.notches();
        int count = notches.size();
        int cx = w / 2;
        int cy = h / 2;
        int r = Mth.clamp(Math.min(w, h) * 3 / 10, 52, 100);
        g.fill(0, 0, w, h, DIM_BG);
        for (int i = 0; i < count; i++) {
            double a = Wheels.angle(i, count);
            int x = cx + (int) Math.round(Math.sin(a) * r);
            int y = cy - (int) Math.round(Math.cos(a) * r);
            cell(g, font, notches.get(i), i, x, y, i == WheelRun.hovered);
        }
        int textW = Math.max(30, 2 * (r - 34));
        g.drawCenteredString(font, Ui.trim(font, wheel.name, textW), cx, cy - 16, Ui.MUTED);
        int hv = WheelRun.hovered;
        if (hv >= 0 && hv < count) {
            Wheels.Notch n = notches.get(hv);
            g.drawCenteredString(font, Ui.trim(font, WheelRun.label(n, hv), textW), cx, cy - 4, Ui.WHITE);
            String more;
            if (n.binds.size() == 1) {
                Bind b = State.I.bind(n.binds.get(0));
                more = b == null ? n.binds.get(0) : b.name;
            } else {
                more = I18n.get("control_freak.wheel.hud.binds", n.binds.size());
            }
            if (!n.isEmpty() && !more.equals(WheelRun.label(n, hv))) {
                g.drawCenteredString(font, Ui.trim(font, more, textW), cx, cy + 7, Ui.DIM);
            }
        }
        if (wheel.pages.size() > 1) {
            g.drawCenteredString(font, I18n.get("control_freak.wheel.hud.page", WheelRun.page + 1, wheel.pages.size()), cx, cy + 18, Ui.DIM);
        }
        double rad = WheelRun.radius();
        int px = cx + (int) Math.round(WheelRun.cx / rad * (r - BOX));
        int py = cy + (int) Math.round(WheelRun.cy / rad * (r - BOX));
        g.fill(px - 1, py - 1, px + 2, py + 2, Ui.ACCENT);
        String hint = I18n.get(wheel.pick == Wheels.Pick.HOLD ? "control_freak.wheel.hud.hint_hold" : "control_freak.wheel.hud.hint_click");
        if (wheel.pages.size() > 1) {
            hint += I18n.get("control_freak.wheel.hud.hint_pages");
        }
        g.drawCenteredString(font, Ui.trim(font, hint, w - 8), cx, Math.max(2, cy - r - BOX / 2 - 12), Ui.DIM);
    }

    private static void cell(GuiGraphics g, Font font, Wheels.Notch n, int i, int x, int y, boolean hover) {
        int x0 = x - BOX / 2;
        int y0 = y - BOX / 2;
        g.fill(x0, y0, x0 + BOX, y0 + BOX, hover ? CELL_HOVER : CELL);
        Ui.border(g, x0, y0, BOX, BOX, hover ? Ui.ACCENT : n.isEmpty() ? Ui.OUTLINE_SOFT : Ui.OUTLINE_GREY);
        ItemStack icon = Mc.item(n.icon);
        if (!icon.isEmpty()) {
            g.renderItem(icon, x - 8, y - 8);
        } else {
            String mark = n.isEmpty() ? "·" : String.valueOf(i + 1);
            g.drawCenteredString(font, mark, x, y - 4, n.isEmpty() ? Ui.DIM : Ui.WHITE);
        }
        if (!n.isEmpty()) {
            String label = Ui.trim(font, WheelRun.label(n, i), 64);
            g.drawCenteredString(font, label, x, y + BOX / 2 + 2, hover ? Ui.WHITE : Ui.TEXT);
        }
    }
}
