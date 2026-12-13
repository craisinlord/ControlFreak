package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Profiles {
    public static final String DEFAULT = "Default";

    public interface Access {
        Combo get(String id);

        void set(String id, Combo combo);
    }

    public static final class Profile {
        public String name;
        public final Map<String, Combo> keys = new LinkedHashMap<>();
        public final Map<String, Bind.Behaviour> behaviours = new LinkedHashMap<>();
        public final Set<String> hidden = new HashSet<>();
        public final Set<String> hiddenCats = new HashSet<>();
        public final List<String> pinned = new ArrayList<>();
        public Combo hotkey = Combo.NONE;

        public Profile(String name) {
            this.name = name;
        }
    }

    public final List<Profile> list = new ArrayList<>();
    // Default's key for anything a profile overrides, so switching back can restore it
    public final Map<String, Combo> base = new HashMap<>();
    private String active = DEFAULT;

    public Profiles() {
        this.list.add(new Profile(DEFAULT));
    }

    public String active() {
        return this.active;
    }

    public void setActiveRaw(String name) {
        this.active = this.find(name) == null ? DEFAULT : name;
    }

    public Profile current() {
        Profile p = this.find(this.active);
        return p == null ? this.list.get(0) : p;
    }

    public Profile find(String name) {
        for (Profile p : this.list) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }

    public boolean isDefault() {
        return this.active.equals(DEFAULT);
    }

    public boolean onlyHere(String id) {
        return !this.isDefault() && this.current().keys.containsKey(id);
    }

    public void edit(String id, Combo combo, Access access) {
        if (!this.isDefault()) {
            Profile p = this.current();
            if (!this.base.containsKey(id)) {
                this.base.put(id, access.get(id));
            }
            p.keys.put(id, combo);
        }
        access.set(id, combo);
    }

    public void switchTo(String name, Access access) {
        Profile next = this.find(name);
        if (next == null || name.equals(this.active)) {
            return;
        }
        for (Map.Entry<String, Combo> e : this.base.entrySet()) {
            access.set(e.getKey(), e.getValue());
        }
        this.base.clear();
        this.active = name;
        if (!next.name.equals(DEFAULT)) {
            for (Map.Entry<String, Combo> e : next.keys.entrySet()) {
                this.base.put(e.getKey(), access.get(e.getKey()));
                access.set(e.getKey(), e.getValue());
            }
        }
    }

    public Profile create(String name) {
        Profile from = this.current();
        Profile p = new Profile(this.unique(name));
        if (!from.name.equals(DEFAULT)) {
            p.keys.putAll(from.keys);
        }
        p.behaviours.putAll(from.behaviours);
        p.hidden.addAll(from.hidden);
        p.hiddenCats.addAll(from.hiddenCats);
        p.pinned.addAll(from.pinned);
        this.list.add(p);
        return p;
    }

    public void delete(String name, Access access) {
        if (name.equals(DEFAULT)) {
            return;
        }
        if (name.equals(this.active)) {
            this.switchTo(DEFAULT, access);
        }
        this.list.removeIf(p -> p.name.equals(name));
    }

    public boolean rename(String from, String to) {
        Profile p = this.find(from);
        if (p == null || from.equals(DEFAULT) || to.isBlank() || this.find(to) != null) {
            return false;
        }
        p.name = to;
        if (this.active.equals(from)) {
            this.active = to;
        }
        return true;
    }

    public String next() {
        int i = this.list.indexOf(this.current());
        return this.list.get((i + 1) % this.list.size()).name;
    }

    private String unique(String name) {
        String out = name;
        int n = 2;
        while (this.find(out) != null) {
            out = name + " " + n++;
        }
        return out;
    }
}
