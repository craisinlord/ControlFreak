package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Profiles;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;

final class ProfilesPage implements Page {
    private static final int ROW_H = 14;

    private final ControlFreakScreen s;
    private final State state = State.I;
    String picked;
    boolean renaming;

    ProfilesPage(ControlFreakScreen screen) {
        this.s = screen;
    }

    @Override
    public void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY) {
        this.s.para(g, I18n.get("control_freak.profiles.details"), x, y, w, Ui.MUTED, maxY);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int w = this.s.mw - 12;
        int y = this.s.top + 6;
        g.text(font, I18n.get("control_freak.page.profiles"), x, y, Ui.WHITE);
        y += 12;
        y = this.s.para(g, I18n.get("control_freak.profiles.help"), x, y, w, Ui.MUTED, this.s.bottom) + 4;
        String active = this.state.profiles.active();
        if (this.picked == null || this.state.profiles.find(this.picked) == null) {
            this.picked = active;
        }
        for (Profiles.Profile p : this.state.profiles.list) {
            this.renderRow(g, p, x, y, w, mouseX, mouseY);
            y += ROW_H + 1;
        }
        y += 4;
        this.renderButtons(g, x, y, w, mouseX, mouseY);
    }

    private void renderRow(GuiGraphicsExtractor g, Profiles.Profile p, int x, int y, int w, int mouseX, int mouseY) {
        Font font = this.s.font();
        boolean active = p.name.equals(this.state.profiles.active());
        if (p.name.equals(this.picked)) {
            g.fill(x - 2, y, x + w, y + ROW_H, Ui.SELECTED);
            g.fill(x - 2, y, x, y + ROW_H, Ui.ACCENT);
        } else if (Ui.in(mouseX, mouseY, x, y, w, ROW_H)) {
            g.fill(x - 2, y, x + w, y + ROW_H, Ui.HOVER);
        }
        g.text(font, active ? "✔" : "", x + 2, y + 3, Ui.GREEN);
        boolean capturing = this.s.hotkeyFor == p;
        String right;
        if (capturing) {
            right = I18n.get("control_freak.profiles.press");
        } else {
            String keys = p.name.equals(Profiles.DEFAULT) ? I18n.get("control_freak.profiles.base") : I18n.get("control_freak.profiles.own", p.keys.size());
            right = keys + "  ·  " + I18n.get("control_freak.profiles.hotkey", Keys.label(p.hotkey));
        }
        int rightW = Math.min(font.width(right), w / 2);
        g.text(font, Ui.trim(font, p.name, w - rightW - 24), x + 14, y + 3, active ? Ui.WHITE : Ui.TEXT);
        g.text(font, Ui.trim(font, right, rightW), x + w - rightW - 2, y + 3, capturing ? Ui.YELLOW : Ui.MUTED);
        this.s.hit("prof:" + p.name, x - 2, y, w + 2, ROW_H, b -> this.picked = p.name);
    }

    private void renderButtons(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        Font font = this.s.font();
        Profiles.Profile pick = this.state.profiles.find(this.picked);
        boolean isDefault = Profiles.DEFAULT.equals(this.picked);
        boolean other = !this.picked.equals(this.state.profiles.active());
        int bx = this.s.flat(g, "prof:use", I18n.get("control_freak.profiles.use"), x, y, 16, mouseX, mouseY, other, () -> this.s.useProfile(this.picked));
        bx = this.s.flat(g, "prof:new", I18n.get("control_freak.profiles.new"), bx, y, 16, mouseX, mouseY, true, this::create);
        bx = this.s.flat(g, "prof:rename", I18n.get("control_freak.profiles.rename"), bx, y, 16, mouseX, mouseY, !isDefault, this::startRename);
        bx = this.s.flat(g, "prof:delete", I18n.get("control_freak.profiles.delete"), bx, y, 16, mouseX, mouseY, !isDefault, this::askDelete);
        if (bx + 60 > x + w) {
            bx = x;
            y += 19;
        }
        this.s.flat(g, "prof:hotkey", I18n.get("control_freak.profiles.set_hotkey"), bx, y, 16, mouseX, mouseY, pick != null, () -> this.s.startCapture(null, pick, false));
        y += 22;
        if (this.renaming) {
            String label = I18n.get("control_freak.profiles.name");
            g.text(font, label, x, y + 3, Ui.MUTED);
            int nx = x + font.width(label) + 6;
            int nw = Math.min(140, x + w - nx - 50);
            EditBox box = this.s.nameBox;
            box.setPosition(nx, y);
            box.setWidth(nw);
            this.s.flat(g, "prof:save", I18n.get("control_freak.profiles.save"), nx + nw + 4, y, 14, mouseX, mouseY, true, this::finishRename);
        }
    }

    private void create() {
        Profiles.Profile p = this.state.profiles.create(I18n.get("control_freak.profiles.default_name"));
        this.state.save();
        this.picked = p.name;
        this.s.buildSide();
        this.startRename();
    }

    private void askDelete() {
        this.s.confirm(I18n.get("control_freak.confirm.delete_profile", this.picked), () -> {
            this.state.deleteProfile(this.picked);
            this.picked = this.state.profiles.active();
            this.s.rebuild();
        });
    }

    void startRename() {
        if (Profiles.DEFAULT.equals(this.picked)) {
            return;
        }
        this.renaming = true;
        this.s.nameBox.visible = true;
        this.s.nameBox.setValue(this.picked);
        this.s.setFocused(this.s.nameBox);
        this.s.nameBox.setFocused(true);
    }

    void finishRename() {
        String to = this.s.nameBox.getValue().trim();
        if (this.state.renameProfile(this.picked, to)) {
            this.picked = to;
            this.state.save();
            this.s.buildSide();
        }
        this.cancelRename();
        this.s.nameBox.setFocused(false);
        this.s.setFocused(null);
    }

    void cancelRename() {
        this.renaming = false;
        this.s.nameBox.visible = false;
    }

    boolean renameKey(int key) {
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            this.finishRename();
            return true;
        }
        if (key == InputConstants.KEY_ESCAPE) {
            this.cancelRename();
            this.s.setFocused(null);
            return true;
        }
        return false;
    }
}
