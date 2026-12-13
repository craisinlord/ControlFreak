package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.client.ListPage.View;
import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Clashes;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Layout;
import com.craisinlord.controlfreak.core.Profiles;
import com.craisinlord.controlfreak.core.Query;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public final class ControlFreakScreen extends ControlFreakScreenBase {
    long renderedFrames;
    enum Tab { LIST, KEYBOARD, SMART, WHEELS, TAP_HOLD, PROFILES, PACK }

    record Hit(String id, int x, int y, int w, int h, IntConsumer click) {
    }

    record SideRow(String id, String text, String count, int countColor, Tab tab, View view) {
    }

    static final SideRow GAP = new SideRow("", "", "", 0, null, null);
    static final int SIDE_ROW = 12;
    static final int SIDE_GAP = 7;
    int sideRow = SIDE_ROW;
    int sideGap = SIDE_GAP;

    final Screen parent;
    final State state = State.I;
    Layout layout = State.I.layout();
    final ListPage listPage;
    final KeyboardPage keyboardPage;
    final SmartPage smartPage;
    final ProfilesPage profilesPage;
    final PackPage packPage;
    final WheelsPage wheelsPage;
    final TapHoldPage tapHoldPage;
    Tab tab = Tab.LIST;
    Page page;

    EditBox search;
    EditBox nameBox;
    EditBox wheelBox;
    Button undoButton;
    Button resetButton;
    Button doneButton;

    int sx;
    int sw;
    int mx;
    int mw;
    int dx;
    int dw;
    int top;
    int bottom;
    boolean details;

    final List<Hit> hits = new ArrayList<>();
    final List<SideRow> sideRows = new ArrayList<>();
    int sideH;
    double sideScroll;

    Map<Bind, List<Bind>> clashes = Map.of();
    Map<Bind, List<Bind>> soft = Map.of();
    Clashes.Found found = Clashes.Found.NONE;
    final Map<Combo, List<Bind>> byCombo = new HashMap<>();
    final Set<Bind> hidden = new HashSet<>();
    final Set<Bind> changed = new HashSet<>();
    int countAll;
    int countBound;
    int countUnbound;
    int countPinned;
    int countClash;
    String statsText = "";
    String clashText = "";

    Bind listening;
    Profiles.Profile hotkeyFor;
    boolean lookup;
    int pendingMod = -1;
    int pendingScan;
    Popup popup;
    String status = "";

    public ControlFreakScreen(Screen parent) {
        super(Component.translatable("controls.keybinds.title"));
        this.parent = parent;
        if (!this.state.loaded) {
            this.state.load();
        }
        this.listPage = new ListPage(this);
        this.keyboardPage = new KeyboardPage(this);
        this.smartPage = new SmartPage(this);
        this.profilesPage = new ProfilesPage(this);
        this.packPage = new PackPage(this);
        this.wheelsPage = new WheelsPage(this);
        this.tapHoldPage = new TapHoldPage(this);
        this.page = this.listPage;
    }

    Font font() {
        return this.font;
    }

    private void computeLayout() {
        this.top = 18;
        this.bottom = this.height - 26;
        this.sw = Math.clamp((int) (this.width * 0.22), 96, 130);
        this.details = this.width >= 560;
        this.dw = this.details ? Math.clamp((int) (this.width * 0.24), 110, 150) : 0;
        this.sx = 4;
        this.mx = this.sx + this.sw + 4;
        this.dx = this.width - 4 - this.dw;
        int mainRight = this.details ? this.dx - 4 : this.width - 4;
        this.mw = mainRight - this.mx;
    }

    @Override
    protected void init() {
        this.computeLayout();
        this.search = new EditBox(this.font, this.sx + 3, this.top + 3, this.sw - 6 - 16, 14, Component.translatable("control_freak.search"));
        this.search.setHint(Component.translatable("control_freak.search.hint").withStyle(ChatFormatting.DARK_GRAY));
        this.search.setMaxLength(100);
        this.search.setValue(this.listPage.query);
        this.search.setResponder(v -> {
            if (!v.equals(this.listPage.query)) {
                this.show(Tab.LIST);
                this.listPage.setQuery(v);
            }
        });
        this.addRenderableWidget(this.search);
        this.nameBox = new EditBox(this.font, 0, 0, 100, 14, Component.translatable("control_freak.profiles.name"));
        this.nameBox.setMaxLength(32);
        Mc.visible(this.nameBox, this.profilesPage.renaming);
        this.addRenderableWidget(this.nameBox);
        this.wheelBox = new EditBox(this.font, 0, 0, 100, 14, Component.translatable("control_freak.wheels.name"));
        this.wheelBox.setMaxLength(48);
        Mc.visible(this.wheelBox, this.wheelsPage.typing != WheelsPage.Typing.NONE || this.tapHoldPage.typing != TapHoldPage.Typing.NONE);
        this.wheelBox.setResponder(v -> {
            if (this.tab == Tab.TAP_HOLD) {
                this.tapHoldPage.typed(v);
            } else {
                this.wheelsPage.typed(v);
            }
        });
        this.addRenderableWidget(this.wheelBox);
        int by = this.height - 22;
        int doneW = Math.clamp(this.width / 8, 50, 80);
        int resetW = Math.clamp(this.width / 7, 64, 90);
        int undoW = Math.clamp(this.width / 9, 44, 70);
        int x = this.width - 4 - doneW;
        this.doneButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(x, by, doneW, 20).build());
        x -= resetW + 4;
        this.resetButton = this.addRenderableWidget(Button.builder(Component.translatable("control_freak.reset_all"), b -> this.resetMenu(b.getX(), b.getY()))
                .bounds(x, by, resetW, 20).build());
        x -= undoW + 4;
        this.undoButton = this.addRenderableWidget(Button.builder(Component.translatable("control_freak.undo"), b -> this.undo()).bounds(x, by, undoW, 20).build());
        this.rebuild();
    }

    @Override
    public void tick() {
        this.undoButton.active = !this.state.undo.isEmpty();
    }

    @Override
    public void onClose() {
        if (this.listPage.sawNew) {
            this.state.seenNew();
        }
        this.state.save();
        this.state.flush();
        Mc.setScreen(this.parent);
    }

    void openController() {
        Screen next = ControllerLink.screen(this);
        if (next == null) {
            Mc.toast(Component.literal("Control Freak"), Component.translatable("control_freak.toast.controller"));
            return;
        }
        this.state.save();
        Mc.setScreen(next);
    }

    void show(Tab tab) {
        if (this.tab == Tab.WHEELS && tab != Tab.WHEELS) {
            this.wheelsPage.stopTyping();
        }
        if (this.tab == Tab.TAP_HOLD && tab != Tab.TAP_HOLD) {
            this.tapHoldPage.stopTyping();
        }
        this.tab = tab;
        this.page = switch (tab) {
            case LIST -> this.listPage;
            case KEYBOARD -> this.keyboardPage;
            case SMART -> this.smartPage;
            case WHEELS -> this.wheelsPage;
            case TAP_HOLD -> this.tapHoldPage;
            case PROFILES -> this.profilesPage;
            case PACK -> this.packPage;
        };
        this.page.opened();
    }

    void rebuild() {
        this.state.refresh();
        this.found = this.state.found();
        this.clashes = this.found.hard();
        this.soft = this.found.soft();
        this.countBinds();
        this.smartPage.dropIfStale();
        this.listPage.rebuild();
        this.buildSide();
    }

    private void countBinds() {
        this.byCombo.clear();
        this.hidden.clear();
        this.changed.clear();
        this.countAll = 0;
        this.countBound = 0;
        this.countUnbound = 0;
        for (Bind b : this.state.binds()) {
            if (!b.current.isNone()) {
                this.byCombo.computeIfAbsent(b.current, c -> new ArrayList<>()).add(b);
            }
            if (!b.current.equals(this.state.packKey(b))) {
                this.changed.add(b);
            }
            if (this.state.isHidden(b)) {
                this.hidden.add(b);
                continue;
            }
            this.countAll++;
            if (b.current.isNone() && !this.state.managed(b)) {
                this.countUnbound++;
            } else if (!b.current.isNone() || this.state.managed(b)) {
                this.countBound++;
            }
        }
        this.countPinned = 0;
        for (String id : this.state.profiles.current().pinned) {
            if (this.state.bind(id) != null) {
                this.countPinned++;
            }
        }
        this.countClash = this.clashes.size();
        this.statsText = I18n.get("control_freak.stats", this.countBound, this.countAll);
        int keys = Clashes.keysInClash(this.clashes);
        if (keys == 0) {
            this.clashText = "";
        } else {
            String key = keys == 1 ? "control_freak.stats.clash" : "control_freak.stats.clashes";
            this.clashText = " · " + I18n.get(key, keys);
        }
    }

    void buildSide() {
        String active = this.state.profiles.active();
        String profile = I18n.get("control_freak.side.profile", active);
        if (this.font.width(profile) > this.sw - 14) {
            profile = active + " ▾";
        }
        this.sideRows.clear();
        this.sideRows.add(new SideRow("profile", profile, "", 0, null, null));
        this.sideRows.add(GAP);
        this.viewRow(View.ALL, "control_freak.view.all", this.countAll, Ui.MUTED);
        if (!this.state.fresh.isEmpty() || this.listPage.view == View.NEW) {
            this.viewRow(View.NEW, "control_freak.view.new", this.state.fresh.size(), Ui.ACCENT);
        }
        this.viewRow(View.PINNED, "control_freak.view.pinned", this.countPinned, Ui.MUTED);
        this.viewRow(View.CLASHES, "control_freak.view.clashes", this.countClash, this.countClash > 0 ? Ui.RED : Ui.MUTED);
        this.viewRow(View.UNBOUND, "control_freak.view.unbound", this.countUnbound, Ui.MUTED);
        this.viewRow(View.CHANGED, "control_freak.view.changed", this.changed.size(), Ui.MUTED);
        this.viewRow(View.HIDDEN, "control_freak.view.hidden", this.hidden.size(), Ui.MUTED);
        this.sideRows.add(GAP);
        this.tabRow(Tab.KEYBOARD, "control_freak.page.keyboard", "");
        this.tabRow(Tab.SMART, "control_freak.page.smart", "");
        this.tabRow(Tab.WHEELS, "control_freak.page.wheels", String.valueOf(this.state.wheels.list.size()));
        this.tabRow(Tab.TAP_HOLD, "control_freak.page.taphold", String.valueOf(this.state.tapHolds.list.size()));
        this.tabRow(Tab.PROFILES, "control_freak.page.profiles", String.valueOf(this.state.profiles.list.size()));
        this.tabRow(Tab.PACK, "control_freak.page.pack", "");
        if (ControllerLink.present()) {
            this.sideRows.add(GAP);
            this.sideRows.add(new SideRow("controller", I18n.get("control_freak.side.controller"), "", 0, null, null));
        }
        this.fitSide();
    }

    private void fitSide() {
        int avail = this.bottom - this.top - 21 - 4;
        int[][] sizes = {{SIDE_ROW, SIDE_GAP}, {11, 5}, {10, 4}};
        for (int[] size : sizes) {
            this.sideRow = size[0];
            this.sideGap = size[1];
            this.sideH = 0;
            for (SideRow row : this.sideRows) {
                this.sideH += row == GAP ? this.sideGap : this.sideRow;
            }
            if (this.sideH <= avail) {
                return;
            }
        }
    }

    private void viewRow(View view, String key, int count, int color) {
        this.sideRows.add(new SideRow("view:" + view.name(), I18n.get(key), String.valueOf(count), color, Tab.LIST, view));
    }

    private void tabRow(Tab tab, String key, String count) {
        this.sideRows.add(new SideRow("page:" + tab.name(), I18n.get(key), count, Ui.MUTED, tab, null));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractBackground(g, mouseX, mouseY, partial);
        this.hits.clear();
        int hoverX = this.popup != null ? -1 : mouseX;
        int hoverY = this.popup != null ? -1 : mouseY;
        if (this.capturing()) {
            String hint = I18n.get(this.lookup ? "control_freak.hint.lookup" : !Keys.loader.modifiers() ? "control_freak.hint.listen.no_modifiers" : "control_freak.hint.listen");
            g.centeredText(this.font, Ui.trim(this.font, hint, this.width - 8), this.width / 2, 5, Ui.YELLOW);
        } else {
            g.centeredText(this.font, this.title, this.width / 2, 5, Ui.WHITE);
        }
        this.renderSidebar(g, hoverX, hoverY);
        g.fill(this.mx, this.top, this.mx + this.mw, this.bottom, Ui.PANEL);
        this.page.render(g, hoverX, hoverY);
        if (this.details) {
            g.fill(this.dx, this.top, this.dx + this.dw, this.bottom, Ui.PANEL);
            this.page.details(g, this.dx + 6, this.top + 6, this.dw - 12, this.bottom - 4);
        }
        this.renderBottom(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        this.renderedFrames++;
        if (this.popup != null) {
            Ui.overlay(g, () -> this.popup.render(g, this.font, mouseX, mouseY));
        } else if (!this.details && this.tab == Tab.LIST) {
            this.listPage.tooltip(g, mouseX, mouseY);
        } else if (this.tab == Tab.SMART) {
            this.smartPage.tooltip(g, mouseX, mouseY);
        }
    }

    void hit(String id, int x, int y, int w, int h, IntConsumer click) {
        this.hits.add(new Hit(id, x, y, w, h, click));
    }

    void hitClipped(String id, int x, int y, int w, int h, int clipTop, int clipBottom, IntConsumer click) {
        int y0 = Math.max(y, clipTop);
        int y1 = Math.min(y + h, clipBottom);
        if (y1 > y0) {
            this.hit(id, x, y0, w, y1 - y0, click);
        }
    }

    private void renderSidebar(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(this.sx, this.top, this.sx + this.sw, this.bottom, Ui.PANEL);
        this.renderLookup(g, mouseX, mouseY);
        int areaTop = this.top + 21;
        g.fill(this.sx + 3, areaTop - 2, this.sx + this.sw - 3, areaTop - 1, Ui.LINE);
        this.fitSide();
        int max = Math.max(0, this.sideH - (this.bottom - areaTop - 2));
        this.sideScroll = Math.clamp(this.sideScroll, 0, max);
        g.enableScissor(this.sx, areaTop, this.sx + this.sw, this.bottom);
        int y = areaTop + 2 - (int) this.sideScroll;
        for (SideRow row : this.sideRows) {
            if (row == GAP) {
                g.fill(this.sx + 6, y + (this.sideGap / 2), this.sx + this.sw - 6, y + (this.sideGap / 2 + 1), Ui.LINE);
                y += this.sideGap;
                continue;
            }
            this.renderSideRow(g, row, y, areaTop, mouseX, mouseY);
            y += this.sideRow;
        }
        g.disableScissor();
        if (max > 0) {
            int track = this.bottom - areaTop;
            int bar = Math.max(10, track * track / this.sideH);
            int barY = areaTop + (int) ((track - bar) * (this.sideScroll / max));
            g.fill(this.sx + this.sw - 2, barY, this.sx + this.sw - 1, barY + bar, Ui.OUTLINE_GREY);
        }
    }

    private void renderLookup(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = this.sx + this.sw - 17;
        int y = this.top + 3;
        boolean hover = Ui.in(mouseX, mouseY, x, y, 14, 14);
        Ui.button(g, this.font, "", x, y, 14, 14, hover, true, this.lookup);
        Ui.border(g, x + 3, y + 3, 8, 7, Ui.WHITE);
        g.fill(x + 5, y + 5, x + 6, y + 6, Ui.WHITE);
        g.fill(x + 7, y + 5, x + 8, y + 6, Ui.WHITE);
        g.fill(x + 5, y + 7, x + 9, y + 8, Ui.WHITE);
        this.hit("lookup", x, y, 14, 14, b -> this.startCapture(null, null, true));
    }

    private void renderSideRow(GuiGraphicsExtractor g, SideRow row, int y, int areaTop, int mouseX, int mouseY) {
        boolean selected = row.tab() == this.tab && (row.view() == null || row.view() == this.listPage.view);
        boolean hover = Ui.in(mouseX, mouseY, this.sx + 2, y, this.sw - 4, this.sideRow) && mouseY >= areaTop && mouseY < this.bottom;
        if (selected) {
            g.fill(this.sx + 2, y, this.sx + this.sw - 2, y + this.sideRow, Ui.SELECTED);
            g.fill(this.sx + 2, y, this.sx + 4, y + this.sideRow, Ui.ACCENT);
        } else if (hover) {
            g.fill(this.sx + 2, y, this.sx + this.sw - 2, y + this.sideRow, Ui.HOVER);
        }
        String count = row.count();
        int countW = count.isEmpty() ? 0 : this.font.width(count) + 4;
        int color = selected ? Ui.WHITE : Ui.TEXT;
        if (row.tab() == null) {
            color = Ui.ACCENT;
        }
        g.text(this.font, Ui.trim(this.font, row.text(), this.sw - 14 - countW), this.sx + 8, y + 2, color);
        if (!count.isEmpty()) {
            g.text(this.font, count, this.sx + this.sw - 6 - this.font.width(count), y + 2, row.countColor());
        }
        this.hitClipped("side:" + row.id(), this.sx + 2, y, this.sw - 4, this.sideRow, areaTop, this.bottom, b -> this.sideClick(row, y));
    }

    private void sideClick(SideRow row, int y) {
        if (row.view() != null) {
            this.show(Tab.LIST);
            this.listPage.setView(row.view());
            this.rebuild();
        } else if (row.tab() != null) {
            this.show(row.tab());
            this.profilesPage.cancelRename();
            this.profilesPage.personal.close();
        } else if (row.id().equals("controller")) {
            this.openController();
        } else {
            this.profileMenu(y + this.sideRow);
        }
    }

    private void profileMenu(int y) {
        List<Popup.Entry> entries = new ArrayList<>();
        String active = this.state.profiles.active();
        for (Profiles.Profile p : this.state.profiles.list) {
            boolean current = p.name.equals(active);
            String label = (current ? "✔ " : "   ") + p.name;
            entries.add(new Popup.Entry(label, () -> this.useProfile(p.name), true, current ? Ui.ACCENT : Ui.WHITE));
        }
        entries.add(Popup.Entry.of(I18n.get("control_freak.profiles.manage"), () -> this.show(Tab.PROFILES)));
        this.popup(null, entries, this.sx + 6, y);
    }

    void popup(String title, List<Popup.Entry> entries, int x, int y) {
        this.popup = new Popup(this.font, title, entries, x, y, this.width, this.height);
    }

    void help(String title, String body) {
        this.popup = Popup.help(this.font, title, body, I18n.get("gui.done"), this.width, this.height);
    }

    void confirm(String question, Runnable yes) {
        this.confirm(question, I18n.get("control_freak.confirm.yes"), yes);
    }

    private void confirm(String question, String action, Runnable yes) {
        List<Popup.Entry> entries = List.of(new Popup.Entry(action, yes, true, Ui.RED), Popup.Entry.of(I18n.get("gui.cancel"), () -> {
        }));
        this.popup = Popup.centered(this.font, question, entries, this.width, this.height);
    }

    void resetMenu(int x, int y) {
        List<Popup.Entry> entries = new ArrayList<>();
        entries.add(Popup.Entry.of(I18n.get("control_freak.reset.pack"), () -> this.confirm(I18n.get("control_freak.confirm.reset_pack"), () -> this.resetAll(true))));
        entries.add(Popup.Entry.of(I18n.get("control_freak.reset.mod"), () -> this.confirm(I18n.get("control_freak.confirm.reset_mod"), () -> this.resetAll(false))));
        List<State.KeyEdit> moddedKeys = this.state.moddedKeyUnbinds();
        entries.add(new Popup.Entry(I18n.get("control_freak.reset.unbind_modded"), () -> {
            String question = I18n.get("control_freak.confirm.unbind_modded", moddedKeys.size());
            this.confirm(question, I18n.get("control_freak.menu.unbind"), () -> {
                int count = this.state.setMany(moddedKeys, false);
                this.status = I18n.get("control_freak.status.unbound", count);
                this.rebuild();
            });
        }, !moddedKeys.isEmpty(), Ui.RED));
        this.popup(null, entries, x, y - entries.size() * Popup.ROW - 8);
    }

    private void resetAll(boolean toPack) {
        this.status = I18n.get("control_freak.status.reset", this.state.resetAll(toPack));
        this.rebuild();
    }

    void undo() {
        int n = this.state.undo();
        this.status = n > 0 ? I18n.get("control_freak.status.undone", n) : "";
        this.smartPage.clear();
        this.profilesPage.personal.close();
        this.rebuild();
    }

    void useProfile(String name) {
        this.state.switchProfile(name, false);
        this.status = I18n.get("control_freak.status.profile", name);
        this.rebuild();
    }

    private void renderBottom(GuiGraphicsExtractor g) {
        int avail = this.undoButton.getX() - 10;
        boolean twoLines = !this.status.isEmpty();
        int y = twoLines ? this.height - 23 : this.height - 16;
        String stats = Ui.trim(this.font, this.statsText, avail);
        g.text(this.font, stats, 6, y, Ui.MUTED);
        int x = 6 + this.font.width(stats);
        if (!this.clashText.isEmpty() && x < avail - 20) {
            g.text(this.font, Ui.trim(this.font, this.clashText, avail - x), x, y, Ui.RED);
        }
        if (twoLines) {
            g.text(this.font, Ui.trim(this.font, this.status, avail), 6, y + 11, Ui.ACCENT);
        }
    }

    int para(GuiGraphicsExtractor g, String text, int x, int y, int w, int color, int maxY) {
        for (FormattedCharSequence line : this.font.split(FormattedText.of(text), Math.max(10, w))) {
            if (y + 9 > maxY) {
                break;
            }
            g.text(this.font, line, x, y, color);
            y += Ui.LINE_H;
        }
        return y;
    }

    int pair(GuiGraphicsExtractor g, String label, String value, int x, int y, int w, int color) {
        g.text(this.font, label, x, y, Ui.MUTED);
        int labelW = this.font.width(label) + 6;
        String v = Ui.trim(this.font, value, w - labelW);
        g.text(this.font, v, x + w - this.font.width(v), y, color);
        return y + 11;
    }

    int flat(GuiGraphicsExtractor g, String id, String label, int x, int y, int h, int mouseX, int mouseY, boolean active, Runnable run) {
        int w = this.font.width(label) + 12;
        Ui.button(g, this.font, label, x, y, w, h, Ui.in(mouseX, mouseY, x, y, w, h), active, false);
        if (active) {
            this.hit(id, x, y, w, h, b -> {
                if (b == 0) {
                    run.run();
                }
            });
        }
        return x + w + 3;
    }

    boolean capturing() {
        return this.listening != null || this.hotkeyFor != null || this.lookup;
    }

    void startCapture(Bind bind, Profiles.Profile profile, boolean lookup) {
        this.listening = bind;
        this.hotkeyFor = profile;
        this.lookup = lookup;
        this.pendingMod = -1;
        this.setFocused(null);
    }

    void stopCapture() {
        this.listening = null;
        this.hotkeyFor = null;
        this.lookup = false;
        this.pendingMod = -1;
    }

    String heldLabel() {
        if (!Keys.loader.modifiers()) {
            return I18n.get("control_freak.hint.modifiers_required");
        }
        return Keys.label(Keys.combo(InputConstants.getKey(Mc.keyEvent(this.pendingMod, this.pendingScan, 0)))) + " + …";
    }

    void deliver(Combo c) {
        Bind bind = this.listening;
        Profiles.Profile profile = this.hotkeyFor;
        boolean look = this.lookup;
        this.stopCapture();
        if (look) {
            if (!c.isNone()) {
                this.search.setValue("key:" + Query.norm(Keys.label(c)));
            }
        } else if (profile != null) {
            profile.hotkey = c;
            this.state.save();
        } else if (bind != null) {
            if (this.state.setKey(bind.id, c)) {
                this.status = I18n.get("control_freak.status.set", bind.name, Keys.label(c));
            }
            this.rebuild();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        return this.onKey(e.key(), Mc.scan(e), e.modifiers()) || super.keyPressed(e);
    }

    @Override
    public boolean keyReleased(KeyEvent e) {
        return this.onKeyUp(e.key(), Mc.scan(e)) || super.keyReleased(e);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        int button = Keys.button(e.button());
        if (this.clickOverlay(e.x(), e.y(), button)) {
            return true;
        }
        return super.mouseClicked(e, doubleClick) || this.clickHits(e.x(), e.y(), button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.popup == null) {
            this.onScroll(mouseX, scrollY);
        }
        return true;
    }

    private boolean onKey(int key, int scan, int mods) {
        if (this.popup != null) {
            if (key == InputConstants.KEY_ESCAPE) {
                this.popup = null;
            }
            return true;
        }
        if (this.capturing()) {
            this.captureKey(key, scan, mods);
            return true;
        }
        if (this.profilesPage.renaming && this.nameBox.isFocused()) {
            return this.profilesPage.renameKey(key);
        }
        if (this.tab == Tab.WHEELS && this.wheelsPage.typing != WheelsPage.Typing.NONE && this.wheelBox.isFocused()) {
            return this.wheelsPage.boxKey(key);
        }
        if (this.tab == Tab.TAP_HOLD && this.tapHoldPage.typing != TapHoldPage.Typing.NONE && this.wheelBox.isFocused()) {
            return this.tapHoldPage.boxKey(key);
        }
        if (key == InputConstants.KEY_Z && Ui.ctrlDown() && !this.search.isFocused()) {
            this.undo();
            return true;
        }
        if (key == InputConstants.KEY_F && Ui.ctrlDown()) {
            this.show(Tab.LIST);
            this.setFocused(this.search);
            this.search.setFocused(true);
            return true;
        }
        if (key == InputConstants.KEY_ESCAPE && this.search.isFocused() && !this.listPage.query.isEmpty()) {
            this.search.setValue("");
            return true;
        }
        return false;
    }

    private void captureKey(int key, int scan, int mods) {
        if (key == InputConstants.KEY_ESCAPE) {
            this.stopCapture();
        } else if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) {
            this.deliver(Combo.NONE);
        } else if (Keys.isModifierKey(key)) {
            this.pendingMod = key;
            this.pendingScan = scan;
        } else {
            if (!Keys.loader.modifiers() && (this.pendingMod >= 0 || Keys.modFromBits(mods) != Combo.NO_MOD)) {
                this.rejectUnsupportedModifiers();
                return;
            }
            int mod = Keys.fit(Keys.modFromBits(mods));
            this.deliver(Keys.combo(InputConstants.getKey(Mc.keyEvent(key, scan, mods))).withMod(mod));
        }
    }

    private boolean onKeyUp(int key, int scan) {
        if (this.capturing() && this.pendingMod == key) {
            this.deliver(Keys.combo(InputConstants.getKey(Mc.keyEvent(key, scan, 0))));
            return true;
        }
        return false;
    }

    private boolean clickOverlay(double mouseX, double mouseY, int button) {
        if (this.popup != null) {
            Popup.Entry e = this.popup.at(mouseX, mouseY);
            this.popup = null;
            if (e != null) {
                this.clickSound();
                e.run().run();
            }
            return true;
        }
        if (this.capturing()) {
            if (!Keys.loader.modifiers() && Keys.held() != Combo.NO_MOD) {
                this.rejectUnsupportedModifiers();
                return true;
            }
            this.deliver(Combo.mouse(button).withMod(Keys.fit(Keys.held())));
            return true;
        }
        return false;
    }

    private void rejectUnsupportedModifiers() {
        this.stopCapture();
        this.status = I18n.get("control_freak.status.modifiers_unsupported");
    }

    private boolean clickHits(double mouseX, double mouseY, int button) {
        this.setFocused(null);
        this.search.setFocused(false);
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (Ui.in(mouseX, mouseY, h.x(), h.y(), h.w(), h.h())) {
                this.clickSound();
                h.click().accept(button);
                return true;
            }
        }
        return false;
    }

    private void onScroll(double mouseX, double amount) {
        if (mouseX < this.sx + this.sw) {
            this.sideScroll = Math.max(0, this.sideScroll - amount * 12);
        } else {
            this.page.scroll(amount);
        }
    }

    private void clickSound() {
        this.minecraft.getSoundManager().play(Mc.clickSound());
    }

    Hit findHit(String id) {
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            if (this.hits.get(i).id().equals(id)) {
                return this.hits.get(i);
            }
        }
        return null;
    }

    boolean clickHit(String id, int button) {
        Hit h = this.findHit(id);
        if (h == null) {
            return false;
        }
        MouseButtonEvent e = new MouseButtonEvent(h.x() + h.w() / 2.0, h.y() + h.h() / 2.0, new MouseButtonInfo(Keys.sdlButton(button), 0));
        this.mouseClicked(e, false);
        this.mouseReleased(e);
        return true;
    }
}
