package com.craisinlord.controlfreak.core;

// mod is a bit set, loaders that only take one modifier use single()
public record Combo(int type, int code, int mod) {
    public static final int NONE_TYPE = 0;
    public static final int KEY = 1;
    public static final int MOUSE = 2;
    public static final int SCAN = 3;
    public static final int NO_MOD = 0;
    public static final int SHIFT = 1;
    public static final int CTRL = 2;
    public static final int ALT = 4;
    // also the order single() keeps
    public static final int[] MODS = {CTRL, SHIFT, ALT};
    public static final Combo NONE = new Combo(NONE_TYPE, -1, NO_MOD);

    public static Combo key(int code) {
        return new Combo(KEY, code, NO_MOD);
    }

    public static Combo key(int code, int mod) {
        return new Combo(KEY, code, mod);
    }

    public static Combo mouse(int button) {
        return new Combo(MOUSE, button, NO_MOD);
    }

    public boolean isNone() {
        return this.type == NONE_TYPE;
    }

    public Combo plain() {
        return this.isNone() ? this : new Combo(this.type, this.code, NO_MOD);
    }

    public Combo withMod(int mod) {
        return this.isNone() ? this : new Combo(this.type, this.code, mod);
    }

    public Combo single() {
        return this.withMod(first(this.mod));
    }

    public static int first(int mods) {
        for (int m : MODS) {
            if ((mods & m) != 0) {
                return m;
            }
        }
        return NO_MOD;
    }

    public String save() {
        if (this.isNone()) {
            return "none";
        }
        StringBuilder s = new StringBuilder().append(this.type).append(':').append(this.code);
        if (this.mod != NO_MOD) {
            s.append(':');
            if ((this.mod & CTRL) != 0) {
                s.append('c');
            }
            if ((this.mod & SHIFT) != 0) {
                s.append('s');
            }
            if ((this.mod & ALT) != 0) {
                s.append('a');
            }
        }
        return s.toString();
    }

    public static Combo load(String text) {
        if (text == null || text.equals("none")) {
            return NONE;
        }
        String[] parts = text.split(":");
        try {
            return new Combo(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), parts.length > 2 ? loadMod(parts[2]) : NO_MOD);
        } catch (RuntimeException e) {
            return NONE;
        }
    }

    private static int loadMod(String text) {
        if (!text.isEmpty() && Character.isDigit(text.charAt(0))) {
            // old files: one modifier, 3 was alt
            int old = Integer.parseInt(text);
            return old == 3 ? ALT : old;
        }
        int mod = NO_MOD;
        for (char ch : text.toCharArray()) {
            mod |= ch == 'c' ? CTRL : ch == 's' ? SHIFT : ch == 'a' ? ALT : 0;
        }
        return mod;
    }
}
