package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Query;
import com.craisinlord.controlfreak.core.TapHolds;
import com.craisinlord.controlfreak.core.Wheels;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

final class TapHoldPage implements Page {
    enum Typing { NONE, NAME, SEARCH }

    private static final int BTN = 16;
    private static final int ROW = 12;

    private final ControlFreakScreen s;
    private final State state = State.I;
    int slot = -1;
    boolean picking;
    boolean pickHold;
    Typing typing = Typing.NONE;
    private Query filter = Query.parse("");
    private double pickScroll;
    private final List<Bind> pickRows = new ArrayList<>();
    private int mouseX;
    private int mouseY;

    TapHoldPage(ControlFreakScreen screen) {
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
    }

    TapHolds.Key key() {
        TapHolds.Key k = this.state.tapHolds.find(this.slot);
        if (k == null && !this.state.tapHolds.list.isEmpty()) {
            k = this.state.tapHolds.list.get(0);
            this.slot = k.slot;
        }
        return k;
    }

    @Override
    public void opened() {
        this.stopTyping();
        this.picking = false;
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
            this.s.para(g, I18n.get(this.pickHold ? "control_freak.taphold.pick_help_hold" : "control_freak.taphold.pick_help_tap"), x, y, w, Ui.MUTED, maxY);
            return;
        }
        this.s.para(g, I18n.get("control_freak.taphold.details"), x, y, w, Ui.MUTED, maxY);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (this.typing == Typing.NONE) {
            this.s.wheelBox.visible = false;
        }
        TapHolds.Key k = this.key();
        if (this.picking && k != null) {
            this.renderPicker(g, k, mouseX, mouseY);
            return;
        }
        this.picking = false;
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int right = this.s.mx + this.s.mw - 6;
        Flow f = new Flow(x, right, this.s.top + 5);
        for (TapHolds.Key each : this.state.tapHolds.list) {
            int bw = Math.min(font.width(each.name) + 12, 120);
            int bx = f.place(bw);
            this.chip(g, "th:" + each.slot, each.name, bx, f.y, bw, mouseX, mouseY, each == k, true, () -> this.pick(each.slot));
        }
        this.button(g, f, "th:new", I18n.get("control_freak.taphold.new"), mouseX, mouseY, this.state.tapHolds.freeSlot() > 0, this::create);
        int y = f.end();
        if (this.typing == Typing.NAME) {
            y = this.nameRow(g, I18n.get("control_freak.wheels.name"), x, right, y, mouseX, mouseY);
        }
        f = new Flow(x, right, y);
        String shared = I18n.get("control_freak.taphold.shared_time", this.state.holdMs);
        this.button(g, f, "th:shared", shared, mouseX, mouseY, true, () -> {
            this.state.holdMs = TapHolds.nextTime(this.state.holdMs);
            this.state.save();
        });
        this.button(g, f, "th:ring", I18n.get(this.state.holdRing ? "control_freak.taphold.ring_on" : "control_freak.taphold.ring_off"), mouseX, mouseY, true, () -> {
            this.state.holdRing = !this.state.holdRing;
            this.state.save();
        });
        y = f.end();
        if (k == null) {
            this.s.para(g, I18n.get("control_freak.taphold.empty"), x, y + 2, right - x, Ui.MUTED, this.s.bottom);
            return;
        }
        g.fill(this.s.mx + 3, y, this.s.mx + this.s.mw - 3, y + 1, Ui.LINE);
        y += 4;
        f = new Flow(x, right, y);
        if (this.typing != Typing.NAME) {
            this.button(g, f, "th:rename", I18n.get("control_freak.wheels.rename"), mouseX, mouseY, true, () -> this.startTyping(Typing.NAME, k.name));
            this.button(g, f, "th:delete", I18n.get("control_freak.wheels.delete"), mouseX, mouseY, true, () -> this.s.confirm(I18n.get("control_freak.taphold.confirm_delete", k.name), () -> {
                this.state.deleteTapHold(k.slot);
                this.slot = -1;
                this.s.rebuild();
            }));
        }
        this.keyButton(g, f, k, mouseX, mouseY);
        String time = k.holdMs > 0 ? I18n.get("control_freak.taphold.time", k.holdMs) : I18n.get("control_freak.taphold.time_shared", this.state.holdMs);
        this.button(g, f, "th:time", time, mouseX, mouseY, true, () -> {
            int next = TapHolds.nextTime(k.holdMs);
            k.holdMs = k.holdMs >= TapHolds.TIMES[TapHolds.TIMES.length - 1] ? 0 : next;
            this.state.save();
        });
        y = f.end() + 2;
        int bottom = this.s.bottom - 4;
        int width = right - x;
        if (width >= 300) {
            int half = (width - 8) / 2;
            this.side(g, k, false, x, y, half, bottom, mouseX, mouseY);
            g.fill(x + half + 3, y, x + half + 4, bottom, Ui.LINE);
            this.side(g, k, true, x + half + 8, y, width - half - 8, bottom, mouseX, mouseY);
        } else {
            int mid = y + (bottom - y) / 2;
            this.side(g, k, false, x, y, width, mid - 4, mouseX, mouseY);
            this.side(g, k, true, x, mid, width, bottom, mouseX, mouseY);
        }
    }

    private void side(GuiGraphicsExtractor g, TapHolds.Key k, boolean hold, int x, int y, int w, int maxY, int mouseX, int mouseY) {
        Font font = this.s.font();
        List<String> ids = k.side(hold);
        String title = I18n.get(hold ? "control_freak.taphold.hold" : "control_freak.taphold.tap", ids.size());
        g.text(font, Ui.trim(font, title, w - 50), x, y + 4, Ui.WHITE);
        String add = I18n.get("control_freak.wheels.add_bind");
        int aw = font.width(add) + 12;
        String side = hold ? "hold" : "tap";
        this.chip(g, "th:add:" + side, add, x + w - aw, y, aw, mouseX, mouseY, false, true, () -> this.openPicker(hold));
        y += BTN + 3;
        if (ids.isEmpty()) {
            this.s.para(g, I18n.get(hold ? "control_freak.taphold.none_hold" : "control_freak.taphold.none_tap"), x, y, w, Ui.DIM, maxY);
            return;
        }
        for (String id : new ArrayList<>(ids)) {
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
            this.s.hit("th:del:" + side + ":" + id, x + w - 12, y, 12, ROW, btn -> {
                ids.remove(id);
                this.state.save();
            });
            y += ROW;
        }
    }

    private void keyButton(GuiGraphicsExtractor g, Flow f, TapHolds.Key k, int mouseX, int mouseY) {
        Bind b = this.state.bind(TapHolds.id(k.slot));
        boolean listening = b != null && this.s.listening == b;
        String value = listening ? I18n.get("control_freak.profiles.press") : b == null ? "?" : Keys.label(b.current);
        String label = I18n.get("control_freak.taphold.key", value);
        Font font = this.s.font();
        int bw = Math.min(font.width(label) + 12, f.right - f.left);
        int bx = f.place(bw);
        Ui.button(g, font, label, bx, f.y, bw, BTN, Ui.in(mouseX, mouseY, bx, f.y, bw, BTN), b != null, listening);
        if (b != null && this.s.clashes.containsKey(b)) {
            Ui.border(g, bx, f.y, bw, BTN, Ui.OUTLINE_CLASH);
        }
        if (b != null) {
            this.s.hit("th:key", bx, f.y, bw, BTN, btn -> {
                if (btn == 0) {
                    this.stopTyping();
                    this.s.startCapture(b, null, false);
                } else if (btn == 1) {
                    this.state.setKey(b.id, Combo.NONE);
                    this.s.rebuild();
                }
            });
        }
    }

    static boolean offered(Bind b, boolean hold) {
        return Wheels.slotOf(b.id) < 0 && TapHolds.slotOf(b.id) < 0 && (hold || !TapHolds.NO_TAP.contains(b.id));
    }

    private void renderPicker(GuiGraphicsExtractor g, TapHolds.Key k, int mouseX, int mouseY) {
        Font font = this.s.font();
        List<String> ids = k.side(this.pickHold);
        int x = this.s.mx + 6;
        int right = this.s.mx + this.s.mw - 6;
        int y = this.s.top + 6;
        String title = I18n.get(this.pickHold ? "control_freak.taphold.pick_hold" : "control_freak.taphold.pick_tap", k.name);
        g.text(font, Ui.trim(font, title, right - x), x, y, Ui.WHITE);
        y += 13;
        String done = I18n.get("gui.done");
        int dw = font.width(done) + 12;
        EditBox box = this.s.wheelBox;
        box.setPosition(x, y);
        box.setWidth(right - x - dw - 4);
        box.visible = true;
        this.chip(g, "thpick:done", done, right - dw, y - 1, dw, mouseX, mouseY, false, true, this::closePicker);
        y += 18;
        int top = y;
        int bottom = this.s.bottom - 2;
        this.pickRows.clear();
        for (Bind b : this.state.binds()) {
            if (offered(b, this.pickHold) && this.filter.matches(b, this.state.catLabel(b.category))) {
                this.pickRows.add(b);
            }
        }
        int max = Math.max(0, this.pickRows.size() * ROW - (bottom - top));
        this.pickScroll = Mth.clamp(this.pickScroll, 0, max);
        g.enableScissor(this.s.mx, top, this.s.mx + this.s.mw, bottom);
        int ry = top - (int) this.pickScroll;
        for (Bind b : this.pickRows) {
            if (ry + ROW >= top && ry < bottom) {
                boolean on = ids.contains(b.id);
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
                this.s.hitClipped("thpick:" + b.id, x - 2, ry, right - x + 2, ROW, top, bottom, btn -> {
                    if (!ids.remove(b.id)) {
                        ids.add(b.id);
                    }
                    this.state.save();
                });
            }
            ry += ROW;
        }
        g.disableScissor();
        if (this.pickRows.isEmpty()) {
            g.text(font, I18n.get("control_freak.wheels.pick_none"), x, top + 2, Ui.DIM);
        }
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
        this.chip(g, "th:save", save, nx + nw + 4, y, sw, mouseX, mouseY, false, true, this::finishTyping);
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
        TapHolds.Key k = this.state.newTapHold(I18n.get("control_freak.taphold.default_name"));
        if (k == null) {
            return;
        }
        this.pick(k.slot);
        this.s.rebuild();
        this.startTyping(Typing.NAME, k.name);
    }

    void pick(int slot) {
        if (slot != this.slot) {
            this.stopTyping();
        }
        this.slot = slot;
    }

    void openPicker(boolean hold) {
        this.picking = true;
        this.pickHold = hold;
        this.pickScroll = 0;
        this.startTyping(Typing.SEARCH, "");
    }

    private void closePicker() {
        this.picking = false;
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
            this.filter = Query.parse(value);
            this.pickScroll = 0;
        }
    }

    private void finishTyping() {
        TapHolds.Key k = this.key();
        String value = this.s.wheelBox.getValue().trim();
        if (k != null && this.typing == Typing.NAME && !value.isEmpty()) {
            TapHolds.Key same = this.state.tapHolds.named(value);
            k.name = same == null || same == k ? value : this.state.tapHolds.unique(value);
            this.state.wheelsChanged();
            this.s.rebuild();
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
