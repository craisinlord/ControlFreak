package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Smart;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.util.Mth;

final class SmartPage implements Page {
    private record Snapshot(String profile, List<Combo> keys, Set<String> fine) {
    }

    private final ControlFreakScreen s;
    private final State state = State.I;
    Smart.Plan plan;
    private Snapshot plannedOn;
    private final List<String> reasons = new ArrayList<>();
    private final Set<String> sameName = new java.util.HashSet<>();
    private final java.util.Map<Combo, List<String>> onKey = new java.util.LinkedHashMap<>();
    int hoverRow = -2;
    int seenListTop;
    int seenX;
    boolean seenShareRow;
    private int modeY;
    private int fixX;
    private int fixW;
    private int fullX;
    private int fullW;
    private String summary;
    private String scoreLine;
    final Set<Bind> ticked = new LinkedHashSet<>();
    boolean markShares = true;
    double scroll;

    SmartPage(ControlFreakScreen screen) {
        this.s = screen;
    }

    static String why(Smart.Move m) {
        String key = "control_freak.smart.why." + m.reason().name().toLowerCase(Locale.ROOT);
        if (!m.detail().isEmpty() && Language.getInstance().has(key + ".with")) {
            return I18n.get(key + ".with", m.detail());
        }
        return I18n.get(key);
    }

    private Snapshot snapshot() {
        List<Combo> keys = new ArrayList<>();
        for (Bind b : this.state.binds()) {
            keys.add(b.current);
        }
        return new Snapshot(this.state.profiles.active(), keys, this.state.fineAll());
    }

    void makePlan(Smart.Mode mode) {
        this.state.refresh();
        Smart.Rules rules = this.state.rules();
        this.plan = Smart.plan(this.state.binds(), mode, this.state::overlap, this.state.fineAll(), this.state::locked, this.s.layout, rules);
        this.plannedOn = this.snapshot();
        this.reasons.clear();
        java.util.Map<String, Integer> names = new java.util.HashMap<>();
        for (Bind b : this.state.binds()) {
            names.merge(b.name, 1, Integer::sum);
        }
        this.sameName.clear();
        names.forEach((n, c) -> {
            if (c > 1) {
                this.sameName.add(n);
            }
        });
        for (Smart.Move m : this.plan.moves()) {
            this.reasons.add(why(m));
        }
        java.util.Map<Bind, Combo> after = new java.util.HashMap<>();
        this.plan.moves().forEach(m -> after.put(m.bind(), m.to()));
        this.onKey.clear();
        for (Bind b : this.state.binds()) {
            Combo c = after.getOrDefault(b, b.current);
            if (!c.isNone()) {
                this.onKey.computeIfAbsent(c, k -> new ArrayList<>()).add(b.name);
            }
        }
        String modeName = I18n.get(mode == Smart.Mode.FIX ? "control_freak.smart.fix" : "control_freak.smart.full");
        this.summary = I18n.get("control_freak.smart.summary", modeName, this.plan.moves().size(), this.plan.clashesBefore(), this.plan.clashesAfter());
        Smart.Score score = this.plan.score();
        this.scoreLine = I18n.get("control_freak.smart.score", score.plain(), score.combo(), score.freed());
        this.ticked.clear();
        this.plan.moves().forEach(m -> this.ticked.add(m.bind()));
        this.markShares = true;
        this.scroll = 0;
    }

    void clear() {
        this.plan = null;
        this.ticked.clear();
    }

    void dropIfStale() {
        if (this.plan != null && !this.snapshot().equals(this.plannedOn)) {
            this.clear();
        }
    }

    private void applyPlan() {
        List<State.KeyEdit> sets = new ArrayList<>();
        for (Smart.Move m : this.plan.moves()) {
            if (this.ticked.contains(m.bind())) {
                sets.add(new State.KeyEdit(m.bind().id, m.to()));
            }
        }
        List<String> fines = new ArrayList<>();
        if (this.markShares) {
            this.plan.shares().forEach(sh -> fines.add(sh.pair()));
        }
        this.state.setMany(sets, false, fines);
        this.clear();
        this.s.rebuild();
        this.s.status = I18n.get("control_freak.status.smart", sets.size(), this.state.profiles.active());
    }

    @Override
    public void scroll(double amount) {
        this.scroll = Math.max(0, this.scroll - amount * 24);
    }

    @Override
    public void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY) {
        if (this.plan != null) {
            Smart.Score score = this.plan.score();
            y = this.s.pair(g, I18n.get("control_freak.smart.n_plain"), String.valueOf(score.plain()), x, y, w, Ui.WHITE);
            y = this.s.pair(g, I18n.get("control_freak.smart.n_combo"), score.combo() + " / " + Smart.COMBO_BUDGET, x, y, w, Ui.WHITE);
            y = this.s.pair(g, I18n.get("control_freak.smart.n_free"), String.valueOf(score.freed()), x, y, w, Ui.WHITE);
            this.s.pair(g, I18n.get("control_freak.smart.n_shared"), String.valueOf(score.shared()), x, y, w, Ui.WHITE);
        }
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int x = this.s.mx + 6;
        int w = this.s.mw - 12;
        int y = this.s.top + 6;
        int bottom = this.s.bottom;
        g.text(font, I18n.get("control_freak.page.smart"), x, y, Ui.WHITE);
        y += 12;
        this.modeY = y;
        this.fixX = x;
        this.fixW = font.width(I18n.get("control_freak.smart.fix")) + 12;
        int bx = this.s.flat(g, "smart:fix", I18n.get("control_freak.smart.fix"), x, y, 16, mouseX, mouseY, true, () -> this.makePlan(Smart.Mode.FIX));
        this.fullX = bx;
        this.fullW = font.width(I18n.get("control_freak.smart.full")) + 12;
        bx = this.s.flat(g, "smart:full", I18n.get("control_freak.smart.full"), bx, y, 16, mouseX, mouseY, true, () -> this.makePlan(Smart.Mode.FULL));
        int helpW = font.width(I18n.get("control_freak.smart.help_button")) + 12;
        if (bx + helpW > x + w) {
            y += 19;
            bx = x;
        }
        this.s.flat(g, "smart:help", I18n.get("control_freak.smart.help_button"), bx, y, 16, mouseX, mouseY, true, () -> this.s.help(I18n.get("control_freak.smart.help_title"), I18n.get("control_freak.smart.help_body")));
        y += 20;
        if (this.plan == null) {
            return;
        }
        y = this.s.para(g, this.summary, x, y, w, Ui.WHITE, bottom) + 1;
        if (!this.plan.moves().isEmpty()) {
            y = this.s.para(g, this.scoreLine, x, y, w, Ui.MUTED, bottom) + 2;
        }
        if (this.plan.moves().isEmpty() && this.plan.shares().isEmpty()) {
            this.s.para(g, I18n.get("control_freak.smart.nothing"), x, y, w, Ui.GREEN, bottom);
            return;
        }
        this.renderButtons(g, x, y, mouseX, mouseY);
        this.renderMoves(g, x, y + 18, w, mouseX, mouseY);
    }

    private void renderButtons(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        boolean any = !this.ticked.isEmpty() || this.markShares;
        int bx = this.s.flat(g, "smart:apply", I18n.get("control_freak.smart.apply"), x, y, 14, mouseX, mouseY, any, this::applyPlan);
        bx = this.s.flat(g, "smart:all", I18n.get("control_freak.smart.tick_all"), bx, y, 14, mouseX, mouseY, true, () -> {
            this.plan.moves().forEach(m -> this.ticked.add(m.bind()));
            this.markShares = true;
        });
        bx = this.s.flat(g, "smart:none", I18n.get("control_freak.smart.tick_none"), bx, y, 14, mouseX, mouseY, true, () -> {
            this.ticked.clear();
            this.markShares = false;
        });
        this.s.flat(g, "smart:cancel", I18n.get("gui.cancel"), bx, y, 14, mouseX, mouseY, true, this::clear);
    }

    private void renderMoves(GuiGraphicsExtractor g, int x, int listTop, int w, int mouseX, int mouseY) {
        Font font = this.s.font();
        int bottom = this.s.bottom;
        int listBottom = bottom - 2;
        boolean shareRow = !this.plan.shares().isEmpty();
        int rows = this.plan.moves().size() + (shareRow ? 1 : 0);
        int max = Math.max(0, rows * Ui.ROW - (listBottom - listTop));
        this.scroll = Mth.clamp(this.scroll, 0, max);
        g.enableScissor(this.s.mx, listTop, this.s.mx + this.s.mw, listBottom);
        int y = listTop - (int) this.scroll;
        this.hoverRow = -2;
        this.seenListTop = listTop;
        this.seenX = x;
        this.seenShareRow = shareRow;
        boolean inList = mouseY >= listTop && mouseY < listBottom && mouseX >= x && mouseX < x + w;
        boolean showWhy = w > 300;
        int whyW = showWhy ? Math.min(150, w / 3) : 0;
        if (shareRow) {
            if (y + Ui.ROW >= listTop && y < bottom) {
                this.tickBox(g, x, y, w, this.markShares, mouseX, mouseY, listTop);
                String text = I18n.get("control_freak.smart.shares", this.plan.score().shared());
                g.text(font, Ui.trim(font, text, w - 12), x + 12, y + 1, Ui.GREEN);
                if (inList && mouseY >= y && mouseY < y + Ui.ROW) {
                    this.hoverRow = -1;
                }
                this.s.hitClipped("smart:shares", x, y, w, Ui.ROW, listTop, listBottom, k -> this.markShares = !this.markShares);
            }
            y += Ui.ROW;
        }
        List<Smart.Move> moves = this.plan.moves();
        for (int i = 0; i < moves.size(); i++) {
            Smart.Move m = moves.get(i);
            if (y + Ui.ROW >= listTop && y < bottom) {
                Bind b = m.bind();
                this.tickBox(g, x, y, w, this.ticked.contains(b), mouseX, mouseY, listTop);
                String to = m.to().isNone() ? I18n.get("control_freak.smart.free") : Keys.label(m.to());
                String move = Keys.label(m.from()) + " → " + to;
                int right = x + w - (showWhy ? whyW + 8 : 0);
                int moveW = Math.min(font.width(move), (right - x) / 2 - 6);
                int nameW = right - moveW - 8 - (x + 12);
                String name = Ui.trim(font, b.name, nameW);
                g.text(font, name, x + 12, y + 1, Ui.WHITE);
                int used = font.width(name);
                if (this.sameName.contains(b.name) && name.equals(b.name) && nameW - used > 30) {
                    g.text(font, Ui.trim(font, " · " + b.modName, nameW - used), x + 12 + used, y + 1, Ui.DIM);
                }
                g.text(font, Ui.trim(font, move, moveW), right - moveW, y + 1, this.moveColor(m.to()));
                if (showWhy) {
                    g.text(font, Ui.trim(font, this.reasons.get(i), whyW), x + w - whyW, y + 1, Ui.DIM);
                }
                if (inList && mouseY >= y && mouseY < y + Ui.ROW) {
                    this.hoverRow = i;
                }
                this.s.hitClipped("move:" + b.id, x, y, w, Ui.ROW, listTop, listBottom, k -> {
                    if (!this.ticked.remove(b)) {
                        this.ticked.add(b);
                    }
                });
            }
            y += Ui.ROW;
        }
        g.disableScissor();
    }

    void tooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (Ui.in(mouseX, mouseY, this.fixX, this.modeY, this.fixW, 16)) {
            g.setComponentTooltipForNextFrame(this.s.font(), List.of(net.minecraft.network.chat.Component.translatable("control_freak.smart.tip.fix")), mouseX, mouseY);
            return;
        }
        if (Ui.in(mouseX, mouseY, this.fullX, this.modeY, this.fullW, 16)) {
            g.setComponentTooltipForNextFrame(this.s.font(), List.of(net.minecraft.network.chat.Component.translatable("control_freak.smart.tip.full")), mouseX, mouseY);
            return;
        }
        if (this.plan == null || this.hoverRow == -2) {
            return;
        }
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        if (this.hoverRow == -1) {
            lines.add(net.minecraft.network.chat.Component.translatable("control_freak.smart.shares_tip"));
            java.util.Map<Combo, List<String>> byKey = new java.util.LinkedHashMap<>();
            for (Smart.Share sh : this.plan.shares()) {
                List<String> l = byKey.computeIfAbsent(sh.key(), k -> new ArrayList<>());
                for (Bind b : new Bind[] {sh.a(), sh.b()}) {
                    if (!l.contains(b.name)) {
                        l.add(b.name);
                    }
                }
            }
            int n = 0;
            for (var e : byKey.entrySet()) {
                if (++n > 12) {
                    lines.add(net.minecraft.network.chat.Component.translatable("control_freak.smart.more", byKey.size() - 12).withStyle(net.minecraft.ChatFormatting.GRAY));
                    break;
                }
                lines.add(net.minecraft.network.chat.Component.literal(Keys.label(e.getKey()) + ": " + Ui.trim(this.s.font(), String.join(", ", e.getValue()), 260)).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        } else if (this.hoverRow >= 0 && this.hoverRow < this.plan.moves().size()) {
            Smart.Move m = this.plan.moves().get(this.hoverRow);
            lines.add(net.minecraft.network.chat.Component.literal(m.bind().name));
            lines.add(net.minecraft.network.chat.Component.literal(m.bind().modName).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(net.minecraft.network.chat.Component.literal(this.reasons.get(this.hoverRow)).withStyle(net.minecraft.ChatFormatting.AQUA));
            List<String> also = new ArrayList<>(this.onKey.getOrDefault(m.to(), List.of()));
            also.remove(m.bind().name);
            if (!also.isEmpty()) {
                lines.add(net.minecraft.network.chat.Component.translatable("control_freak.smart.also_on", Keys.label(m.to()), Ui.trim(this.s.font(), String.join(", ", also), 260)).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }
        if (!lines.isEmpty()) {
            g.setComponentTooltipForNextFrame(this.s.font(), lines, mouseX, mouseY);
        }
    }

    private int moveColor(Combo to) {
        if (to.isNone()) {
            return Ui.DIM;
        }
        return to.mod() != Combo.NO_MOD ? Ui.YELLOW : Ui.ACCENT;
    }

    private void tickBox(GuiGraphicsExtractor g, int x, int y, int w, boolean on, int mouseX, int mouseY, int listTop) {
        if (Ui.in(mouseX, mouseY, x, y, w, Ui.ROW) && mouseY >= listTop) {
            g.fill(x - 2, y - 1, x + w, y + 11, Ui.HOVER);
        }
        g.fill(x, y + 1, x + 8, y + 9, on ? Ui.TICKED : Ui.SELECTED);
        Ui.border(g, x, y + 1, 8, 8, on ? Ui.ACCENT : Ui.OUTLINE_GREY);
        if (on) {
            g.text(this.s.font(), "✔", x + 1, y + 1, Ui.WHITE, false);
        }
    }
}
