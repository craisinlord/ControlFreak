package com.craisinlord.controlfreak.client;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

final class PackPage implements Page {
    private final ControlFreakScreen s;
    private final State state = State.I;
    private List<Path> exports = List.of();

    PackPage(ControlFreakScreen screen) {
        this.s = screen;
    }

    // cache, Files.list is slow
    @Override
    public void opened() {
        this.exports = this.state.exports();
    }

    @Override
    public void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY) {
        this.s.para(g, I18n.get("control_freak.pack.details"), x, y, w, Ui.MUTED, maxY);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int w = this.s.mw - 12;
        int y = this.s.top + 6;
        int bottom = this.s.bottom;
        g.text(font, I18n.get("control_freak.page.pack"), x, y, Ui.WHITE);
        y += 12;
        y = this.s.para(g, I18n.get("control_freak.pack.help"), x, y, w, Ui.MUTED, bottom) + 4;
        this.s.flat(g, "pack:save", I18n.get("control_freak.pack.save"), x, y, 16, mouseX, mouseY, true, this::savePack);
        y += 20;
        y = this.s.para(g, this.packInfo(), x, y, w, Ui.WHITE, bottom) + 6;
        g.fill(this.s.mx + 3, y, this.s.mx + this.s.mw - 3, y + 1, Ui.LINE);
        y += 5;

        int bx = this.s.flat(g, "pack:export", I18n.get("control_freak.pack.export"), x, y, 16, mouseX, mouseY, true, this::export);
        String handBack = I18n.get(this.state.handBack ? "control_freak.pack.handback_on" : "control_freak.pack.handback_off");
        if (bx + font.width(handBack) + 12 > x + w) {
            bx = x;
            y += 19;
        }
        this.s.flat(g, "pack:handback", handBack, bx, y, 16, mouseX, mouseY, true, this::toggleHandBack);
        y += 20;

        g.text(font, I18n.get("control_freak.pack.import", this.exports.size()), x, y, Ui.MUTED);
        y += 12;
        for (Path path : this.exports) {
            if (y + Ui.ROW > bottom - 14) {
                break;
            }
            String name = path.getFileName().toString();
            boolean hover = Ui.in(mouseX, mouseY, x, y, w, Ui.ROW);
            if (hover) {
                g.fill(x - 2, y - 1, x + w, y + 11, Ui.HOVER);
            }
            g.text(font, Ui.trim(font, name, w - 4), x + 2, y + 1, hover ? Ui.WHITE : Ui.TEXT);
            this.s.hit("import:" + name, x, y, w, Ui.ROW, b -> this.importFrom(path));
            y += Ui.ROW;
        }
        g.text(font, Ui.trim(font, I18n.get("control_freak.pack.later"), w), x, bottom - 12, Ui.DIM);
    }

    private String packInfo() {
        State.Pack p = this.state.pack;
        if (!p.exists) {
            return I18n.get("control_freak.pack.none");
        }
        int hidden = p.startHidden.size() + p.startHiddenCats.size();
        return I18n.get("control_freak.pack.info", p.keys.size(), p.startOpen.size(), hidden, p.startPinned.size());
    }

    private void savePack() {
        this.state.savePackDefaults();
        this.s.status = I18n.get("control_freak.status.pack_saved", this.state.pack.keys.size());
        this.s.rebuild();
    }

    private void export() {
        Path path = this.state.exportSetup();
        this.s.status = I18n.get("control_freak.status.exported", path.getFileName().toString());
        this.opened();
    }

    private void toggleHandBack() {
        this.state.handBack = !this.state.handBack;
        this.state.save();
        this.s.status = I18n.get(this.state.handBack ? "control_freak.status.handback_on" : "control_freak.status.handback_off");
    }

    private void importFrom(Path path) {
        String made = this.state.importSetup(path);
        this.s.status = made == null ? I18n.get("control_freak.status.import_failed") : I18n.get("control_freak.status.imported", made);
        this.opened();
        this.s.buildSide();
    }
}
