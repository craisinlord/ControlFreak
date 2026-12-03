package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Layout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

final class KeyboardPage implements Page {
    private static final String[] MOD_NAMES = {"control_freak.kb.mod.none", "key.keyboard.left.shift", "key.keyboard.left.control", "key.keyboard.left.alt"};
    private static final int[] MOD_CODES = {Combo.NO_MOD, Combo.SHIFT, Combo.CTRL, Combo.ALT};
    private static final int[][] SWATCHES = {{Ui.CAP_FREE, Ui.OUTLINE}, {Ui.RAISED, Ui.OUTLINE}, {Ui.CAP_CLASH, Ui.OUTLINE}, {Ui.CAP_PICKED, Ui.ACCENT}};
    private static final Map<Integer, String> ARROWS = Map.of(265, "↑", 264, "↓", 263, "←", 262, "→");
    private static final Map<Integer, String> SHORT = Map.of(266, "Pg↑", 267, "Pg↓", 268, "Hm");
    private static final String[] SWATCH_NAMES = {"control_freak.kb.free", "control_freak.kb.used", "control_freak.kb.clash", "control_freak.kb.picked"};

    private final ControlFreakScreen s;
    private final State state = State.I;
    int mod = Combo.NO_MOD;
    Combo picked;
    Combo hoveredCap;
    Bind moving;
    double scroll;

    KeyboardPage(ControlFreakScreen screen) {
        this.s = screen;
    }

    void showKey(Combo key) {
        this.mod = key.isNone() ? Combo.NO_MOD : key.mod();
        this.picked = key.isNone() ? null : key.plain();
    }

    @Override
    public void scroll(double amount) {
        this.scroll = Math.max(0, this.scroll - amount * 24);
    }

    @Override
    public void details(GuiGraphics g, int x, int y, int w, int maxY) {
        y = this.s.para(g, I18n.get("control_freak.kb.help"), x, y, w, Ui.MUTED, maxY) + 6;
        Font font = this.s.font();
        for (int i = 0; i < SWATCHES.length; i++) {
            g.fill(x, y, x + 9, y + 9, SWATCHES[i][0]);
            Ui.border(g, x, y, 9, 9, SWATCHES[i][1]);
            g.drawString(font, I18n.get(SWATCH_NAMES[i]), x + 13, y + 1, Ui.MUTED);
            y += Ui.ROW;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int ax = this.s.mx + 6;
        int ay = this.s.top + 6;
        int aw = this.s.mw - 12;
        boolean pad = aw / 23.0 >= 13;
        boolean nav = pad || aw / 18.5 >= 11;
        double units = pad ? 23 : nav ? 18.5 : 15;
        double u = Math.min(aw / units, 22);
        u = Math.min(u, (this.s.bottom - this.s.top) * 0.62 / 7.8);
        int capH = (int) Math.round(u) - 1;
        this.hoveredCap = null;
        for (Layout.Cap cap : this.s.layout.caps) {
            Layout.Zone zone = cap.zone();
            if (zone == Layout.Zone.MOUSE || (zone == Layout.Zone.NUMPAD && !pad) || (zone == Layout.Zone.NAV && !nav)) {
                continue;
            }
            int x0 = ax + (int) Math.round(cap.x() * u);
            int y0 = ay + (int) Math.round(cap.y() * u);
            int w = (int) Math.round(cap.w() * u) - 1;
            this.drawCap(g, cap.combo(), cap.label(), x0, y0, w, capH, u, mouseX, mouseY);
        }

        int y = ay + (int) Math.round(6.5 * u);
        String mouseLabel = I18n.get("control_freak.kb.mouse");
        g.drawString(font, mouseLabel, ax, y + ((int) u - 8) / 2, Ui.MUTED);
        int x = ax + font.width(mouseLabel) + 6;
        int mouseW = (int) Math.round(1.5 * u) - 1;
        for (Layout.Cap cap : this.s.layout.caps) {
            if (cap.zone() == Layout.Zone.MOUSE) {
                this.drawCap(g, cap.combo(), cap.label(), x, y, mouseW, capH, u, mouseX, mouseY);
                x += mouseW + 1;
            }
        }

        y += (int) Math.round(u) + 4;
        // no modifier row when the loader cant bind combos (fabric)
        String modLabel = I18n.get("control_freak.kb.modifier");
        int mods = Keys.loader.modifiers() ? MOD_CODES.length : 0;
        x = ax;
        if (mods > 0) {
            g.drawString(font, modLabel, ax, y + 2, Ui.MUTED);
            x = ax + font.width(modLabel) + 6;
        }
        for (int i = 0; i < mods; i++) {
            String label = I18n.get(MOD_NAMES[i]);
            if (i > 0) {
                label = label.replace("Left ", "");
            }
            int w = font.width(label) + 10;
            int code = MOD_CODES[i];
            boolean on = code == Combo.NO_MOD ? this.mod == Combo.NO_MOD : (this.mod & code) != 0;
            Ui.button(g, font, label, x, y, w, 12, Ui.in(mouseX, mouseY, x, y, w, 12), true, on);
            // with amecs the three stack, otherwise picking one replaces the other
            this.s.hit("kbmod:" + code, x, y, w, 12, b -> this.mod = code != Combo.NO_MOD && Keys.loader.multiMods() ? this.mod ^ code : code);
            x += w + 2;
        }
        String kind = I18n.get("control_freak.layout." + this.state.layoutKind().name());
        String lay = I18n.get("control_freak.kb.layout", this.state.layoutName.equals("auto") ? I18n.get("control_freak.layout.auto", kind) : kind) + " ▾";
        int layW = font.width(lay) + 10;
        int layX = ax + aw - layW;
        Ui.button(g, font, lay, layX, y, layW, 12, Ui.in(mouseX, mouseY, layX, y, layW, 12), true, false);
        int menuY = y + 13;
        this.s.hit("kblayout", layX, y, layW, 12, b -> this.layoutMenu(layX, menuY));
        y += 16;
        if (!this.s.details) {
            int legendX = Math.max(x + 8, ax);
            if (legendX + 60 < layX) {
                g.fill(legendX, y - 14, legendX + 7, y - 7, Ui.CAP_CLASH);
                g.drawString(font, I18n.get("control_freak.kb.clash"), legendX + 10, y - 14, Ui.MUTED);
            }
        }

        g.fill(this.s.mx + 3, y, this.s.mx + this.s.mw - 3, y + 1, Ui.LINE);
        y += 4;
        if (this.moving != null) {
            g.drawString(font, Ui.trim(font, I18n.get("control_freak.kb.moving", this.moving.name), aw), ax, y, Ui.ACCENT);
            y += 12;
        }
        Combo shown = this.hoveredCap != null ? this.hoveredCap : this.picked;
        if (shown == null) {
            this.s.para(g, I18n.get("control_freak.kb.pick"), ax, y, aw, Ui.DIM, this.s.bottom - 2);
            return;
        }
        this.renderBindsOn(g, shown.withMod(this.mod), ax, y, aw, mouseX, mouseY);
    }

    private void renderBindsOn(GuiGraphics g, Combo key, int ax, int y, int aw, int mouseX, int mouseY) {
        Font font = this.s.font();
        List<Bind> list = this.s.byCombo.getOrDefault(key, List.of());
        String title = I18n.get(list.size() == 1 ? "control_freak.kb.on_one" : "control_freak.kb.on", Keys.label(key), list.size());
        g.drawString(font, Ui.trim(font, title, aw), ax, y, Ui.WHITE);
        y += 12;
        if (this.moving == null && !list.isEmpty()) {
            g.drawString(font, Ui.trim(font, I18n.get("control_freak.kb.edit_hint"), aw), ax, y, Ui.DIM);
            y += 12;
        }
        int listTop = y;
        int listBottom = this.s.bottom - 2;
        int max = Math.max(0, list.size() * Ui.ROW - (this.s.bottom - 4 - listTop));
        this.scroll = Mth.clamp(this.scroll, 0, max);
        g.enableScissor(this.s.mx, listTop, this.s.mx + this.s.mw, listBottom);
        y -= (int) this.scroll;
        for (Bind b : list) {
            boolean hover = Ui.in(mouseX, mouseY, ax, y, aw, Ui.ROW) && mouseY >= listTop;
            if (b == this.moving) {
                g.fill(ax - 2, y - 1, ax + aw, y + 11, Ui.ACTIVE);
            } else if (hover) {
                g.fill(ax - 2, y - 1, ax + aw, y + 11, Ui.HOVER);
            }
            int modW = Math.min(font.width(b.modName), aw / 3);
            int nameColor = this.s.clashes.containsKey(b) ? Ui.RED : Ui.WHITE;
            g.drawString(font, Ui.trim(font, b.name, aw - modW - 8), ax + 2, y + 1, nameColor);
            g.drawString(font, Ui.trim(font, b.modName, modW), ax + aw - modW - 2, y + 1, Ui.DIM);
            this.s.hitClipped("kbbind:" + b.id, ax, y, aw, Ui.ROW, listTop, listBottom, k -> {
                if (k == 1) {
                    this.s.listPage.bindMenu(b, mouseX, mouseY);
                } else {
                    this.moving = this.moving == b ? null : b;
                }
            });
            y += Ui.ROW;
        }
        g.disableScissor();
    }

    private void drawCap(GuiGraphics g, Combo plain, String fallback, int x0, int y0, int w, int h, double u, int mouseX, int mouseY) {
        Font font = this.s.font();
        Combo combo = plain.withMod(this.mod);
        List<Bind> list = this.s.byCombo.get(combo);
        boolean clash = false;
        if (list != null) {
            for (Bind b : list) {
                if (this.s.clashes.containsKey(b)) {
                    clash = true;
                    break;
                }
            }
        }
        boolean hover = Ui.in(mouseX, mouseY, x0, y0, w, h);
        if (hover) {
            this.hoveredCap = plain;
        }
        boolean isPicked = plain.equals(this.picked);
        int fill = Ui.CAP_FREE;
        if (isPicked) {
            fill = Ui.CAP_PICKED;
        } else if (clash) {
            fill = Ui.CAP_CLASH;
        } else if (list != null) {
            fill = Ui.RAISED;
        }
        int outline = Ui.OUTLINE;
        if (isPicked) {
            outline = Ui.ACCENT;
        } else if (hover) {
            outline = Ui.OUTLINE_BRIGHT;
        }
        g.fill(x0, y0, x0 + w, y0 + h, fill);
        Ui.border(g, x0, y0, w, h, outline);

        // typing keys print what the chosen layout says, the rest use the game's name
        String label = plain.type() != Combo.KEY || printed(plain.code()) ? fallback : Keys.keyOnly(plain);
        String glyph = plain.type() == Combo.KEY ? ARROWS.get(plain.code()) : null;
        if (glyph != null) {
            label = glyph;
        } else if (label.length() > 1 && font.width(label) > w - 2) {
            label = fallback;
            if (font.width(label) * 0.5f > w - 1 && SHORT.containsKey(plain.code())) {
                label = SHORT.get(plain.code());
            }
        }
        int textW = font.width(label);
        float scale = textW <= w - 2 ? 1f : Math.max(0.5f, (w - 2f) / textW);
        if (textW * scale > w - 1) {
            label = label.substring(0, 1);
            textW = font.width(label);
            scale = 1f;
        }
        float tx = x0 + (w - textW * scale) / 2f + 0.5f;
        if (list != null && list.size() > 1 && u >= 12) {
            // keep the letter clear of the small count in the corner
            float countW = font.width(String.valueOf(list.size())) * 0.5f + 1.5f;
            tx = Math.max(x0 + 1.5f, Math.min(tx, x0 + w - countW - textW * scale - 0.5f));
        }
        float ty = y0 + (h - 8 * scale) / 2f + 0.5f;
        Ui.scaledText(g, font, label, tx, ty, scale, list != null ? Ui.WHITE : Ui.DIM);
        if (list != null && list.size() > 1 && u >= 12) {
            String n = String.valueOf(list.size());
            Ui.scaledText(g, font, n, x0 + w - 1 - font.width(n) * 0.5f, y0 + 1, 0.5f, Ui.YELLOW);
        }

        if (plain.isNone()) {
            return;
        }
        this.s.hit("cap:" + plain.save(), x0, y0, w, h, k -> {
            if (k == 1) {
                this.picked = null;
                this.moving = null;
            } else if (this.moving != null) {
                this.moveTo(plain, combo);
            } else {
                this.picked = plain.equals(this.picked) ? null : plain;
                this.scroll = 0;
            }
        });
    }

    private static boolean printed(int code) {
        return code >= 39 && code <= 96 || code == 161 || code == 162;
    }

    private void layoutMenu(int x, int y) {
        List<Popup.Entry> entries = new ArrayList<>();
        String auto = I18n.get("control_freak.layout.auto", I18n.get("control_freak.layout." + State.detectLayout().name()));
        entries.add(Popup.Entry.of(auto, () -> this.setLayout("auto")));
        for (Layout.Kind k : Layout.Kind.values()) {
            entries.add(Popup.Entry.of(I18n.get("control_freak.layout." + k.name()), () -> this.setLayout(k.name())));
        }
        boolean pad = this.state.numpad;
        entries.add(Popup.Entry.of(I18n.get(pad ? "control_freak.layout.numpad_off" : "control_freak.layout.numpad_on"), () -> {
            this.state.setNumpad(!pad);
            this.s.layout = this.state.layout();
            this.s.smartPage.plan = null;
        }));
        this.s.popup(I18n.get("control_freak.kb.layout.title"), entries, x, y);
    }

    void setLayout(String name) {
        this.state.setLayout(name);
        this.s.layout = this.state.layout();
        this.s.smartPage.plan = null;
    }

    private void moveTo(Combo plain, Combo combo) {
        Bind b = this.moving;
        this.moving = null;
        this.state.setKey(b.id, combo);
        this.s.status = I18n.get("control_freak.status.moved", b.name, Keys.label(combo));
        this.picked = plain;
        this.s.rebuild();
    }
}
