package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Clashes;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Layout;
import com.craisinlord.controlfreak.core.PackRules;
import com.craisinlord.controlfreak.core.Personal;
import com.craisinlord.controlfreak.core.Profiles;
import com.craisinlord.controlfreak.core.Smart;
import com.craisinlord.controlfreak.core.Undo;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class State {
    public static final State I = new State();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Pack {
        public final Map<String, Combo> keys = new LinkedHashMap<>();
        public final List<String> startOpen = new ArrayList<>();
        public final List<String> startHidden = new ArrayList<>();
        public final List<String> startHiddenCats = new ArrayList<>();
        public final List<String> startPinned = new ArrayList<>();
        public final Map<String, String> rename = new LinkedHashMap<>();
        public final List<String> fine = new ArrayList<>();
        public final Map<String, Smart.Kind> kinds = new LinkedHashMap<>();
        public final List<Map<String, List<String>>> shares = new ArrayList<>();
        // false: players' personal defaults are not put on by themselves in this pack
        public boolean personalDefaults = true;
        public boolean exists;

        public List<List<List<String>>> shareGroups() {
            List<List<List<String>>> out = new ArrayList<>();
            this.shares.forEach(g -> out.add(new ArrayList<>(g.values())));
            return out;
        }
    }

    public record KeyEdit(String id, Combo combo) {
    }

    public final Profiles profiles = new Profiles();
    public final Set<String> fine = new LinkedHashSet<>();
    public final Set<String> userSet = new LinkedHashSet<>();
    // every bind id we have seen, and the ones that showed up since the player last looked
    public final Set<String> known = new LinkedHashSet<>();
    public final Set<String> fresh = new LinkedHashSet<>();
    public final Set<String> openGroups = new LinkedHashSet<>();
    public final Map<String, Combo> appliedPack = new LinkedHashMap<>();
    public final Map<String, Combo> appliedPersonal = new LinkedHashMap<>();
    public Personal.Data personal = new Personal.Data();
    public boolean personalExists;
    // this instance follows the personal file; off for instances made before the file existed
    public boolean personalLinked;
    public final Undo undo = new Undo();
    public Pack pack = new Pack();
    public String groupBy = "CATEGORY";
    public String layoutName = "auto";
    public boolean numpad = true;
    private Layout layoutCache;
    // player asked for the vanilla screen back
    public boolean handBack;
    public boolean loaded;
    private final Map<String, KeyMapping> maps = new LinkedHashMap<>();
    private final List<Bind> binds = new ArrayList<>();
    private final Map<String, Bind> byId = new LinkedHashMap<>();
    private Map<Bind, List<Bind>> clashCache;
    private int dirtyTicks = -1;

    public final Profiles.Access live = new Profiles.Access() {
        @Override
        public Combo get(String id) {
            KeyMapping k = State.this.maps.get(id);
            return k == null ? null : Keys.current(k);
        }

        @Override
        public void set(String id, Combo combo) {
            KeyMapping k = State.this.maps.get(id);
            if (k != null) {
                Keys.apply(k, combo);
            }
        }
    };

    private State() {
    }

    public static Path dir() {
        return Keys.loader.configDir().resolve("control_freak");
    }

    public KeyMapping mapping(String id) {
        return this.maps.get(id);
    }

    private void index() {
        this.maps.clear();
        KeyMapping[] all = Minecraft.getInstance().options.keyMappings.clone();
        Arrays.sort(all);
        for (KeyMapping k : all) {
            this.maps.put(k.getName(), k);
        }
    }

    public void load() {
        this.loaded = true;
        this.index();
        Path player = dir().resolve("player.json");
        boolean first = !Files.exists(player);
        this.readPack();
        this.readPersonal();
        if (!first) {
            try {
                this.readPlayer(JsonParser.parseString(Files.readString(player, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (IOException | RuntimeException e) {
                // keep the broken file, dont overwrite it on next save
                ControlFreak.LOG.warn("Could not read {}, starting fresh: {}", player, e.toString());
                try {
                    Files.copy(player, player.resolveSibling("player.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
                this.resetPlayer();
                first = true;
            }
        }
        if (first) {
            this.openGroups.add("pinned");
            this.openGroups.add("c:key.categories.movement");
            for (String cat : this.pack.startOpen) {
                this.openGroups.add("c:" + cat);
            }
            this.profiles.current().hidden.addAll(this.pack.startHidden);
            this.profiles.current().hiddenCats.addAll(this.pack.startHiddenCats);
            for (String id : this.pack.startPinned) {
                if (!this.profiles.current().pinned.contains(id)) {
                    this.profiles.current().pinned.add(id);
                }
            }
            this.personalLinked = this.personalExists && this.personal.autoApply && this.pack.personalDefaults;
            if (this.personalLinked) {
                this.personalExtras();
            }
        }
        List<String> changed = this.applyPack();
        if (!changed.isEmpty()) {
            ControlFreak.LOG.info("Pack defaults set {} keys", changed.size());
        }
        List<String> mine = this.applyPersonalAuto();
        this.commit();
        if (!mine.isEmpty()) {
            this.personalToast(mine);
        }
        this.spotNew();
    }

    // pins, hidden, fine and screen settings from the personal file, only into a brand new instance
    private void personalExtras() {
        Personal.Data d = this.personal;
        Profiles.Profile cur = this.profiles.current();
        for (String id : d.pinned) {
            if (!cur.pinned.contains(id)) {
                cur.pinned.add(id);
            }
        }
        cur.hidden.addAll(d.hidden);
        cur.hiddenCats.addAll(d.hiddenCats);
        this.fine.addAll(d.fine);
        if (d.layout != null) {
            this.layoutName = d.layout;
            this.layoutCache = null;
        }
        if (d.numpad != null) {
            this.numpad = d.numpad;
            this.layoutCache = null;
        }
        if (d.groupBy != null) {
            this.groupBy = d.groupBy;
        }
    }

    List<String> applyPersonalAuto() {
        if (!this.personalExists || !this.personal.autoApply || !this.pack.personalDefaults || !this.personalLinked) {
            return List.of();
        }
        List<String> changed = Personal.auto(this.personal, this.appliedPersonal, this.baseAccess(), id -> {
            Combo c = this.pack.keys.get(id);
            if (c != null) {
                return c;
            }
            KeyMapping k = this.maps.get(id);
            return k == null ? Combo.NONE : Keys.modDefault(k);
        }, State::fit);
        // the player's own keys, Smart Keys works around them
        this.userSet.addAll(changed);
        if (!changed.isEmpty()) {
            ControlFreak.LOG.info("Personal defaults set {} keys", changed.size());
        }
        return changed;
    }

    private void personalToast(List<String> changed) {
        int clash = 0;
        for (Bind b : this.clashes().keySet()) {
            if (changed.contains(b.id)) {
                clash++;
            }
        }
        Component body = clash > 0 ? Component.translatable("control_freak.toast.personal.clash", clash) : Component.translatable("control_freak.toast.personal.open");
        Mc.toast(Component.translatable("control_freak.toast.personal", changed.size()), body);
    }

    // a combo key from another loader becomes the plain key where combos don't work
    static Combo fit(Combo c) {
        return c.withMod(Keys.fit(c.mod()));
    }

    void spotNew() {
        // no list yet = first launch or older player.json, nothing counts as new
        boolean had = !this.known.isEmpty();
        List<String> added = new ArrayList<>();
        for (String id : this.maps.keySet()) {
            if (this.known.add(id) && had) {
                added.add(id);
            }
        }
        if (this.known.size() != this.maps.size() || !added.isEmpty()) {
            this.save();
        }
        if (added.isEmpty()) {
            return;
        }
        this.fresh.addAll(added);
        int clash = 0;
        for (Bind b : this.clashes().keySet()) {
            if (added.contains(b.id)) {
                clash++;
            }
        }
        ControlFreak.LOG.info("{} new keybinds, {} clash", added.size(), clash);
        Component title = added.size() == 1 ? Component.translatable("control_freak.toast.new.one") : Component.translatable("control_freak.toast.new", added.size());
        Mc.toast(title, clash > 0 ? Component.translatable("control_freak.toast.new.clash", clash) : Component.translatable("control_freak.toast.new.open"));
    }

    public Layout.Kind layoutKind() {
        for (Layout.Kind k : Layout.Kind.values()) {
            if (k.name().equals(this.layoutName)) {
                return k;
            }
        }
        return detectLayout();
    }

    // the game names keys with the os layout, so Q reading "A" means azerty
    public static Layout.Kind detectLayout() {
        if (Keys.keyOnly(Combo.key('Q')).equalsIgnoreCase("a")) {
            return Layout.Kind.AZERTY;
        }
        if (Keys.keyOnly(Combo.key('Y')).equalsIgnoreCase("z")) {
            return Layout.Kind.QWERTZ;
        }
        return Layout.Kind.ANSI;
    }

    public Layout layout() {
        if (this.layoutCache == null) {
            Layout l = Layout.of(this.layoutKind(), Keys.scan());
            this.layoutCache = this.numpad ? l : l.withoutNumpad();
        }
        return this.layoutCache;
    }

    public void setLayout(String name) {
        this.layoutName = name;
        this.layoutCache = null;
        this.save();
    }

    public void setNumpad(boolean on) {
        this.numpad = on;
        this.layoutCache = null;
        this.save();
    }

    public void seenNew() {
        if (!this.fresh.isEmpty()) {
            this.fresh.clear();
            this.save();
        }
    }

    // profile active? pack edits go to base (Default), not the live keys
    private List<String> applyPack() {
        return PackRules.apply(this.pack.keys, this.appliedPack, this.baseAccess(), id -> {
            KeyMapping k = this.maps.get(id);
            return k == null ? Combo.NONE : Keys.modDefault(k);
        });
    }

    private Profiles.Access baseAccess() {
        return new Profiles.Access() {
            @Override
            public Combo get(String id) {
                return State.this.profiles.base.containsKey(id) ? State.this.profiles.base.get(id) : State.this.live.get(id);
            }

            @Override
            public void set(String id, Combo combo) {
                if (State.this.profiles.base.containsKey(id)) {
                    State.this.profiles.base.put(id, combo);
                } else {
                    State.this.live.set(id, combo);
                }
            }
        };
    }

    public void commit() {
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        this.save();
        this.refresh();
    }

    void tick() {
        // batch player.json writes, a drag or bulk edit can call save() a lot
        if (this.dirtyTicks >= 0 && ++this.dirtyTicks > 20) {
            this.flush();
        }
    }

    public List<Bind> binds() {
        if (this.binds.isEmpty() || Minecraft.getInstance().options.keyMappings.length != this.maps.size()) {
            this.binds.clear();
            this.byId.clear();
            this.index();
            this.clashCache = null;
            for (KeyMapping k : this.maps.values()) {
                Bind b = new Bind(k.getName(), Keys.name(k), Keys.category(k), Keys.modName(k), Keys.place(k), Keys.placeLabel(k), Keys.modDefault(k), Keys.current(k));
                this.binds.add(b);
                this.byId.put(b.id, b);
            }
        }
        return this.binds;
    }

    public Bind bind(String id) {
        this.binds();
        return this.byId.get(id);
    }

    public void refresh() {
        for (Bind b : this.binds()) {
            KeyMapping k = this.maps.get(b.id);
            b.current = Keys.current(k);
            b.keyLabel = Keys.label(b.current);
            b.keyOnlyLabel = Keys.keyOnly(b.current);
        }
        this.clashCache = null;
    }

    public boolean overlap(Bind a, Bind b) {
        KeyMapping x = this.maps.get(a.id);
        KeyMapping y = this.maps.get(b.id);
        return x == null || y == null ? a.placesOverlap(b) : Keys.overlap(x, y);
    }

    public Set<String> fineAll() {
        Set<String> all = new HashSet<>(this.fine);
        all.addAll(Clashes.VANILLA_FINE);
        all.addAll(this.pack.fine);
        return all;
    }

    public Map<Bind, List<Bind>> clashes() {
        if (this.clashCache == null) {
            this.clashCache = Clashes.find(this.binds(), this::overlap, this.fineAll());
        }
        return this.clashCache;
    }

    public Combo packKey(Bind b) {
        Combo c = this.pack.keys.get(b.id);
        return c == null ? b.modDefault : c;
    }

    public String catLabel(String cat) {
        String r = this.pack.rename.get(cat);
        return r != null ? r : I18n.get(Keys.catKey(cat));
    }

    public boolean locked(Bind b) {
        return b.category.equals("key.categories.movement") || b.id.equals("key.attack") || b.id.equals("key.use") || b.id.equals("key.inventory") || b.id.equals("key.chat")
                || b.id.startsWith("key.hotbar.") || b.id.startsWith("key.debug.") || (Keys.VANILLA.contains(b.id) && !Smart.VANILLA_SPARE.contains(b.id)) || this.userSet.contains(b.id)
                || this.profiles.current().pinned.contains(b.id);
    }

    public boolean isHidden(Bind b) {
        Profiles.Profile p = this.profiles.current();
        return p.hidden.contains(b.id) || p.hiddenCats.contains(b.category);
    }

    private static final String FINE = "fine:";

    public boolean setKey(String id, Combo combo) {
        return this.setMany(List.of(new KeyEdit(id, combo)), true) > 0;
    }

    public int setMany(Collection<KeyEdit> sets, boolean byHand) {
        return this.setMany(sets, byHand, List.of());
    }

    public int setMany(Collection<KeyEdit> sets, boolean byHand, Collection<String> markFine) {
        List<Undo.Change> changes = new ArrayList<>();
        for (String pair : markFine) {
            if (this.fine.add(pair)) {
                changes.add(new Undo.Change(FINE + pair, Combo.NONE, Combo.NONE, this.profiles.active()));
            }
        }
        for (KeyEdit s : sets) {
            Combo before = this.live.get(s.id());
            if (before == null || before.equals(s.combo())) {
                continue;
            }
            changes.add(new Undo.Change(s.id(), before, s.combo(), this.profiles.active()));
            this.profiles.edit(s.id(), s.combo(), this.live);
            if (byHand) {
                this.userSet.add(s.id());
            }
        }
        if (changes.isEmpty()) {
            return 0;
        }
        this.undo.push(changes);
        this.commit();
        return changes.size();
    }

    public int undo() {
        List<Undo.Change> step = this.undo.pop();
        for (int i = step.size() - 1; i >= 0; i--) {
            Undo.Change c = step.get(i);
            if (c.id().startsWith(FINE)) {
                this.fine.remove(c.id().substring(FINE.length()));
            } else if (c.profile().equals(this.profiles.active())) {
                this.profiles.edit(c.id(), c.before(), this.live);
            } else {
                Profiles.Profile p = this.profiles.find(c.profile());
                if (p != null && !p.name.equals(Profiles.DEFAULT)) {
                    p.keys.put(c.id(), c.before());
                } else if (p != null && this.profiles.base.containsKey(c.id())) {
                    this.profiles.base.put(c.id(), c.before());
                } else if (p != null) {
                    this.live.set(c.id(), c.before());
                }
            }
        }
        if (!step.isEmpty()) {
            this.commit();
        }
        return step.size();
    }

    public boolean renameProfile(String from, String to) {
        if (!this.profiles.rename(from, to)) {
            return false;
        }
        this.undo.renameProfile(from, to);
        return true;
    }

    public void switchProfile(String name, boolean toast) {
        if (name.equals(this.profiles.active()) || this.profiles.find(name) == null) {
            return;
        }
        this.profiles.switchTo(name, this.live);
        this.commit();
        if (toast) {
            Mc.toast(Component.translatable("control_freak.toast.profile"), Component.literal(name));
        }
    }

    public void deleteProfile(String name) {
        this.profiles.delete(name, this.live);
        this.commit();
    }

    public int resetAll(boolean toPack) {
        List<KeyEdit> sets = new ArrayList<>();
        for (Bind b : this.binds()) {
            sets.add(new KeyEdit(b.id, toPack ? this.packKey(b) : b.modDefault));
        }
        return this.setMany(sets, false);
    }

    public void savePackDefaults() {
        Pack p = new Pack();
        for (Bind b : this.binds()) {
            if (!b.current.equals(b.modDefault)) {
                p.keys.put(b.id, b.current);
            }
        }
        for (String g : this.openGroups) {
            if (g.startsWith("c:")) {
                p.startOpen.add(g.substring(2));
            }
        }
        Profiles.Profile cur = this.profiles.current();
        p.startHidden.addAll(cur.hidden);
        p.startHiddenCats.addAll(cur.hiddenCats);
        p.startPinned.addAll(cur.pinned);
        p.rename.putAll(this.pack.rename);
        p.fine.addAll(this.fine);
        p.fine.addAll(this.pack.fine);
        p.kinds.putAll(this.pack.kinds);
        p.shares.addAll(this.pack.shares);
        p.personalDefaults = this.pack.personalDefaults;
        p.exists = true;
        this.pack = p;
        this.appliedPack.clear();
        this.appliedPack.putAll(p.keys);
        JsonObject o = new JsonObject();
        o.addProperty("format", 1);
        o.add("keys", keysJson(p.keys));
        o.add("startOpen", array(p.startOpen));
        o.add("startHidden", array(p.startHidden));
        o.add("startHiddenCategories", array(p.startHiddenCats));
        o.add("startPinned", array(p.startPinned));
        JsonObject rename = new JsonObject();
        p.rename.forEach(rename::addProperty);
        o.add("rename", rename);
        o.add("fine", array(p.fine));
        JsonObject kinds = new JsonObject();
        p.kinds.forEach((k, v) -> kinds.addProperty(k, v.name()));
        o.add("kinds", kinds);
        JsonArray shares = new JsonArray();
        for (Map<String, List<String>> g : p.shares) {
            JsonObject go = new JsonObject();
            g.forEach((side, ids) -> go.add(side, array(ids)));
            shares.add(go);
        }
        o.add("shares", shares);
        if (!p.personalDefaults) {
            o.addProperty("personalDefaults", false);
        }
        write(dir().resolve("pack.json"), o);
        this.save();
    }

    public Path exportSetup() {
        JsonObject o = new JsonObject();
        o.addProperty("format", 1);
        o.addProperty("profile", this.profiles.active());
        JsonObject keys = new JsonObject();
        for (Bind b : this.binds()) {
            keys.addProperty(b.id, b.current.save());
        }
        o.add("keys", keys);
        Profiles.Profile cur = this.profiles.current();
        o.add("hidden", array(cur.hidden));
        o.add("hiddenCategories", array(cur.hiddenCats));
        o.add("pinned", array(cur.pinned));
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path path = dir().resolve("exports").resolve("setup-" + stamp + ".json");
        write(path, o);
        return path;
    }

    public List<Path> exports() {
        Path folder = dir().resolve("exports");
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(folder)) {
            return s.filter(p -> p.toString().endsWith(".json")).sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString())).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public String importSetup(Path path) {
        try {
            JsonObject o = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            String name = path.getFileName().toString().replace(".json", "");
            Profiles.Profile p = this.profiles.create(name);
            p.hidden.clear();
            p.hiddenCats.clear();
            p.pinned.clear();
            p.keys.clear();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("keys").entrySet()) {
                if (this.maps.containsKey(e.getKey())) {
                    p.keys.put(e.getKey(), Combo.load(e.getValue().getAsString()));
                }
            }
            strings(o, "hidden", p.hidden);
            strings(o, "hiddenCategories", p.hiddenCats);
            strings(o, "pinned", p.pinned);
            this.save();
            return p.name;
        } catch (IOException | RuntimeException e) {
            ControlFreak.LOG.warn("Could not import {}: {}", path, e.toString());
            return null;
        }
    }

    public static Path personalPath() {
        return Personal.folder(System::getenv, System::getProperty).resolve(Personal.FILE);
    }

    public void readPersonal() {
        Personal.Data d = readPersonalFile();
        this.personalExists = d != null;
        this.personal = d == null ? new Personal.Data() : d;
    }

    // null when missing or unreadable; never throws, the folder may be locked down or sandboxed
    private static Personal.Data readPersonalFile() {
        Path path = personalPath();
        try {
            if (!Files.exists(path)) {
                return null;
            }
            return personalFromJson(JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException | RuntimeException e) {
            ControlFreak.LOG.warn("Could not read personal defaults {}: {}", path, e.toString());
            return null;
        }
    }

    private static Personal.Data personalFromJson(JsonObject o) {
        Personal.Data d = new Personal.Data();
        d.autoApply = !o.has("autoApply") || o.get("autoApply").getAsBoolean();
        if (o.has("keys")) {
            o.getAsJsonObject("keys").entrySet().forEach(e -> d.keys.put(e.getKey(), Combo.load(e.getValue().getAsString())));
        }
        strings(o, "pinned", d.pinned);
        strings(o, "hidden", d.hidden);
        strings(o, "hiddenCategories", d.hiddenCats);
        strings(o, "fine", d.fine);
        d.layout = o.has("layout") ? o.get("layout").getAsString() : null;
        d.numpad = o.has("numpad") ? o.get("numpad").getAsBoolean() : null;
        d.groupBy = o.has("groupBy") ? o.get("groupBy").getAsString() : null;
        return d;
    }

    private static JsonObject personalJson(Personal.Data d) {
        JsonObject o = new JsonObject();
        o.addProperty("format", 1);
        o.addProperty("autoApply", d.autoApply);
        o.add("keys", keysJson(d.keys));
        o.add("pinned", array(d.pinned));
        o.add("hidden", array(d.hidden));
        o.add("hiddenCategories", array(d.hiddenCats));
        o.add("fine", array(d.fine));
        if (d.layout != null) {
            o.addProperty("layout", d.layout);
        }
        if (d.numpad != null) {
            o.addProperty("numpad", d.numpad);
        }
        if (d.groupBy != null) {
            o.addProperty("groupBy", d.groupBy);
        }
        return o;
    }

    // re-read right before writing so two instances saving at once both land
    private boolean writePersonal(Consumer<Personal.Data> change) {
        Path path = personalPath();
        Personal.Data d;
        if (Files.exists(path)) {
            d = readPersonalFile();
            if (d == null) {
                // never overwrite a file we couldn't read
                return false;
            }
        } else {
            d = new Personal.Data();
        }
        change.accept(d);
        if (!write(path, personalJson(d))) {
            return false;
        }
        this.personal = d;
        this.personalExists = true;
        return true;
    }

    public List<Personal.Line> personalSaveLines() {
        return Personal.saveLines(this.personal, this.binds(), this.userSet, this::packKey);
    }

    public List<Personal.Line> personalApplyLines() {
        return Personal.applyLines(this.personal, this.binds(), this.userSet, State::fit);
    }

    public Combo personalKey(Bind b) {
        Combo c = this.personal.keys.get(b.id);
        return c == null ? null : fit(c);
    }

    public int personalHere() {
        int n = 0;
        for (String id : this.personal.keys.keySet()) {
            if (this.maps.containsKey(id)) {
                n++;
            }
        }
        return n;
    }

    public boolean savePersonal(Collection<Personal.Line> picked) {
        Profiles.Profile cur = this.profiles.current();
        Set<String> cats = new HashSet<>();
        this.binds().forEach(b -> cats.add(b.category));
        boolean ok = this.writePersonal(d -> {
            Personal.merge(d, picked);
            Personal.mergeScoped(d.pinned, cur.pinned, this.maps::containsKey);
            Personal.mergeScoped(d.hidden, cur.hidden, this.maps::containsKey);
            Personal.mergeScoped(d.hiddenCats, cur.hiddenCats, cats::contains);
            Personal.mergeScoped(d.fine, this.fine, pair -> {
                String[] ids = pair.split("\\|");
                return ids.length == 2 && this.maps.containsKey(ids[0]) && this.maps.containsKey(ids[1]);
            });
            d.layout = this.layoutName;
            d.numpad = this.numpad;
            d.groupBy = this.groupBy;
        });
        if (ok) {
            for (Personal.Line l : picked) {
                if (l.status() != Personal.Status.REMOVE) {
                    this.appliedPersonal.put(l.bind().id, l.to());
                }
            }
            this.personalLinked = true;
            this.save();
        }
        return ok;
    }

    public int applyPersonal(Collection<Personal.Line> picked) {
        List<KeyEdit> sets = new ArrayList<>();
        for (Personal.Line l : picked) {
            sets.add(new KeyEdit(l.bind().id, l.to()));
            this.appliedPersonal.put(l.bind().id, l.to());
        }
        this.personalLinked = true;
        int n = this.setMany(sets, true);
        this.save();
        return n;
    }

    public boolean setPersonalAuto(boolean on) {
        return this.writePersonal(d -> d.autoApply = on);
    }

    private void readPack() {
        Pack p = new Pack();
        Path path = dir().resolve("pack.json");
        if (Files.exists(path)) {
            try {
                JsonObject o = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("keys")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("keys").entrySet()) {
                        p.keys.put(e.getKey(), Combo.load(e.getValue().getAsString()));
                    }
                }
                strings(o, "startOpen", p.startOpen);
                strings(o, "startHidden", p.startHidden);
                strings(o, "startHiddenCategories", p.startHiddenCats);
                strings(o, "startPinned", p.startPinned);
                strings(o, "fine", p.fine);
                p.personalDefaults = !o.has("personalDefaults") || o.get("personalDefaults").getAsBoolean();
                if (o.has("rename")) {
                    o.getAsJsonObject("rename").entrySet().forEach(e -> p.rename.put(e.getKey(), e.getValue().getAsString()));
                }
                if (o.has("kinds")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("kinds").entrySet()) {
                        try {
                            p.kinds.put(e.getKey(), Smart.Kind.valueOf(e.getValue().getAsString()));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
                if (o.has("shares")) {
                    for (JsonElement ge : o.getAsJsonArray("shares")) {
                        Map<String, List<String>> g = new LinkedHashMap<>();
                        for (Map.Entry<String, JsonElement> e : ge.getAsJsonObject().entrySet()) {
                            List<String> ids = new ArrayList<>();
                            if (e.getValue().isJsonArray()) {
                                e.getValue().getAsJsonArray().forEach(x -> ids.add(x.getAsString()));
                            } else {
                                ids.add(e.getValue().getAsString());
                            }
                            g.put(e.getKey(), ids);
                        }
                        if (g.size() >= 2) {
                            p.shares.add(g);
                        }
                    }
                }
                p.exists = true;
            } catch (IOException | RuntimeException e) {
                ControlFreak.LOG.warn("Could not read {}: {}", path, e.toString());
            }
        }
        this.pack = p;
    }

    private void resetPlayer() {
        this.profiles.list.clear();
        this.profiles.list.add(new Profiles.Profile(Profiles.DEFAULT));
        this.profiles.base.clear();
        this.profiles.setActiveRaw(Profiles.DEFAULT);
        this.fine.clear();
        this.userSet.clear();
        this.known.clear();
        this.fresh.clear();
        this.openGroups.clear();
        this.appliedPack.clear();
        this.appliedPersonal.clear();
        this.personalLinked = false;
    }

    private void readPlayer(JsonObject o) {
        if (o.has("profiles")) {
            this.profiles.list.clear();
            for (JsonElement el : o.getAsJsonArray("profiles")) {
                JsonObject po = el.getAsJsonObject();
                Profiles.Profile p = new Profiles.Profile(po.get("name").getAsString());
                if (po.has("keys")) {
                    po.getAsJsonObject("keys").entrySet().forEach(e -> p.keys.put(e.getKey(), Combo.load(e.getValue().getAsString())));
                }
                strings(po, "hidden", p.hidden);
                strings(po, "hiddenCategories", p.hiddenCats);
                strings(po, "pinned", p.pinned);
                p.hotkey = po.has("hotkey") ? Combo.load(po.get("hotkey").getAsString()) : Combo.NONE;
                this.profiles.list.add(p);
            }
            if (this.profiles.find(Profiles.DEFAULT) == null) {
                this.profiles.list.add(0, new Profiles.Profile(Profiles.DEFAULT));
            }
        }
        if (o.has("base")) {
            o.getAsJsonObject("base").entrySet().forEach(e -> this.profiles.base.put(e.getKey(), Combo.load(e.getValue().getAsString())));
        }
        this.profiles.setActiveRaw(o.has("active") ? o.get("active").getAsString() : Profiles.DEFAULT);
        strings(o, "fine", this.fine);
        strings(o, "userSet", this.userSet);
        strings(o, "known", this.known);
        strings(o, "new", this.fresh);
        strings(o, "open", this.openGroups);
        if (o.has("appliedPack")) {
            o.getAsJsonObject("appliedPack").entrySet().forEach(e -> this.appliedPack.put(e.getKey(), Combo.load(e.getValue().getAsString())));
        }
        if (o.has("appliedPersonal")) {
            o.getAsJsonObject("appliedPersonal").entrySet().forEach(e -> this.appliedPersonal.put(e.getKey(), Combo.load(e.getValue().getAsString())));
        }
        this.personalLinked = o.has("personalLinked") && o.get("personalLinked").getAsBoolean();
        if (o.has("groupBy")) {
            this.groupBy = o.get("groupBy").getAsString();
        }
        if (o.has("layout")) {
            this.layoutName = o.get("layout").getAsString();
        }
        this.numpad = !o.has("numpad") || o.get("numpad").getAsBoolean();
        this.handBack = o.has("handBack") && o.get("handBack").getAsBoolean();
    }

    public void save() {
        this.clashCache = null;
        if (this.loaded && this.dirtyTicks < 0) {
            this.dirtyTicks = 0;
        }
    }

    public void flush() {
        if (!this.loaded || this.dirtyTicks < 0) {
            return;
        }
        this.dirtyTicks = -1;
        JsonObject o = new JsonObject();
        o.addProperty("format", 1);
        o.addProperty("active", this.profiles.active());
        JsonArray list = new JsonArray();
        for (Profiles.Profile p : this.profiles.list) {
            JsonObject po = new JsonObject();
            po.addProperty("name", p.name);
            po.add("keys", keysJson(p.keys));
            po.add("hidden", array(p.hidden));
            po.add("hiddenCategories", array(p.hiddenCats));
            po.add("pinned", array(p.pinned));
            po.addProperty("hotkey", p.hotkey.save());
            list.add(po);
        }
        o.add("profiles", list);
        o.add("base", keysJson(this.profiles.base));
        o.add("fine", array(this.fine));
        o.add("userSet", array(this.userSet));
        o.add("known", array(this.known));
        o.add("new", array(this.fresh));
        o.add("open", array(this.openGroups));
        o.add("appliedPack", keysJson(this.appliedPack));
        o.add("appliedPersonal", keysJson(this.appliedPersonal));
        o.addProperty("personalLinked", this.personalLinked);
        o.addProperty("groupBy", this.groupBy);
        o.addProperty("layout", this.layoutName);
        o.addProperty("numpad", this.numpad);
        o.addProperty("handBack", this.handBack);
        write(dir().resolve("player.json"), o);
    }

    private static JsonObject keysJson(Map<String, Combo> keys) {
        JsonObject o = new JsonObject();
        keys.forEach((k, v) -> o.addProperty(k, v.save()));
        return o;
    }

    private static JsonArray array(Collection<String> values) {
        JsonArray a = new JsonArray();
        values.forEach(a::add);
        return a;
    }

    private static void strings(JsonObject o, String name, Collection<String> into) {
        if (o.has(name)) {
            for (JsonElement e : o.getAsJsonArray(name)) {
                into.add(e.getAsString());
            }
        }
    }

    private static boolean write(Path path, JsonObject o) {
        try {
            Files.createDirectories(path.getParent());
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(o), StandardCharsets.UTF_8);
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException | RuntimeException e) {
            ControlFreak.LOG.warn("Could not write {}: {}", path, e.toString());
            return false;
        }
    }
}
