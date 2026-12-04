package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Personal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

// the save and apply previews for personal defaults, shown in place of the profile list
final class PersonalView {
    enum Mode { SAVE, APPLY }

    private final ControlFreakScreen s;
    private final State state = State.I;
    Mode mode;
    List<Personal.Line> lines = List.of();
    final Set<Personal.Line> ticked = new LinkedHashSet<>();
    private double scroll;

    PersonalView(ControlFreakScreen screen) {
        this.s = screen;
    }

    boolean active() {
        return this.mode != null;
    }

    void open(Mode mode) {
        this.state.refresh();
        this.state.readPersonal();
        this.mode = mode;
        this.lines = mode == Mode.SAVE ? this.state.personalSaveLines() : this.state.personalApplyLines();
        this.ticked.clear();
        for (Personal.Line l : this.lines) {
            // save what the player chose here; apply over everything but what they chose here
            if (mode == Mode.SAVE ? l.byHand() : !l.byHand()) {
                this.ticked.add(l);
            }
        }
        this.scroll = 0;
    }

    void close() {
        this.mode = null;
        this.lines = List.of();
        this.ticked.clear();
    }

    void scroll(double amount) {
        this.scroll = Math.max(0, this.scroll - amount * 24);
    }

    private void run() {
        List<Personal.Line> picked = new ArrayList<>();
        for (Personal.Line l : this.lines) {
            if (this.ticked.contains(l)) {
                picked.add(l);
            }
        }
        if (this.mode == Mode.SAVE) {
            boolean ok = this.state.savePersonal(picked);
            this.s.status = ok ? I18n.get("control_freak.status.personal_saved", picked.size()) : I18n.get("control_freak.status.personal_failed");
        } else {
            int n = this.state.applyPersonal(picked);
            this.s.status = I18n.get("control_freak.status.personal_applied", n);
        }
        this.close();
        this.s.rebuild();
    }

    void render(GuiGraphics g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int w = this.s.mw - 12;
        int y = this.s.top + 6;
        int bottom = this.s.bottom;
        boolean save = this.mode == Mode.SAVE;
        g.drawString(font, I18n.get(save ? "control_freak.personal.save_title" : "control_freak.personal.apply_title"), x, y, Ui.WHITE);
        y += 12;
        String summary;
        if (this.lines.isEmpty()) {
            summary = I18n.get(save ? "control_freak.personal.save_nothing" : "control_freak.personal.apply_nothing");
        } else if (save) {
            summary = I18n.get("control_freak.personal.save_summary", this.lines.size());
        } else {
            summary = I18n.get("control_freak.personal.apply_summary", this.lines.size(), this.state.profiles.active());
        }
        y = this.s.para(g, summary, x, y, w, this.lines.isEmpty() ? Ui.GREEN : Ui.MUTED, bottom) + 4;
        String go = I18n.get(save ? "control_freak.personal.do_save" : "control_freak.personal.do_apply", this.ticked.size());
        int bx = this.s.flat(g, "personal:go", go, x, y, 14, mouseX, mouseY, save || !this.ticked.isEmpty(), this::run);
        if (!this.lines.isEmpty()) {
            bx = this.s.flat(g, "personal:all", I18n.get("control_freak.smart.tick_all"), bx, y, 14, mouseX, mouseY, true, () -> this.ticked.addAll(this.lines));
            bx = this.s.flat(g, "personal:none", I18n.get("control_freak.smart.tick_none"), bx, y, 14, mouseX, mouseY, true, this.ticked::clear);
        }
        this.s.flat(g, "personal:cancel", I18n.get("gui.cancel"), bx, y, 14, mouseX, mouseY, true, this::close);
        this.renderLines(g, x, y + 18, w, mouseX, mouseY);
    }

    private void renderLines(GuiGraphics g, int x, int listTop, int w, int mouseX, int mouseY) {
        Font font = this.s.font();
        int listBottom = this.s.bottom - 2;
        int max = Math.max(0, this.lines.size() * Ui.ROW - (listBottom - listTop));
        this.scroll = Mth.clamp(this.scroll, 0, max);
        g.enableScissor(this.s.mx, listTop, this.s.mx + this.s.mw, listBottom);
        int y = listTop - (int) this.scroll;
        for (Personal.Line l : this.lines) {
            if (y + Ui.ROW >= listTop && y < listBottom) {
                boolean on = this.ticked.contains(l);
                if (Ui.in(mouseX, mouseY, x, y, w, Ui.ROW) && mouseY >= listTop) {
                    g.fill(x - 2, y - 1, x + w, y + 11, Ui.HOVER);
                }
                g.fill(x, y + 1, x + 8, y + 9, on ? Ui.TICKED : Ui.SELECTED);
                Ui.border(g, x, y + 1, 8, 8, on ? Ui.ACCENT : Ui.OUTLINE_GREY);
                if (on) {
                    g.drawString(font, "✔", x + 1, y + 1, Ui.WHITE, false);
                }
                String move = this.moveText(l);
                int moveW = Math.min(font.width(move), w / 2 - 6);
                int nameW = w - moveW - 20;
                String name = Ui.trim(font, l.bind().name, nameW);
                g.drawString(font, name, x + 12, y + 1, Ui.WHITE);
                int used = font.width(name);
                if (name.equals(l.bind().name) && nameW - used > 30) {
                    g.drawString(font, Ui.trim(font, " · " + l.bind().modName, nameW - used), x + 12 + used, y + 1, Ui.DIM);
                }
                int color = l.status() == Personal.Status.REMOVE ? Ui.DIM : l.to().mod() != Combo.NO_MOD ? Ui.YELLOW : Ui.ACCENT;
                g.drawString(font, Ui.trim(font, move, moveW), x + w - moveW, y + 1, color);
                this.s.hitClipped("personal:" + l.bind().id, x, y, w, Ui.ROW, listTop, listBottom, k -> {
                    if (!this.ticked.remove(l)) {
                        this.ticked.add(l);
                    }
                });
            }
            y += Ui.ROW;
        }
        g.disableScissor();
    }

    private String moveText(Personal.Line l) {
        return switch (l.status()) {
            case REMOVE -> I18n.get("control_freak.personal.remove", Keys.label(l.from()));
            case NEW -> I18n.get("control_freak.personal.new", Keys.label(l.to()));
            case CHANGED -> Keys.label(l.from()) + " → " + Keys.label(l.to());
        };
    }
}
