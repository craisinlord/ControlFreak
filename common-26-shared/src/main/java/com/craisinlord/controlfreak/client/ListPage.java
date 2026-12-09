package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.client.ControlFreakScreen.Tab;
import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Clashes;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Profiles;
import com.craisinlord.controlfreak.core.TapHolds;
import com.craisinlord.controlfreak.core.Wheels;
import com.craisinlord.controlfreak.core.Query;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class ListPage implements Page {
    enum View { ALL, NEW, PINNED, CLASHES, UNBOUND, CHANGED, HIDDEN }

    enum Group { CATEGORY, MOD, KEY }

    static final class Item {
        static final int HEADER = 0;
        static final int ROW = 1;
        static final int FOOTER = 2;
        final int kind;
        final String group;
        final String label;
        final Bind bind;
        final String category;
        int count;
        int clashCount;
        boolean open;
        int y;
        int h;

        Item(int kind, String group, String label, Bind bind, String category) {
            this.kind = kind;
            this.group = group;
            this.label = label;
            this.bind = bind;
            this.category = category;
        }
    }

    static final int HEAD_H = 16;
    static final int ROW_H = 18;
    static final String PINNED = "pinned";
    static final String UNBOUND = "k:";
    static final String ONCE = "k:once";
    static final String SOFT = "soft";

    private final ControlFreakScreen s;
    private final State state = State.I;
    View view = View.ALL;
    boolean sawNew;
    boolean showSoft;
    Group group = Group.CATEGORY;
    String query = "";
    private Query filter = Query.parse("");
    final List<Item> items = new ArrayList<>();
    private Map<String, List<Bind>> groups = Map.of();
    private final Set<String> tempClosed = new HashSet<>();
    double scroll;
    int contentH;
    Bind hovered;
    Bind selected;

    private Bind labelled;
    private String packLabel;
    private String modLabel;

    ListPage(ControlFreakScreen screen) {
        this.s = screen;
        try {
            this.group = Group.valueOf(this.state.groupBy);
        } catch (IllegalArgumentException e) {
            this.group = Group.CATEGORY;
        }
    }

    void setQuery(String text) {
        this.query = text;
        this.filter = Query.parse(text);
        this.scroll = 0;
        this.tempClosed.clear();
        this.rebuild();
    }

    void setView(View view) {
        if (view != this.view) {
            this.view = view;
            this.sawNew |= view == View.NEW;
            this.scroll = 0;
            this.tempClosed.clear();
        }
    }

    private boolean forced() {
        return !this.filter.isEmpty() || this.view != View.ALL;
    }

    void rebuild() {
        Profiles.Profile profile = this.state.profiles.current();
        Map<String, List<Bind>> groups = new LinkedHashMap<>();
        Map<String, String> labels = new HashMap<>();
        Map<String, String> cats = new HashMap<>();
        if (this.view == View.ALL && this.filter.isEmpty() && this.s.countPinned > 0) {
            List<Bind> pins = new ArrayList<>();
            for (String id : profile.pinned) {
                Bind b = this.state.bind(id);
                if (b != null && !this.s.hidden.contains(b)) {
                    pins.add(b);
                }
            }
            if (!pins.isEmpty()) {
                groups.put(PINNED, pins);
                labels.put(PINNED, I18n.get("control_freak.group.pinned"));
            }
        }
        for (Bind b : this.pool(profile)) {
            String key = this.groupKey(b);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
            labels.computeIfAbsent(key, k -> this.groupLabel(k, b));
            if (this.group == Group.CATEGORY) {
                cats.put(key, b.category);
            }
        }
        List<String> order = new ArrayList<>(groups.keySet());
        Comparator<String> pinnedFirst = Comparator.comparing(k -> !k.equals(PINNED));
        if (this.group == Group.MOD) {
            order.sort(pinnedFirst.thenComparing(k -> !k.equals("m:Minecraft")).thenComparing(k -> labels.get(k).toLowerCase()));
        } else if (this.group == Group.KEY) {
            Comparator<String> bySize = Comparator.comparing(k -> -groups.get(k).size());
            order.sort(pinnedFirst.thenComparing(k -> k.equals(UNBOUND)).thenComparing(k -> k.equals(ONCE)).thenComparing(bySize).thenComparing(labels::get));
            List<Bind> once = groups.get(ONCE);
            if (once != null) {
                once.sort(Comparator.comparing(b -> b.keyLabel));
            }
        }
        this.layoutItems(order, groups, labels, cats);
        this.groups = groups;
        this.labelled = null;
    }

    private List<Bind> pool(Profiles.Profile profile) {
        List<Bind> pool = new ArrayList<>();
        for (Bind b : this.state.binds()) {
            if (this.inView(b, profile) && this.filter.matches(b, this.state.catLabel(b.category))) {
                pool.add(b);
            }
        }
        if (this.view == View.PINNED) {
            pool.sort(Comparator.comparingInt(b -> profile.pinned.indexOf(b.id)));
        }
        return pool;
    }

    private boolean inView(Bind b, Profiles.Profile profile) {
        boolean hidden = this.s.hidden.contains(b);
        return switch (this.view) {
            case ALL -> !hidden;
            case NEW -> this.state.fresh.contains(b.id);
            case PINNED -> profile.pinned.contains(b.id);
            case CLASHES -> this.s.clashes.containsKey(b) || (this.showSoft && this.s.soft.containsKey(b));
            case UNBOUND -> b.current.isNone() && !hidden;
            case CHANGED -> this.s.changed.contains(b);
            case HIDDEN -> hidden;
        };
    }

    private String groupKey(Bind b) {
        return switch (this.group) {
            case MOD -> "m:" + b.modName;
            case KEY -> this.state.managed(b) ? "v:" + b.keyLabel : this.keyGroup(b.current);
            case CATEGORY -> "c:" + b.category;
        };
    }

    private String keyGroup(Combo key) {
        if (key.isNone()) {
            return UNBOUND;
        }
        return this.s.byCombo.get(key).size() > 1 ? "k:" + key.save() : ONCE;
    }

    private String groupLabel(String key, Bind b) {
        if (this.group == Group.MOD) {
            return b.modName;
        }
        if (this.group == Group.CATEGORY) {
            return this.state.catLabel(b.category);
        }
        if (key.equals(UNBOUND)) {
            return I18n.get("control_freak.group.unbound");
        }
        if (key.equals(ONCE)) {
            return I18n.get("control_freak.group.once");
        }
        if (key.startsWith("v:")) {
            return b.keyLabel;
        }
        return I18n.get("control_freak.group.shared", b.keyLabel);
    }

    private void layoutItems(List<String> order, Map<String, List<Bind>> groups, Map<String, String> labels, Map<String, String> cats) {
        boolean forced = this.forced();
        this.items.clear();
        int y = 0;
        for (String key : order) {
            List<Bind> list = groups.get(key);
            Item head = new Item(Item.HEADER, key, labels.get(key), null, cats.get(key));
            head.count = list.size();
            for (Bind b : list) {
                if (this.s.clashes.containsKey(b)) {
                    head.clashCount++;
                }
            }
            head.open = forced ? !this.tempClosed.contains(key) : this.state.openGroups.contains(key);
            y = this.place(head, y, HEAD_H);
            if (head.open) {
                for (Bind b : list) {
                    y = this.place(new Item(Item.ROW, key, b.name, b, b.category), y, ROW_H);
                }
            }
        }
        int softOnly = 0;
        if (this.view == View.CLASHES) {
            for (Bind b : this.s.soft.keySet()) {
                if (!this.s.clashes.containsKey(b)) {
                    softOnly++;
                }
            }
        }
        if (softOnly > 0) {
            Item toggle = new Item(Item.FOOTER, SOFT, I18n.get(this.showSoft ? "control_freak.soft.hide" : "control_freak.soft.show", softOnly), null, null);
            y = this.place(toggle, y + 4, HEAD_H);
        }
        String groupName = I18n.get("control_freak.group." + this.group.name().toLowerCase());
        Item foot = new Item(Item.FOOTER, "", I18n.get("control_freak.group_by", groupName), null, null);
        this.place(foot, y + 4, HEAD_H);
        this.contentH = y + 4 + HEAD_H;
        this.scroll = Mth.clamp(this.scroll, 0, this.maxScroll());
    }

    private int place(Item item, int y, int h) {
        item.y = y;
        item.h = h;
        this.items.add(item);
        return y + h;
    }

    private int maxScroll() {
        return Math.max(0, this.contentH - (this.s.bottom - this.s.top));
    }

    @Override
    public void scroll(double amount) {
        this.scroll = Mth.clamp(this.scroll - amount * ROW_H * 2, 0, this.maxScroll());
    }

    int keyW() {
        return Mth.clamp((int) (this.s.mw * 0.32), 56, 100);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Font font = this.s.font();
        int lx = this.s.mx;
        int ly = this.s.top;
        int lw = this.s.mw;
        int listH = this.s.bottom - this.s.top;
        this.hovered = null;
        boolean bar = this.contentH > listH;
        int rx = lx + 3;
        int rw = lw - 6 - (bar ? 4 : 0);
        g.enableScissor(lx, ly, lx + lw, ly + listH);
        Item sticky = this.stickyHeader();
        int sy = ly;
        if (sticky != null) {
            for (int i = this.items.indexOf(sticky) + 1; i < this.items.size(); i++) {
                Item next = this.items.get(i);
                if (next.kind != Item.ROW) {
                    int nextY = ly + next.y - (int) this.scroll;
                    sy = Math.min(ly, nextY - HEAD_H);
                    break;
                }
            }
        }
        int top = sticky != null ? Math.max(ly, sy + HEAD_H) : ly;
        g.enableScissor(lx, top, lx + lw, ly + listH);
        for (Item item : this.items) {
            int y = ly + item.y - (int) this.scroll;
            if (y + item.h >= top && y <= ly + listH) {
                this.drawItem(g, item, rx, y, rw, mouseX, mouseY, top, ly + listH);
            }
        }
        g.disableScissor();
        if (sticky != null) {
            g.fill(lx, sy, lx + lw, sy + HEAD_H, Ui.STICKY);
            this.drawItem(g, sticky, rx, sy, rw, mouseX, mouseY, ly, ly + listH);
            g.fill(lx, sy + HEAD_H, lx + lw, sy + HEAD_H + 1, Ui.LINE);
        }
        if (this.items.stream().allMatch(i -> i.kind == Item.FOOTER)) {
            String empty = I18n.get(this.query.isEmpty() ? "control_freak.list.empty" : "control_freak.list.no_match");
            g.centeredText(font, empty, lx + lw / 2, ly + this.items.get(this.items.size() - 1).y + HEAD_H + 10, Ui.MUTED);
        }
        g.disableScissor();
        if (bar) {
            int size = Math.max(12, listH * listH / this.contentH);
            int barY = ly + (int) ((listH - size) * (this.scroll / (this.contentH - listH)));
            g.fill(lx + lw - 3, ly, lx + lw - 1, ly + listH, Ui.SELECTED);
            g.fill(lx + lw - 3, barY, lx + lw - 1, barY + size, Ui.THUMB);
        }
    }

    Item stickyHeader() {
        Item last = null;
        for (Item item : this.items) {
            if (item.kind == Item.HEADER) {
                last = item;
            }
            if (item.y + item.h > this.scroll) {
                if (item.kind == Item.ROW && last != null && last.y < this.scroll) {
                    return last;
                }
                return null;
            }
        }
        return null;
    }

    private void drawItem(GuiGraphicsExtractor g, Item item, int rx, int y, int rw, int mouseX, int mouseY, int clipTop, int clipBottom) {
        boolean inArea = mouseY >= clipTop && mouseY < clipBottom;
        if (item.kind == Item.HEADER) {
            this.drawHeader(g, item, rx, y, rw, mouseX, mouseY, inArea, clipTop, clipBottom);
        } else if (item.kind == Item.ROW) {
            this.drawRow(g, item.bind, rx, y, rw, mouseX, mouseY, inArea, clipTop, clipBottom);
        } else {
            this.drawFooter(g, item, rx, y, mouseX, mouseY, inArea, clipTop, clipBottom);
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, Item item, int rx, int y, int rw, int mouseX, int mouseY, boolean inArea, int clipTop, int clipBottom) {
        Font font = this.s.font();
        boolean hover = inArea && Ui.in(mouseX, mouseY, rx, y, rw, HEAD_H);
        g.fill(rx, y + 1, rx + rw, y + HEAD_H - 1, hover ? Ui.TINT_HOVER : Ui.TINT);
        g.text(font, item.open ? "▾" : "▸", rx + 4, y + 4, Ui.ARROW);
        String count = String.valueOf(item.count);
        int right = rx + rw - 5 - font.width(count);
        g.text(font, count, right, y + 4, Ui.MUTED);
        if (item.clashCount > 0) {
            String badge = I18n.get(item.clashCount == 1 ? "control_freak.badge.clash" : "control_freak.badge.clashes", item.clashCount);
            right -= font.width(badge) + 8;
            g.text(font, badge, right, y + 4, Ui.RED);
        }
        g.text(font, Ui.trim(font, item.label, right - (rx + 14) - 6), rx + 14, y + 4, Ui.WHITE);
        this.s.hitClipped("head:" + item.group, rx, y, rw, HEAD_H, clipTop, clipBottom, b -> {
            if (b == 1) {
                this.headerMenu(item, mouseX, mouseY);
            } else if (Ui.shiftDown()) {
                this.toggleAll(!item.open);
            } else {
                this.toggle(item.group, !item.open);
            }
        });
    }

    private void drawRow(GuiGraphicsExtractor g, Bind b, int rx, int y, int rw, int mouseX, int mouseY, boolean inArea, int clipTop, int clipBottom) {
        Font font = this.s.font();
        boolean hover = inArea && Ui.in(mouseX, mouseY, rx, y, rw, ROW_H);
        if (hover) {
            this.hovered = b;
        }
        if (b == this.selected) {
            g.fill(rx, y, rx + rw, y + ROW_H, Ui.TINT);
            g.fill(rx, y, rx + 1, y + ROW_H, Ui.ACCENT);
        }
        if (hover) {
            g.fill(rx, y, rx + rw, y + ROW_H, Ui.HOVER);
        }
        int keyW = this.keyW();
        int resetX = rx + rw - 13;
        int bx = resetX - 3 - keyW;
        if (this.state.profiles.onlyHere(b.id)) {
            g.fill(rx + 6, y + 8, rx + 9, y + 11, Ui.ACCENT);
        }
        boolean clash = this.s.clashes.containsKey(b);
        boolean soft = !clash && this.view == View.CLASHES && this.s.soft.containsKey(b);
        g.text(font, Ui.trim(font, b.name, bx - (rx + 14) - 4), rx + 14, y + 5, Ui.WHITE);
        this.s.hitClipped("row:" + b.id, rx, y, rw, ROW_H, clipTop, clipBottom, k -> {
            if (k == 1) {
                this.bindMenu(b, mouseX, mouseY);
            } else {
                this.selected = b;
            }
        });

        boolean keyHover = hover && Ui.in(mouseX, mouseY, bx, y + 2, keyW, ROW_H - 4);
        boolean listen = b == this.s.listening;
        int fill = Ui.SHADE;
        if (listen) {
            fill = Ui.ACTIVE;
        } else if (keyHover) {
            fill = Ui.RAISED;
        }
        int outline = Ui.OUTLINE;
        if (clash) {
            outline = Ui.OUTLINE_CLASH;
        } else if (soft) {
            outline = Ui.OUTLINE_SOFT_CLASH;
        } else if (keyHover) {
            outline = Ui.OUTLINE_HOVER;
        }
        g.fill(bx, y + 2, bx + keyW, y + ROW_H - 2, fill);
        Ui.border(g, bx, y + 2, keyW, ROW_H - 4, outline);
        String label;
        int color;
        if (listen) {
            label = "> " + (this.s.pendingMod >= 0 ? this.s.heldLabel() : b.keyLabel) + " <";
            color = Ui.YELLOW;
        } else if (this.state.managed(b)) {
            label = b.keyLabel;
            color = Ui.ACCENT;
        } else if (b.current.isNone()) {
            label = I18n.get("control_freak.key.none");
            color = clash ? Ui.RED : Ui.DIM;
        } else {
            label = b.keyLabel;
            color = clash ? Ui.RED : soft ? Ui.AMBER : Ui.WHITE;
        }
        if (b.behaviour != Bind.Behaviour.NORMAL) {
            label += " · " + I18n.get("control_freak.behaviour.tag." + b.behaviour.name().toLowerCase(java.util.Locale.ROOT));
        }
        String t = Ui.trim(font, label, keyW - 6);
        g.text(font, t, bx + (keyW - font.width(t)) / 2, y + 5, color);
        this.s.hitClipped("key:" + b.id, bx, y + 2, keyW, ROW_H - 4, clipTop, clipBottom, k -> {
            if (k == 1) {
                this.bindMenu(b, mouseX, mouseY);
            } else {
                this.selected = b;
                this.s.startCapture(b, null, false);
            }
        });

        if (this.s.changed.contains(b)) {
            boolean resetHover = hover && Ui.in(mouseX, mouseY, resetX, y + 2, 12, ROW_H - 4);
            Ui.scaledText(g, font, "↺", resetX + 1, y + 3, 1.5f, resetHover ? Ui.WHITE : Ui.YELLOW);
            this.s.hitClipped("reset:" + b.id, resetX, y + 2, 12, ROW_H - 4, clipTop, clipBottom, k -> {
                this.state.setKey(b.id, this.state.packKey(b));
                this.s.rebuild();
            });
        }
    }

    private void drawFooter(GuiGraphicsExtractor g, Item item, int rx, int y, int mouseX, int mouseY, boolean inArea, int clipTop, int clipBottom) {
        Font font = this.s.font();
        int w = font.width(item.label) + 10;
        boolean hover = inArea && Ui.in(mouseX, mouseY, rx, y, w, HEAD_H);
        g.text(font, item.label, rx + 4, y + 4, hover ? Ui.WHITE : Ui.MUTED);
        if (item.group.equals(SOFT)) {
            this.s.hitClipped("soft", rx, y, w, HEAD_H, clipTop, clipBottom, k -> {
                this.showSoft = !this.showSoft;
                this.rebuild();
            });
            return;
        }
        this.s.hitClipped("groupby", rx, y, w, HEAD_H, clipTop, clipBottom, k -> {
            List<Popup.Entry> entries = new ArrayList<>();
            for (Group gr : Group.values()) {
                String name = I18n.get("control_freak.group." + gr.name().toLowerCase());
                entries.add(new Popup.Entry(name, () -> this.setGroup(gr), true, gr == this.group ? Ui.ACCENT : Ui.WHITE));
            }
            this.s.popup(I18n.get("control_freak.group_by.title"), entries, rx, y - 50);
        });
    }

    void tooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Bind b = this.hovered;
        int nameRight = this.s.mx + this.s.mw - this.keyW() - 18;
        if (b == null || mouseX >= nameRight) {
            return;
        }
        Font font = this.s.font();
        List<Bind> with = this.s.clashes.get(b);
        List<Bind> softWith = this.s.soft.get(b);
        boolean cut = font.width(b.name) > nameRight - (this.s.mx + 14) - 4;
        if (with == null && softWith == null && !cut) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(b.name));
        lines.add(Component.literal(b.modName).withStyle(ChatFormatting.GRAY));
        if (with != null) {
            for (Bind o : with) {
                lines.add(Component.translatable("control_freak.details.clash_with", o.name).withStyle(ChatFormatting.RED));
            }
        }
        if (softWith != null) {
            for (Bind o : softWith) {
                lines.add(Component.literal(this.softLine(b, o)).withStyle(ChatFormatting.GOLD));
            }
        }
        g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    @Override
    public void details(GuiGraphicsExtractor g, int x, int y, int w, int maxY) {
        Bind b = this.hovered != null ? this.hovered : this.selected;
        if (b == null) {
            y = this.s.para(g, I18n.get("control_freak.details.help"), x, y, w, Ui.MUTED, maxY);
            this.s.para(g, I18n.get("control_freak.details.search"), x, y + 6, w, Ui.DIM, maxY);
            return;
        }
        if (b != this.labelled) {
            this.labelled = b;
            this.packLabel = Keys.label(this.state.packKey(b));
            this.modLabel = Keys.label(b.modDefault);
        }
        y = this.s.para(g, b.name, x, y, w, Ui.WHITE, maxY);
        y = this.s.para(g, b.modName, x, y, w, Ui.MUTED, maxY) + 6;
        List<Bind> with = this.s.clashes.get(b);
        y = this.s.pair(g, I18n.get("control_freak.details.key"), b.keyLabel, x, y, w, with != null ? Ui.RED : Ui.WHITE);
        int behaviourY = y;
        y = this.s.pair(g, I18n.get("control_freak.details.behaviour"), I18n.get("control_freak.behaviour." + b.behaviour.name().toLowerCase(java.util.Locale.ROOT)), x, y, w, Ui.WHITE);
        int behaviourClickY = behaviourY;
        this.s.hit("details:behaviour", x, behaviourClickY, w, 12, button -> this.behaviourMenu(b, x + 8, behaviourClickY));
        int firesY = y;
        y = this.s.pair(g, I18n.get("control_freak.details.fires_on"), I18n.get(b.held ? "control_freak.fires.hold" : "control_freak.fires.press"), x, y, w, Ui.WHITE);
        this.s.hit("details:fires", x, firesY, w, 12, button -> {
            if (b.held) {
                this.firePress(b);
            } else if (!this.state.managed(b) && !b.current.isNone()) {
                this.fireHold(b);
            }
        });
        y = this.s.pair(g, I18n.get("control_freak.details.pack"), this.packLabel, x, y, w, Ui.WHITE);
        y = this.s.pair(g, I18n.get("control_freak.details.mod"), this.modLabel, x, y, w, Ui.WHITE);
        String works = I18n.get("control_freak.details.works", b.placeLabel);
        if (b.guess != null) {
            String where = I18n.get("control_freak.place." + b.guess.place().name().toLowerCase(java.util.Locale.ROOT));
            works = I18n.get("control_freak.details.works_guess", where, I18n.get("control_freak.guess." + b.guess.from().name().toLowerCase(java.util.Locale.ROOT)));
        }
        y = this.s.para(g, works, x, y, w, Ui.MUTED, maxY) + 6;
        if (this.state.profiles.onlyHere(b.id)) {
            y = this.s.para(g, I18n.get("control_freak.details.only_here", this.state.profiles.active()), x, y, w, Ui.ACCENT, maxY) + 4;
        }
        y = this.s.para(g, I18n.get("control_freak.details.shares"), x, y, w, Ui.MUTED, maxY);
        List<Bind> same = b.current.isNone() ? List.of() : this.s.byCombo.getOrDefault(b.current, List.of());
        boolean alone = true;
        for (Bind o : same) {
            if (o == b) {
                continue;
            }
            alone = false;
            boolean real = with != null && with.contains(o);
            List<Bind> softWith = this.s.soft.get(b);
            boolean soft = !real && softWith != null && softWith.contains(o);
            String line = real ? o.name : soft ? this.softLine(b, o) : o.name + " " + I18n.get("control_freak.details.no_clash");
            y = this.s.para(g, line, x + 4, y, w - 4, real ? Ui.RED : soft ? Ui.AMBER : Ui.MUTED, maxY);
        }
        if (alone) {
            y = this.s.para(g, I18n.get("control_freak.details.nothing"), x + 4, y, w - 4, Ui.DIM, maxY);
        }
        this.s.para(g, I18n.get("control_freak.details.right_click"), x, Math.max(y + 6, maxY - 22), w, Ui.DIM, maxY);
    }

    void setGroup(Group gr) {
        this.group = gr;
        this.state.groupBy = gr.name();
        this.scroll = 0;
        this.state.save();
        this.rebuild();
    }

    private void setOpen(String key, boolean open) {
        if (this.forced()) {
            if (open) {
                this.tempClosed.remove(key);
            } else {
                this.tempClosed.add(key);
            }
        } else if (open) {
            this.state.openGroups.add(key);
        } else {
            this.state.openGroups.remove(key);
        }
    }

    void toggle(String key, boolean open) {
        this.setOpen(key, open);
        this.state.save();
        this.rebuild();
    }

    void toggleAll(boolean open) {
        for (Item item : this.items) {
            if (item.kind == Item.HEADER) {
                this.setOpen(item.group, open);
            }
        }
        this.state.save();
        this.rebuild();
    }

    void scrollTo(Bind b) {
        for (Item item : this.items) {
            if (item.bind == b) {
                int listH = this.s.bottom - this.s.top;
                this.scroll = Mth.clamp(item.y - listH / 3.0, 0, Math.max(0, this.contentH - listH));
                return;
            }
        }
    }

    void headerMenu(Item header, int x, int y) {
        List<Popup.Entry> entries = new ArrayList<>();
        entries.add(Popup.Entry.of(I18n.get("control_freak.menu.collapse_others"), () -> {
            this.toggleAll(false);
            this.toggle(header.group, true);
        }));
        String openKey = header.open ? "control_freak.menu.collapse" : "control_freak.menu.expand";
        entries.add(Popup.Entry.of(I18n.get(openKey), () -> this.toggle(header.group, !header.open)));
        if (header.category != null) {
            Profiles.Profile p = this.state.profiles.current();
            boolean hidden = p.hiddenCats.contains(header.category);
            String hideKey = hidden ? "control_freak.menu.show_category" : "control_freak.menu.hide_category";
            entries.add(Popup.Entry.of(I18n.get(hideKey), () -> {
                if (hidden) {
                    p.hiddenCats.remove(header.category);
                } else {
                    p.hiddenCats.add(header.category);
                }
                this.state.save();
                this.s.rebuild();
            }));
        }
        List<Bind> binds = List.copyOf(this.groups.getOrDefault(header.group, List.of()));
        entries.add(Popup.Entry.of(I18n.get("control_freak.menu.reset_group_pack"), () -> {
            List<State.KeyEdit> sets = new ArrayList<>();
            binds.forEach(b -> sets.add(new State.KeyEdit(b.id, this.state.packKey(b))));
            this.s.status = I18n.get("control_freak.status.reset", this.state.setMany(sets, false));
            this.s.rebuild();
        }));
        String reset = I18n.get("control_freak.confirm.reset_group_mod", binds.size(), header.label);
        entries.add(Popup.Entry.of(I18n.get("control_freak.menu.reset_group_mod"), () -> this.s.confirm(reset, () -> this.resetGroup(binds))));
        String question = I18n.get("control_freak.confirm.unbind", binds.size(), header.label);
        entries.add(new Popup.Entry(I18n.get("control_freak.menu.unbind_all"), () -> this.s.confirm(question, () -> {
            List<State.KeyEdit> sets = new ArrayList<>();
            binds.forEach(b -> sets.add(new State.KeyEdit(b.id, Combo.NONE)));
            this.s.status = I18n.get("control_freak.status.unbound", this.state.setMany(sets, false));
            this.s.rebuild();
        }), true, Ui.RED));
        this.s.popup(header.label, entries, x, y);
    }

    void resetGroup(List<Bind> binds) {
        List<State.KeyEdit> sets = new ArrayList<>();
        binds.forEach(b -> sets.add(new State.KeyEdit(b.id, b.modDefault)));
        this.s.status = I18n.get("control_freak.status.reset", this.state.setMany(sets, false));
        this.s.rebuild();
    }

    void bindMenu(Bind b, int x, int y) {
        Profiles.Profile p = this.state.profiles.current();
        List<Popup.Entry> entries = new ArrayList<>();
        boolean pinned = p.pinned.contains(b.id);
        entries.add(Popup.Entry.of(I18n.get(pinned ? "control_freak.menu.unpin" : "control_freak.menu.pin"), () -> {
            if (pinned) {
                p.pinned.remove(b.id);
            } else {
                p.pinned.add(b.id);
            }
            this.state.save();
            this.s.rebuild();
        }));
        boolean hidden = p.hidden.contains(b.id);
        entries.add(Popup.Entry.of(I18n.get(hidden ? "control_freak.menu.unhide" : "control_freak.menu.hide"), () -> {
            if (hidden) {
                p.hidden.remove(b.id);
            } else {
                p.hidden.add(b.id);
            }
            this.state.save();
            this.s.rebuild();
        }));
        Combo mine = this.state.personalKey(b);
        if (mine != null) {
            entries.add(this.setEntry(I18n.get("control_freak.menu.reset_personal", Keys.label(mine)), b, mine, !b.current.equals(mine)));
        }
        Combo pack = this.state.packKey(b);
        entries.add(this.setEntry(I18n.get("control_freak.menu.reset_pack", Keys.label(pack)), b, pack, !b.current.equals(pack)));
        entries.add(this.setEntry(I18n.get("control_freak.menu.reset_mod", Keys.label(b.modDefault)), b, b.modDefault, !b.current.equals(b.modDefault)));
        entries.add(this.setEntry(I18n.get("control_freak.menu.unbind"), b, Combo.NONE, !b.current.isNone()));
        entries.add(Popup.Entry.of(I18n.get("control_freak.menu.behaviour"), () -> this.behaviourMenu(b, x, y)));
        if (!this.state.managed(b) && !b.current.isNone()) {
            entries.add(new Popup.Entry(I18n.get("control_freak.menu.fire_hold"), () -> this.fireHold(b), this.state.tapHolds.freeSlot() > 0, Ui.ACCENT));
        } else if (b.held) {
            entries.add(Popup.Entry.of(I18n.get("control_freak.menu.fire_press"), () -> this.firePress(b)));
        }
        if (!this.state.managed(b)) {
            List<Popup.Entry> wheelEntries = new ArrayList<>();
            for (Wheels.Wheel wheel : this.state.wheels.list) {
                Wheels.Notch target = wheel.pages.stream().flatMap(List::stream).filter(Wheels.Notch::isEmpty).findFirst().orElse(null);
                wheelEntries.add(new Popup.Entry(wheel.name, () -> this.addToWheel(b, target), target != null, Ui.WHITE));
            }
            wheelEntries.add(new Popup.Entry(I18n.get("control_freak.wheels.new"), () -> this.addToNewWheel(b), this.state.wheels.freeSlot() > 0, Ui.ACCENT));
            entries.add(Popup.Entry.of(I18n.get("control_freak.menu.add_wheel"), () -> this.s.popup(I18n.get("control_freak.menu.add_wheel"), wheelEntries, x, y)));
        }
        List<Bind> with = this.s.clashes.get(b);
        if (with != null) {
            for (Bind o : with) {
                entries.add(new Popup.Entry(I18n.get("control_freak.menu.fine", o.name), () -> this.setFine(Clashes.pair(b.id, o.id), true), true, Ui.YELLOW));
            }
        }
        List<Bind> softWith = this.s.soft.get(b);
        if (softWith != null) {
            for (Bind o : softWith) {
                entries.add(new Popup.Entry(I18n.get("control_freak.menu.real", o.name), () -> this.setReal(Clashes.pair(b.id, o.id), true), true, Ui.RED));
                entries.add(new Popup.Entry(I18n.get("control_freak.menu.fine", o.name), () -> this.setFine(Clashes.pair(b.id, o.id), true), true, Ui.YELLOW));
            }
        }
        for (String pair : new ArrayList<>(this.state.real)) {
            String[] ids = pair.split("\\|");
            if (ids.length != 2 || !(ids[0].equals(b.id) || ids[1].equals(b.id))) {
                continue;
            }
            Bind o = this.state.bind(ids[0].equals(b.id) ? ids[1] : ids[0]);
            if (o != null) {
                entries.add(Popup.Entry.of(I18n.get("control_freak.menu.not_real", o.name), () -> this.setReal(pair, false)));
            }
        }
        for (String pair : new ArrayList<>(this.state.fine)) {
            String[] ids = pair.split("\\|");
            if (ids.length != 2 || !(ids[0].equals(b.id) || ids[1].equals(b.id))) {
                continue;
            }
            Bind o = this.state.bind(ids[0].equals(b.id) ? ids[1] : ids[0]);
            if (o != null) {
                entries.add(Popup.Entry.of(I18n.get("control_freak.menu.not_fine", o.name), () -> this.setFine(pair, false)));
            }
        }
        entries.add(new Popup.Entry(I18n.get("control_freak.menu.show_keyboard"), () -> {
            this.s.keyboardPage.showKey(b.current);
            this.s.show(Tab.KEYBOARD);
        }, !b.current.isNone(), Ui.WHITE));
        this.s.popup(b.name, entries, x, y);
    }

    private void behaviourMenu(Bind bind, int x, int y) {
        List<Popup.Entry> entries = new ArrayList<>();
        for (Bind.Behaviour behaviour : Bind.Behaviour.values()) {
            if (behaviour == Bind.Behaviour.TOGGLE && (bind.id.equals("key.attack") || bind.id.equals("key.use"))) {
                continue;
            }
            if (behaviour == Bind.Behaviour.PRESS_RELEASE && !bind.held) {
                continue;
            }
            entries.add(new Popup.Entry(I18n.get("control_freak.behaviour." + behaviour.name().toLowerCase(java.util.Locale.ROOT)), () -> {
                this.state.setBehaviour(bind.id, behaviour);
                this.s.rebuild();
            }, true, bind.behaviour == behaviour ? Ui.ACCENT : Ui.WHITE));
        }
        this.s.popup(I18n.get("control_freak.menu.behaviour"), entries, x, y);
    }

    private void addToWheel(Bind bind, Wheels.Notch notch) {
        if (notch == null) {
            return;
        }
        this.removeManaged(bind.id);
        notch.binds.add(bind.id);
        this.state.setKey(bind.id, Combo.NONE);
        this.state.save();
        this.state.refresh();
        this.s.rebuild();
    }

    private void addToNewWheel(Bind bind) {
        Wheels.Wheel wheel = this.state.newWheel(I18n.get("control_freak.wheels.default_name"));
        if (wheel != null) {
            this.addToWheel(bind, wheel.page(0).get(0));
        }
    }

    private void removeManaged(String id) {
        this.state.wheels.list.forEach(w -> w.pages.forEach(p -> p.forEach(n -> n.binds.remove(id))));
        this.state.tapHolds.list.forEach(k -> {
            k.tap.remove(id);
            k.hold.remove(id);
        });
    }

    private void fireHold(Bind bind) {
        if (bind.current.isNone()) {
            return;
        }
        TapHolds.Key key = this.state.tapHolds.list.stream().filter(k -> Keys.current(ControlFreak.TAP_HOLD[k.slot - 1]).equals(bind.current)).findFirst().orElse(null);
        if (key == null) {
            key = this.state.newTapHold(I18n.get("control_freak.taphold.default_name"));
            if (key == null) {
                return;
            }
            this.state.setKey(TapHolds.id(key.slot), bind.current);
        }
        Combo trigger = bind.current;
        for (Bind other : this.state.binds()) {
            if (other != bind && other.current.equals(trigger) && !other.current.isNone() && !this.state.managed(other)) {
                key.tap.add(other.id);
                this.state.setKey(other.id, Combo.NONE);
            }
        }
        this.removeManaged(bind.id);
        key.hold.add(bind.id);
        this.state.setKey(bind.id, Combo.NONE);
        this.state.save();
        this.s.rebuild();
    }

    private void firePress(Bind bind) {
        TapHolds.Key key = this.state.tapHolds.list.stream().filter(k -> k.hold.contains(bind.id)).findFirst().orElse(null);
        if (key == null) {
            return;
        }
        Combo combo = Keys.current(ControlFreak.TAP_HOLD[key.slot - 1]);
        this.state.setBehaviour(bind.id, Bind.Behaviour.NORMAL);
        key.hold.remove(bind.id);
        key.tap.remove(bind.id);
        for (String id : List.copyOf(key.tap)) {
            this.state.setKey(id, combo);
            key.tap.remove(id);
        }
        this.state.setKey(bind.id, combo);
        if (key.isEmpty()) {
            this.state.deleteTapHold(key.slot);
        }
        this.s.rebuild();
    }

    private Popup.Entry setEntry(String label, Bind b, Combo to, boolean enabled) {
        return new Popup.Entry(label, () -> {
            this.state.setKey(b.id, to);
            this.s.rebuild();
        }, enabled, Ui.WHITE);
    }

    private String softLine(Bind b, Bind o) {
        Clashes.Why why = this.s.found.why(b, o);
        String reason = why == null ? "" : I18n.get("control_freak.soft." + why.name().toLowerCase(java.util.Locale.ROOT));
        return I18n.get("control_freak.details.soft_with", o.name, reason);
    }

    private void setReal(String pair, boolean real) {
        if (real) {
            this.state.real.add(pair);
        } else {
            this.state.real.remove(pair);
        }
        this.state.save();
        this.s.rebuild();
    }

    private void setFine(String pair, boolean fine) {
        if (fine) {
            this.state.fine.add(pair);
        } else {
            this.state.fine.remove(pair);
        }
        this.state.save();
        this.s.rebuild();
    }
}
