package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Wheels {
    public static final int SLOTS = 8;
    public static final int PAGES = 6;
    public static final int NOTCHES = 12;
    public static final int START_NOTCHES = 8;
    public static final String PREFIX = "key.control_freak.wheel.";
    private static final String FIRE = ".fire";

    public enum Pick { HOLD, CLICK }

    public enum Fire { NOW, PRIME }

    public static final class Notch {
        public String name = "";
        public String icon = "";
        public final List<String> binds = new ArrayList<>();

        public boolean isEmpty() {
            return this.binds.isEmpty();
        }

        public Notch copy() {
            Notch n = new Notch();
            n.name = this.name;
            n.icon = this.icon;
            n.binds.addAll(this.binds);
            return n;
        }
    }

    public static final class Wheel {
        public final int slot;
        public String name;
        public Pick pick = Pick.HOLD;
        public Fire fire = Fire.NOW;
        public final List<List<Notch>> pages = new ArrayList<>();

        public Wheel(int slot, String name) {
            this.slot = slot;
            this.name = name;
        }

        public Wheel copy(int slot) {
            Wheel w = new Wheel(slot, this.name);
            w.pick = this.pick;
            w.fire = this.fire;
            for (List<Notch> page : this.pages) {
                List<Notch> p = new ArrayList<>();
                page.forEach(n -> p.add(n.copy()));
                w.pages.add(p);
            }
            return w;
        }

        public List<Notch> page(int i) {
            return this.pages.get(Math.max(0, Math.min(i, this.pages.size() - 1)));
        }

        public boolean addPage() {
            if (this.pages.size() >= PAGES) {
                return false;
            }
            List<Notch> p = new ArrayList<>();
            for (int i = 0; i < START_NOTCHES; i++) {
                p.add(new Notch());
            }
            this.pages.add(p);
            return true;
        }

        public boolean removePage(int i) {
            if (this.pages.size() <= 1 || i < 0 || i >= this.pages.size()) {
                return false;
            }
            this.pages.remove(i);
            return true;
        }

        public boolean addNotch(int page) {
            List<Notch> p = this.page(page);
            if (p.size() >= NOTCHES) {
                return false;
            }
            p.add(new Notch());
            return true;
        }

        public boolean removeNotch(int page, int i) {
            List<Notch> p = this.page(page);
            if (p.size() <= 1 || i < 0 || i >= p.size()) {
                return false;
            }
            p.remove(i);
            return true;
        }

        public int moveNotch(int page, int i, int dir) {
            List<Notch> p = this.page(page);
            if (i < 0 || i >= p.size() || p.size() < 2) {
                return i;
            }
            int j = Math.floorMod(i + dir, p.size());
            Notch n = p.get(i);
            p.set(i, p.get(j));
            p.set(j, n);
            return j;
        }

        public Set<String> binds() {
            Set<String> out = new HashSet<>();
            this.pages.forEach(p -> p.forEach(n -> out.addAll(n.binds)));
            return out;
        }

        public void fix() {
            if (this.pages.isEmpty()) {
                this.addPage();
            }
            while (this.pages.size() > PAGES) {
                this.pages.remove(this.pages.size() - 1);
            }
            for (List<Notch> p : this.pages) {
                while (p.size() > NOTCHES) {
                    p.remove(p.size() - 1);
                }
                if (p.isEmpty()) {
                    p.add(new Notch());
                }
            }
        }
    }

    public final List<Wheel> list = new ArrayList<>();

    public Wheel find(int slot) {
        for (Wheel w : this.list) {
            if (w.slot == slot) {
                return w;
            }
        }
        return null;
    }

    public Wheel named(String name) {
        for (Wheel w : this.list) {
            if (w.name.equalsIgnoreCase(name)) {
                return w;
            }
        }
        return null;
    }

    public int freeSlot() {
        for (int s = 1; s <= SLOTS; s++) {
            if (this.find(s) == null) {
                return s;
            }
        }
        return -1;
    }

    public Wheel create(String name) {
        int slot = this.freeSlot();
        if (slot < 0) {
            return null;
        }
        Wheel w = new Wheel(slot, this.unique(name));
        w.addPage();
        this.add(w);
        return w;
    }

    public Wheel duplicate(Wheel from) {
        int slot = this.freeSlot();
        if (slot < 0) {
            return null;
        }
        Wheel w = from.copy(slot);
        w.name = this.unique(from.name);
        this.add(w);
        return w;
    }

    public void add(Wheel w) {
        w.fix();
        int i = 0;
        while (i < this.list.size() && this.list.get(i).slot < w.slot) {
            i++;
        }
        this.list.add(i, w);
    }

    public boolean delete(int slot) {
        return this.list.removeIf(w -> w.slot == slot);
    }

    public String unique(String name) {
        String out = name;
        int n = 2;
        while (this.named(out) != null) {
            out = name + " " + n++;
        }
        return out;
    }

    public List<Wheel> merge(List<Wheel> from) {
        List<Wheel> added = new ArrayList<>();
        for (Wheel w : from) {
            if (this.named(w.name) != null) {
                continue;
            }
            int slot = this.find(w.slot) == null ? w.slot : this.freeSlot();
            if (slot < 1 || slot > SLOTS) {
                slot = this.freeSlot();
            }
            if (slot < 0) {
                break;
            }
            Wheel copy = w.copy(slot);
            this.add(copy);
            added.add(copy);
        }
        return added;
    }

    public List<Wheel> copyAll() {
        List<Wheel> out = new ArrayList<>();
        this.list.forEach(w -> out.add(w.copy(w.slot)));
        return out;
    }

    public static String openId(int slot) {
        return PREFIX + slot;
    }

    public static String fireId(int slot) {
        return PREFIX + slot + FIRE;
    }

    public static int slotOf(String id) {
        if (!id.startsWith(PREFIX)) {
            return -1;
        }
        String rest = id.substring(PREFIX.length());
        if (rest.endsWith(FIRE)) {
            rest = rest.substring(0, rest.length() - FIRE.length());
        }
        try {
            int s = Integer.parseInt(rest);
            return s >= 1 && s <= SLOTS ? s : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isFire(String id) {
        return slotOf(id) > 0 && id.endsWith(FIRE);
    }

    public static int pick(double dx, double dy, int count, double dead) {
        if (count <= 0 || dx * dx + dy * dy < dead * dead) {
            return -1;
        }
        double angle = Math.atan2(dx, -dy);
        if (angle < 0) {
            angle += Math.PI * 2;
        }
        double step = Math.PI * 2 / count;
        return (int) Math.floor((angle + step / 2) / step) % count;
    }

    public static double angle(int i, int count) {
        return Math.PI * 2 * i / count;
    }
}
