package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class TapHolds {
    public static final int SLOTS = 16;
    public static final String PREFIX = "key.control_freak.taphold.";
    public static final int DEFAULT_MS = 250;
    public static final int[] TIMES = {150, 200, 250, 300, 400, 500, 750};

    public static final Set<String> NO_TAP = Set.of("key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.attack",
            "key.use");

    public static final class Key {
        public final int slot;
        public String name;
        public final List<String> tap = new ArrayList<>();
        public final List<String> hold = new ArrayList<>();
        public int holdMs;

        public Key(int slot, String name) {
            this.slot = slot;
            this.name = name;
        }

        public Key copy(int slot) {
            Key k = new Key(slot, this.name);
            k.tap.addAll(this.tap);
            k.hold.addAll(this.hold);
            k.holdMs = this.holdMs;
            return k;
        }

        public List<String> side(boolean hold) {
            return hold ? this.hold : this.tap;
        }

        public int holdMs(int shared) {
            return this.holdMs > 0 ? this.holdMs : shared;
        }

        public boolean isEmpty() {
            return this.tap.isEmpty() && this.hold.isEmpty();
        }

        public void fix() {
            this.tap.removeIf(NO_TAP::contains);
            dedupe(this.tap);
            dedupe(this.hold);
            if (this.holdMs < 0) {
                this.holdMs = 0;
            }
        }

        private static void dedupe(List<String> l) {
            List<String> seen = new ArrayList<>();
            l.removeIf(id -> {
                if (seen.contains(id)) {
                    return true;
                }
                seen.add(id);
                return false;
            });
        }
    }

    public final List<Key> list = new ArrayList<>();

    public Key find(int slot) {
        for (Key k : this.list) {
            if (k.slot == slot) {
                return k;
            }
        }
        return null;
    }

    public Key named(String name) {
        for (Key k : this.list) {
            if (k.name.equalsIgnoreCase(name)) {
                return k;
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

    public Key create(String name) {
        int slot = this.freeSlot();
        if (slot < 0) {
            return null;
        }
        Key k = new Key(slot, this.unique(name));
        this.add(k);
        return k;
    }

    public void add(Key k) {
        k.fix();
        int i = 0;
        while (i < this.list.size() && this.list.get(i).slot < k.slot) {
            i++;
        }
        this.list.add(i, k);
    }

    public boolean delete(int slot) {
        return this.list.removeIf(k -> k.slot == slot);
    }

    public String unique(String name) {
        String out = name;
        int n = 2;
        while (this.named(out) != null) {
            out = name + " " + n++;
        }
        return out;
    }

    public List<Key> merge(List<Key> from) {
        List<Key> added = new ArrayList<>();
        for (Key k : from) {
            if (this.named(k.name) != null) {
                continue;
            }
            int slot = k.slot >= 1 && k.slot <= SLOTS && this.find(k.slot) == null ? k.slot : this.freeSlot();
            if (slot < 0) {
                break;
            }
            Key copy = k.copy(slot);
            this.add(copy);
            added.add(copy);
        }
        return added;
    }

    public List<Key> copyAll() {
        List<Key> out = new ArrayList<>();
        this.list.forEach(k -> out.add(k.copy(k.slot)));
        return out;
    }

    public static String id(int slot) {
        return PREFIX + slot;
    }

    public static int slotOf(String id) {
        if (!id.startsWith(PREFIX)) {
            return -1;
        }
        try {
            int s = Integer.parseInt(id.substring(PREFIX.length()));
            return s >= 1 && s <= SLOTS ? s : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static int nextTime(int ms) {
        for (int t : TIMES) {
            if (t > ms) {
                return t;
            }
        }
        return TIMES[0];
    }

    public enum Result { WAIT, TAP, HOLD }

    public static Result decide(long downMs, long nowMs, boolean stillDown, int holdMs) {
        if (nowMs - downMs >= holdMs) {
            return Result.HOLD;
        }
        return stillDown ? Result.WAIT : Result.TAP;
    }
}
