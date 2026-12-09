package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Query;
import com.craisinlord.controlfreak.core.Wheels;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

final class WheelsPage implements Page {
    enum Typing { NONE, WHEEL, NOTCH, SEARCH }

    private static final int BTN = 16;
    private static final int CELL = 22;
    private static final int ROW = 12;
    private static final int COMPACT_H = 230;

    private final ControlFreakScreen s;
    private final State state = State.I;
    int slot = -1;
    int page;
    int notch = -1;
    boolean picking;
    Typing typing = Typing.NONE;
    private Query filter = Query.parse("");
    private double pickScroll;
    private final List<Bind> pickRows = new ArrayList<>();
    private boolean pickingIcon;
    private String iconFilter = "";
    private List<String> iconIds = List.of();

    WheelsPage(ControlFreakScreen screen) {
        this.s = screen;
    }

    private static final class Flow {
        final int left;
        final int right;
        int x;
        int y;

        Flow(int left, int right, int y) {
            this.left = left;
            this.right = right;
            this.x = left;
            this.y = y;
        }

        int place(int w) {
            if (this.x > this.left && this.x + w > this.right) {
                this.x = this.left;
                this.y += BTN + 3;
            }
            int at = this.x;
            this.x += w + 3;
            return at;
        }

        int end() {
            return this.y + BTN + 4;
        }

        void newLine() {
            if (this.x > this.left) {
                this.x = this.left;
                this.y += BTN + 3;
            }
        }
    }

    Wheels.Wheel wheel() {
        Wheels.Wheel w = this.state.wheels.find(this.slot);
        if (w == null && !this.state.wheels.list.isEmpty()) {
            w = this.state.wheels.list.get(0);
            this.slot = w.slot;
            this.page = 0;
            this.notch = -1;
        }
        if (w != null) {
            this.page = Mth.clamp(this.page, 0, w.pages.size() - 1);
            if (this.notch >= w.page(this.page).size()) {
                this.notch = -1;
            }
        }
        return w;
    }

    Wheels.Notch notch(Wheels.Wheel w) {
        return w == null || this.notch < 0 ? null : w.page(this.page).get(this.notch);
    }

    @Override
    public void opened() {
        this.stopTyping();
        this.picking = false;
        this.pickingIcon = false;
    }

    @Override
    public void scroll(double amount) {
        if (this.picking) {
            this.pickScroll = Math.max(0, this.pickScroll - amount * ROW * 3);
        }
    }

    @Override
    public void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY) {
        if (this.picking) {
            this.s.para(g, I18n.get("control_freak.wheels.pick_help"), x, y, w, Ui.MUTED, maxY);
            return;
        }
        this.editor(g, x, y, w, maxY, this.mouseX, this.mouseY);
    }

    private int mouseX;
    private int mouseY;

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (this.typing == Typing.NONE) {
            this.s.wheelBox.visible = false;
        }
        Wheels.Wheel w = this.wheel();
        if (this.pickingIcon && this.notch(w) != null) {
            this.renderIconPicker(g, w, mouseX, mouseY);
            return;
        }
        if (this.picking && this.notch(w) != null) {
            this.renderPicker(g, w, mouseX, mouseY);
            return;
        }
        this.picking = false;
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int right = this.s.mx + this.s.mw - 6;
        int y = this.s.top + 5;
        boolean compact = this.s.bottom - this.s.top < COMPACT_H;
        Flow f = new Flow(x, right, y);
        for (Wheels.Wheel each : this.state.wheels.list) {
            String label = each.name;
            int bw = Math.min(font.width(label) + 12, 120);
            int bx = f.place(bw);
            this.chip(g, "wheel:" + each.slot, label, bx, f.y, bw, mouseX, mouseY, each == w, true, () -> this.pickWheel(each.slot));
        }
        this.button(g, f, "wheel:new", I18n.get("control_freak.wheels.new"), mouseX, mouseY, this.state.wheels.freeSlot() > 0, this::create);
        if (w != null && compact) {
            String ml = I18n.get("control_freak.wheels.menu");
            int mw = font.width(ml) + 12;
            int mx = f.place(mw);
            int my = f.y + BTN;
            this.chip(g, "wheels:menu", ml, mx, f.y, mw, mouseX, mouseY, false, true, () -> this.menu(w, mx, my));
        }
        y = f.end();
        if (w == null) {
            this.s.para(g, I18n.get("control_freak.wheels.empty"), x, y + 2, right - x, Ui.MUTED, this.s.bottom);
            return;
        }
        if (this.typing == Typing.WHEEL) {
            y = this.nameRow(g, I18n.get("control_freak.wheels.name"), x, right, y, mouseX, mouseY);
        }
        if (!compact) {
            y = this.renderSettings(g, w, x, right, y, mouseX, mouseY);
        }
        g.fill(this.s.mx + 3, y, this.s.mx + this.s.mw - 3, y + 1, Ui.LINE);
        y += 4;
        int bottom = this.s.bottom - 4;
        if (this.s.details) {
            this.renderPreview(g, w, x, y, right - x, bottom - y, compact, mouseX, mouseY);
        } else {
            int half = (right - x) * 9 / 20;
            this.renderPreview(g, w, x, y, half - 4, bottom - y, compact, mouseX, mouseY);
            g.fill(x + half, y, x + half + 1, bottom, Ui.LINE);
            this.editor(g, x + half + 5, y, right - x - half - 5, bottom, mouseX, mouseY);
        }
    }

    private int renderSettings(GuiGraphicsExtractor g, Wheels.Wheel w, int x, int right, int y, int mouseX, int mouseY) {
        Flow f = new Flow(x, right, y);
        if (this.typing != Typing.WHEEL) {
            this.button(g, f, "wheels:rename", I18n.get("control_freak.wheels.rename"), mouseX, mouseY, true, () -> this.rename(w));
            this.button(g, f, "wheels:copy", I18n.get("control_freak.wheels.copy"), mouseX, mouseY, this.state.wheels.freeSlot() > 0, () -> this.copy(w));
            this.button(g, f, "wheels:delete", I18n.get("control_freak.wheels.delete"), mouseX, mouseY, true, () -> this.delete(w));
            f.newLine();
        }
        this.keyButton(g, f, "wheels:openkey", "control_freak.wheels.open_key", Wheels.openId(w.slot), mouseX, mouseY);
        this.button(g, f, "wheels:pick", this.pickLabel(w), mouseX, mouseY, true, () -> this.togglePick(w));
        this.button(g, f, "wheels:fire", this.fireLabel(w), mouseX, mouseY, true, () -> this.toggleFire(w));
        if (w.fire == Wheels.Fire.PRIME) {
            this.keyButton(g, f, "wheels:firekey", "control_freak.wheels.fire_key", Wheels.fireId(w.slot), mouseX, mouseY);
        }
        return f.end();
    }

    private String pickLabel(Wheels.Wheel w) {
        return I18n.get(w.pick == Wheels.Pick.HOLD ? "control_freak.wheels.pick.hold" : "control_freak.wheels.pick.click");
    }

    private String fireLabel(Wheels.Wheel w) {
        return I18n.get(w.fire == Wheels.Fire.NOW ? "control_freak.wheels.fire.now" : "control_freak.wheels.fire.prime");
    }

    private String keyLabel(String key, String bindId) {
        Bind b = this.state.bind(bindId);
        boolean listening = b != null && this.s.listening == b;
        return I18n.get(key, listening ? I18n.get("control_freak.profiles.press") : b == null ? "?" : Keys.label(b.current));
    }

    private void menu(Wheels.Wheel w, int x, int y) {
        List<Popup.Entry> e = new ArrayList<>();
        e.add(Popup.Entry.of(I18n.get("control_freak.wheels.rename"), () -> this.rename(w)));
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.copy"), () -> this.copy(w), this.state.wheels.freeSlot() > 0, Ui.WHITE));
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.delete"), () -> this.delete(w), true, Ui.RED));
        e.add(Popup.Entry.of(this.keyLabel("control_freak.wheels.open_key", Wheels.openId(w.slot)), () -> this.capture(Wheels.openId(w.slot))));
        e.add(Popup.Entry.of(this.pickLabel(w), () -> this.togglePick(w)));
        e.add(Popup.Entry.of(this.fireLabel(w), () -> this.toggleFire(w)));
        if (w.fire == Wheels.Fire.PRIME) {
            e.add(Popup.Entry.of(this.keyLabel("control_freak.wheels.fire_key", Wheels.fireId(w.slot)), () -> this.capture(Wheels.fireId(w.slot))));
        }
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.add_page"), () -> this.addPage(w), w.pages.size() < Wheels.PAGES, Ui.WHITE));
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.remove_page"), () -> this.removePage(w), w.pages.size() > 1, Ui.WHITE));
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.add_notch"), () -> this.addNotch(w), w.page(this.page).size() < Wheels.NOTCHES, Ui.WHITE));
        e.add(new Popup.Entry(I18n.get("control_freak.wheels.remove_notch"), () -> this.removeNotch(w), w.page(this.page).size() > 1, Ui.WHITE));
        this.s.popup(w.name, e, x, y);
    }

    private void keyButton(GuiGraphicsExtractor g, Flow f, String id, String key, String bindId, int mouseX, int mouseY) {
        Bind b = this.state.bind(bindId);
        boolean listening = b != null && this.s.listening == b;
        String label = this.keyLabel(key, bindId);
        Font font = this.s.font();
        int bw = Math.min(font.width(label) + 12, f.right - f.left);
        int bx = f.place(bw);
        Ui.button(g, font, label, bx, f.y, bw, BTN, Ui.in(mouseX, mouseY, bx, f.y, bw, BTN), b != null, listening);
        if (b != null && this.s.clashes.containsKey(b)) {
            Ui.border(g, bx, f.y, bw, BTN, Ui.OUTLINE_CLASH);
        }
        if (b != null) {
            this.s.hit(id, bx, f.y, bw, BTN, btn -> {
                if (btn == 0) {
                    this.capture(bindId);
                } else if (btn == 1) {
                    this.state.setKey(b.id, Combo.NONE);
                    this.s.rebuild();
                }
            });
        }
    }

    private void capture(String bindId) {
        Bind b = this.state.bind(bindId);
        if (b != null) {
            this.stopTyping();
            this.s.startCapture(b, null, false);
        }
    }

    private void rename(Wheels.Wheel w) {
        this.startTyping(Typing.WHEEL, w.name);
    }

    private void copy(Wheels.Wheel w) {
        Wheels.Wheel c = this.state.copyWheel(w);
        if (c != null) {
            this.pickWheel(c.slot);
            this.s.rebuild();
        }
    }

    private void delete(Wheels.Wheel w) {
        this.s.confirm(I18n.get("control_freak.wheels.confirm_delete", w.name), () -> {
            this.state.deleteWheel(w.slot);
            this.slot = -1;
            this.notch = -1;
            this.s.rebuild();
        });
    }

    private void togglePick(Wheels.Wheel w) {
        w.pick = w.pick == Wheels.Pick.HOLD ? Wheels.Pick.CLICK : Wheels.Pick.HOLD;
        this.state.save();
    }

    private void toggleFire(Wheels.Wheel w) {
        this.state.setWheelFire(w, w.fire == Wheels.Fire.NOW ? Wheels.Fire.PRIME : Wheels.Fire.NOW);
        this.s.rebuild();
    }

    private void addPage(Wheels.Wheel w) {
        if (w.addPage()) {
            this.page = w.pages.size() - 1;
            this.notch = -1;
            this.state.save();
        }
    }

    private void removePage(Wheels.Wheel w) {
        this.s.confirm(I18n.get("control_freak.wheels.confirm_page", this.page + 1), () -> {
            w.removePage(this.page);
            this.notch = -1;
            this.state.save();
        });
    }

    private void addNotch(Wheels.Wheel w) {
        if (w.addNotch(this.page)) {
            this.notch = w.page(this.page).size() - 1;
            this.state.save();
        }
    }

    private void removeNotch(Wheels.Wheel w) {
        int at = this.notch >= 0 ? this.notch : w.page(this.page).size() - 1;
        if (w.removeNotch(this.page, at)) {
            this.notch = -1;
            this.state.save();
        }
    }

    private int rows(int width, String... labels) {
        Flow f = new Flow(0, width, 0);
        for (String l : labels) {
            f.place(this.s.font().width(l) + 12);
        }
        return f.end();
    }

    private void renderPreview(GuiGraphicsExtractor g, Wheels.Wheel w, int x, int y, int width, int height, boolean compact, int mouseX, int mouseY) {
        Font font = this.s.font();
        List<Wheels.Notch> notches = w.page(this.page);
        int count = notches.size();
        String pageLabel = I18n.get("control_freak.wheels.page", this.page + 1, w.pages.size());
        String[] tools = compact ? new String[] {"◀", pageLabel, "▶"}
                : new String[] {"◀", pageLabel, "▶", I18n.get("control_freak.wheels.add_page"), I18n.get("control_freak.wheels.remove_page"),
                        I18n.get("control_freak.wheels.add_notch"), I18n.get("control_freak.wheels.remove_notch")};
        int controlsH = this.rows(width, tools);
        int areaH = Math.max(30, height - controlsH);
        int cx = x + width / 2;
        int cy = y + areaH / 2;
        int fit = Math.min(width, areaH) / 2;
        int cell = fit < 60 ? 18 : CELL;
        int r = Math.max(14, fit - cell / 2 - 2);
        for (int i = 0; i < count; i++) {
            double a = Wheels.angle(i, count);
            int nx = cx + (int) Math.round(Math.sin(a) * r);
            int ny = cy - (int) Math.round(Math.cos(a) * r);
            Wheels.Notch n = notches.get(i);
            boolean picked = i == this.notch;
            int x0 = nx - cell / 2;
            int y0 = ny - cell / 2;
            boolean hover = Ui.in(mouseX, mouseY, x0, y0, cell, cell);
            g.fill(x0, y0, x0 + cell, y0 + cell, picked ? Ui.ACTIVE : hover ? Ui.TINT_HOVER : Ui.TINT);
            Ui.border(g, x0, y0, cell, cell, picked ? Ui.ACCENT : hover ? Ui.OUTLINE_HOVER : n.isEmpty() ? Ui.OUTLINE_SOFT : Ui.OUTLINE_GREY);
            ItemStack icon = Mc.item(n.icon);
            if (!icon.isEmpty()) {
                g.item(icon, nx - 8, ny - 8);
            } else {
                g.centeredText(font, n.isEmpty() ? "·" : String.valueOf(i + 1), nx, ny - 4, n.isEmpty() ? Ui.DIM : Ui.WHITE);
            }
            if (hover) {
                this.hoverText = n.isEmpty() ? I18n.get("control_freak.wheels.empty_notch") : WheelRun.label(n, i);
            }
            int at = i;
            this.s.hit("wnotch:" + i, x0, y0, cell, cell, b -> this.pickNotch(at));
        }
        int inner = 2 * (r - cell / 2) - 4;
        if (inner >= 24) {
            String mid = this.hoverText != null ? this.hoverText : I18n.get("control_freak.wheels.notches", count);
            g.centeredText(font, Ui.trim(font, mid, inner), cx, cy - 4, this.hoverText != null ? Ui.WHITE : Ui.DIM);
        }
        this.hoverText = null;
        Flow f = new Flow(x, x + width, y + areaH + 2);
        this.button(g, f, "wpage:prev", "◀", mouseX, mouseY, w.pages.size() > 1, () -> this.turn(w, -1));
        int px = f.place(font.width(pageLabel) + 12);
        g.centeredText(font, pageLabel, px + (font.width(pageLabel) + 12) / 2, f.y + 4, Ui.TEXT);
        this.button(g, f, "wpage:next", "▶", mouseX, mouseY, w.pages.size() > 1, () -> this.turn(w, 1));
        if (!compact) {
            this.button(g, f, "wpage:add", tools[3], mouseX, mouseY, w.pages.size() < Wheels.PAGES, () -> this.addPage(w));
            this.button(g, f, "wpage:remove", tools[4], mouseX, mouseY, w.pages.size() > 1, () -> this.removePage(w));
            this.button(g, f, "wnotch:add", tools[5], mouseX, mouseY, count < Wheels.NOTCHES, () -> this.addNotch(w));
            this.button(g, f, "wnotch:remove", tools[6], mouseX, mouseY, count > 1, () -> this.removeNotch(w));
        }
    }

    private String hoverText;

    private void editor(GuiGraphicsExtractor g, int x, int y, int w, int maxY, int mouseX, int mouseY) {
        Font font = this.s.font();
        Wheels.Wheel wheel = this.wheel();
        Wheels.Notch n = this.notch(wheel);
        if (wheel == null) {
            this.s.para(g, I18n.get("control_freak.wheels.details"), x, y, w, Ui.MUTED, maxY);
            return;
        }
        if (n == null) {
            y = this.s.para(g, I18n.get("control_freak.wheels.pick_notch"), x, y, w, Ui.TEXT, maxY) + 6;
            this.s.para(g, I18n.get("control_freak.wheels.details"), x, y, w, Ui.MUTED, maxY);
            return;
        }
        g.text(font, I18n.get("control_freak.wheels.notch", this.notch + 1), x, y, Ui.WHITE);
        y += 12;
        if (this.typing == Typing.NOTCH) {
            y = this.nameRow(g, I18n.get("control_freak.wheels.name"), x, x + w, y, mouseX, mouseY);
        } else {
            String name = n.name.isBlank() ? I18n.get("control_freak.wheels.no_name") : n.name;
            g.text(font, Ui.trim(font, name, w), x, y, n.name.isBlank() ? Ui.DIM : Ui.TEXT);
            y += 11;
            Flow f = new Flow(x, x + w, y);
            this.button(g, f, "wn:rename", I18n.get("control_freak.wheels.rename"), mouseX, mouseY, true, () -> this.startTyping(Typing.NOTCH, n.name));
            this.button(g, f, "wn:left", "◀", mouseX, mouseY, true, () -> this.move(wheel, -1));
            this.button(g, f, "wn:right", "▶", mouseX, mouseY, true, () -> this.move(wheel, 1));
            y = f.end();
        }
        ItemStack icon = Mc.item(n.icon);
        Flow f = new Flow(x, x + w, y);
        int ix = f.place(18);
        g.fill(ix, f.y, ix + 16, f.y + 16, Ui.SHADE);
        if (!icon.isEmpty()) {
            g.item(icon, ix, f.y);
        }
        this.button(g, f, "wn:icon", I18n.get("control_freak.wheels.icon_held"), mouseX, mouseY, true, this::openIconPicker);
        this.button(g, f, "wn:noicon", I18n.get("control_freak.wheels.icon_clear"), mouseX, mouseY, !n.icon.isEmpty(), () -> {
            n.icon = "";
            this.state.save();
        });
        y = f.end() + 2;
        g.text(font, I18n.get("control_freak.wheels.binds", n.binds.size()), x, y + 4, Ui.MUTED);
        String add = I18n.get("control_freak.wheels.add_bind");
        int aw = font.width(add) + 12;
        this.chip(g, "wn:add", add, x + w - aw, y, aw, mouseX, mouseY, false, true, this::openPicker);
        y += BTN + 3;
        if (n.binds.isEmpty()) {
            this.s.para(g, I18n.get("control_freak.wheels.no_binds"), x, y, w, Ui.DIM, maxY);
            return;
        }
        for (String id : new ArrayList<>(n.binds)) {
            if (y + ROW > maxY) {
                break;
            }
            Bind b = this.state.bind(id);
            boolean hover = Ui.in(mouseX, mouseY, x, y, w, ROW);
            if (hover) {
                g.fill(x - 2, y, x + w, y + ROW, Ui.HOVER);
            }
            String name = b == null ? I18n.get("control_freak.wheels.missing", id) : b.name;
            g.text(font, Ui.trim(font, name, w - 14), x, y + 2, b == null ? Ui.RED : Ui.TEXT);
            g.text(font, "×", x + w - 8, y + 2, hover ? Ui.RED : Ui.DIM);
            this.s.hit("wn:del:" + id, x + w - 12, y, 12, ROW, btn -> {
                n.binds.remove(id);
                this.state.save();
            });
            y += ROW;
        }
    }

    private void renderPicker(GuiGraphicsExtractor g, Wheels.Wheel w, int mouseX, int mouseY) {
        Font font = this.s.font();
        Wheels.Notch n = this.notch(w);
        int x = this.s.mx + 6;
        int right = this.s.mx + this.s.mw - 6;
        int y = this.s.top + 6;
        g.text(font, Ui.trim(font, I18n.get("control_freak.wheels.pick_title", WheelRun.label(n, this.notch)), right - x), x, y, Ui.WHITE);
        y += 13;
        String done = I18n.get("gui.done");
        int dw = font.width(done) + 12;
        EditBox box = this.s.wheelBox;
        box.setPosition(x, y);
        box.setWidth(right - x - dw - 4);
        box.visible = true;
        this.chip(g, "wpick:done", done, right - dw, y - 1, dw, mouseX, mouseY, false, true, this::closePicker);
        y += 18;
        int top = y;
        int bottom = this.s.bottom - 2;
        this.pickRows.clear();
        for (Bind b : this.state.binds()) {
            if (Wheels.slotOf(b.id) < 0 && this.filter.matches(b, this.state.catLabel(b.category))) {
                this.pickRows.add(b);
            }
        }
        int max = Math.max(0, this.pickRows.size() * ROW - (bottom - top));
        this.pickScroll = Mth.clamp(this.pickScroll, 0, max);
        g.enableScissor(this.s.mx, top, this.s.mx + this.s.mw, bottom);
        int ry = top - (int) this.pickScroll;
        for (Bind b : this.pickRows) {
            if (ry + ROW >= top && ry < bottom) {
                boolean on = n.binds.contains(b.id);
                boolean hover = Ui.in(mouseX, mouseY, x, ry, right - x, ROW) && mouseY >= top && mouseY < bottom;
                if (on) {
                    g.fill(x - 2, ry, right, ry + ROW, Ui.SELECTED);
                } else if (hover) {
                    g.fill(x - 2, ry, right, ry + ROW, Ui.HOVER);
                }
                g.text(font, on ? "✔" : "+", x, ry + 2, on ? Ui.GREEN : Ui.DIM);
                String side = b.modName + (b.current.isNone() ? "" : " · " + b.keyLabel);
                int sideW = Math.min(font.width(side), (right - x) / 2);
                g.text(font, Ui.trim(font, b.name, right - x - sideW - 22), x + 12, ry + 2, on ? Ui.WHITE : Ui.TEXT);
                g.text(font, Ui.trim(font, side, sideW), right - sideW, ry + 2, Ui.DIM);
                this.s.hitClipped("wpick:" + b.id, x - 2, ry, right - x + 2, ROW, top, bottom, btn -> this.toggle(n, b.id));
            }
            ry += ROW;
        }
        g.disableScissor();
        if (this.pickRows.isEmpty()) {
            g.text(font, I18n.get("control_freak.wheels.pick_none"), x, top + 2, Ui.DIM);
        }
    }

    private void renderIconPicker(GuiGraphicsExtractor g, Wheels.Wheel w, int mouseX, int mouseY) {
        Font font = this.s.font();
        Wheels.Notch n = this.notch(w);
        int x = this.s.mx + 6;
        int right = this.s.mx + this.s.mw - 6;
        int y = this.s.top + 6;
        g.text(font, I18n.get("control_freak.wheels.icon_title"), x, y, Ui.WHITE);
        y += 13;
        String done = I18n.get("gui.done");
        int dw = font.width(done) + 12;
        EditBox box = this.s.wheelBox;
        box.setPosition(x, y);
        box.setWidth(right - x - dw - 4);
        box.visible = true;
        this.chip(g, "wicon:done", done, right - dw, y - 1, dw, mouseX, mouseY, false, true, this::closePicker);
        y += 18;
        int top = y;
        int bottom = this.s.bottom - 2;
        List<String> rows = this.iconIds.stream().filter(id -> id.contains(this.iconFilter)).toList();
        int rowHeight = 20;
        int max = Math.max(0, rows.size() * rowHeight - (bottom - top));
        this.pickScroll = Mth.clamp(this.pickScroll, 0, max);
        g.enableScissor(this.s.mx, top, this.s.mx + this.s.mw, bottom);
        int ry = top - (int) this.pickScroll;
        for (String id : rows) {
            if (ry + rowHeight >= top && ry < bottom) {
                boolean on = id.equals(n.icon);
                boolean hover = Ui.in(mouseX, mouseY, x, ry, right - x, rowHeight) && mouseY >= top && mouseY < bottom;
                if (on) {
                    g.fill(x - 2, ry, right, ry + rowHeight, Ui.SELECTED);
                } else if (hover) {
                    g.fill(x - 2, ry, right, ry + rowHeight, Ui.HOVER);
                }
                ItemStack stack = Mc.item(id);
                g.item(stack, x, ry + 2);
                String name = stack.getHoverName().getString();
                g.text(font, Ui.trim(font, name + " · " + id, right - x - 28), x + 20, ry + 6, on ? Ui.WHITE : Ui.TEXT);
                this.s.hitClipped("wicon:" + id, x - 2, ry, right - x + 2, rowHeight, top, bottom, btn -> this.selectIcon(n, id));
            }
            ry += rowHeight;
        }
        g.disableScissor();
        if (rows.isEmpty()) {
            g.text(font, I18n.get("control_freak.wheels.icon_none"), x, top + 2, Ui.DIM);
        }
    }

    private void selectIcon(Wheels.Notch notch, String id) {
        notch.icon = id;
        this.state.save();
        this.closePicker();
    }

    private void toggle(Wheels.Notch n, String id) {
        if (!n.binds.remove(id)) {
            n.binds.add(id);
        }
        this.state.save();
    }

    private int nameRow(GuiGraphicsExtractor g, String label, int x, int right, int y, int mouseX, int mouseY) {
        Font font = this.s.font();
        g.text(font, label, x, y + 4, Ui.MUTED);
        int nx = x + font.width(label) + 6;
        String save = I18n.get("control_freak.profiles.save");
        int sw = font.width(save) + 12;
        int nw = Math.max(40, Math.min(140, right - nx - sw - 4));
        EditBox box = this.s.wheelBox;
        box.setPosition(nx, y + 1);
        box.setWidth(nw);
        box.visible = true;
        this.chip(g, "wheels:save", save, nx + nw + 4, y, sw, mouseX, mouseY, false, true, this::finishTyping);
        return y + BTN + 4;
    }

    private int button(GuiGraphicsExtractor g, Flow f, String id, String label, int mouseX, int mouseY, boolean active, Runnable run) {
        int bw = Math.min(this.s.font().width(label) + 12, f.right - f.left);
        int bx = f.place(bw);
        this.chip(g, id, label, bx, f.y, bw, mouseX, mouseY, false, active, run);
        return bx;
    }

    private void chip(GuiGraphicsExtractor g, String id, String label, int x, int y, int w, int mouseX, int mouseY, boolean on, boolean active, Runnable run) {
        Ui.button(g, this.s.font(), label, x, y, w, BTN, Ui.in(mouseX, mouseY, x, y, w, BTN), active, on);
        if (active) {
            this.s.hit(id, x, y, w, BTN, b -> {
                if (b == 0) {
                    run.run();
                }
            });
        }
    }

    private void create() {
        this.stopTyping();
        Wheels.Wheel w = this.state.newWheel(I18n.get("control_freak.wheels.default_name"));
        if (w == null) {
            return;
        }
        this.pickWheel(w.slot);
        this.s.rebuild();
        this.startTyping(Typing.WHEEL, w.name);
    }

    void pickWheel(int slot) {
        if (slot != this.slot) {
            this.stopTyping();
        }
        this.slot = slot;
        this.page = 0;
        this.notch = -1;
    }

    private void pickNotch(int i) {
        if (this.typing == Typing.NOTCH) {
            this.stopTyping();
        }
        this.notch = i;
    }

    private void turn(Wheels.Wheel w, int dir) {
        this.page = Math.floorMod(this.page + dir, w.pages.size());
        this.notch = -1;
    }

    private void move(Wheels.Wheel w, int dir) {
        this.notch = w.moveNotch(this.page, this.notch, dir);
        this.state.save();
    }

    private void openPicker() {
        this.pickingIcon = false;
        this.picking = true;
        this.pickScroll = 0;
        this.startTyping(Typing.SEARCH, "");
    }

    private void openIconPicker() {
        this.picking = false;
        this.pickingIcon = true;
        this.iconFilter = "";
        this.iconIds = Mc.itemIds();
        this.pickScroll = 0;
        this.startTyping(Typing.SEARCH, "");
    }

    private void closePicker() {
        this.picking = false;
        this.pickingIcon = false;
        this.stopTyping();
    }

    void startTyping(Typing t, String value) {
        this.typing = t;
        EditBox box = this.s.wheelBox;
        box.visible = true;
        box.setValue(value);
        this.filter = Query.parse("");
        this.s.setFocused(box);
        box.setFocused(true);
    }

    void stopTyping() {
        this.typing = Typing.NONE;
        EditBox box = this.s.wheelBox;
        if (box != null) {
            box.visible = false;
            box.setFocused(false);
        }
    }

    void typed(String value) {
        if (this.typing == Typing.SEARCH) {
            if (this.pickingIcon) {
                this.iconFilter = value.trim().toLowerCase(java.util.Locale.ROOT);
            } else {
                this.filter = Query.parse(value);
            }
            this.pickScroll = 0;
        }
    }

    private void finishTyping() {
        Wheels.Wheel w = this.wheel();
        String value = this.s.wheelBox.getValue().trim();
        if (w != null && this.typing == Typing.WHEEL && !value.isEmpty()) {
            Wheels.Wheel same = this.state.wheels.named(value);
            w.name = same == null || same == w ? value : this.state.wheels.unique(value);
            this.state.wheelsChanged();
            this.s.rebuild();
        } else if (this.typing == Typing.NOTCH) {
            Wheels.Notch n = this.notch(w);
            if (n != null) {
                n.name = value;
                this.state.save();
            }
        }
        this.stopTyping();
        this.s.setFocused(null);
    }

    boolean boxKey(int key) {
        if (key == InputConstants.KEY_ESCAPE) {
            if (this.typing == Typing.SEARCH) {
                this.closePicker();
            } else {
                this.stopTyping();
            }
            this.s.setFocused(null);
            return true;
        }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && this.typing != Typing.SEARCH) {
            this.finishTyping();
            return true;
        }
        return false;
    }
}
