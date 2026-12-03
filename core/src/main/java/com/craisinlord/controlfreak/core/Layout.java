package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Layout {
    public enum Zone { LEFT, RIGHT, FUNCTION, NAV, NUMPAD, MOUSE }

    // physical shape + printed labels. glfw codes are physical so binds dont change, only what the caps say
    public enum Kind { ANSI, ISO, AZERTY, QWERTZ, JIS }

    // glfw has no codes for the jis extras so they bind by scancode, and those differ per os (sdl is the same everywhere but mac)
    public enum Scan { NONE, WINDOWS, LINUX, MAC, SDL, SDL_MAC }

    // glfw codes per physical row, named after the us key in that spot
    private static final int[] NUM = {96, 49, 50, 51, 52, 53, 54, 55, 56, 57, 48, 45, 61};
    private static final int[] TOP = {81, 87, 69, 82, 84, 89, 85, 73, 79, 80, 91, 93};
    private static final int[] HOME = {65, 83, 68, 70, 71, 72, 74, 75, 76, 59, 39};
    private static final int[] LOW = {90, 88, 67, 86, 66, 78, 77, 44, 46, 47};
    private static final int BACKSLASH = 92;
    private static final int WORLD_2 = 162;
    // last row = the iso extras: key left of enter, key right of left shift
    private static final Map<Kind, String[][]> LABELS = Map.of(
            Kind.ANSI, rows("` 1 2 3 4 5 6 7 8 9 0 - =", "Q W E R T Y U I O P [ ]", "A S D F G H J K L ; '", "Z X C V B N M , . /", "# \\"),
            Kind.ISO, rows("` 1 2 3 4 5 6 7 8 9 0 - =", "Q W E R T Y U I O P [ ]", "A S D F G H J K L ; '", "Z X C V B N M , . /", "# \\"),
            Kind.AZERTY, rows("² & é \" ' ( - è _ ç à ) =", "A Z E R T Y U I O P ^ $", "Q S D F G H J K L M ù", "W X C V B N , ; : !", "* <"),
            Kind.QWERTZ, rows("^ 1 2 3 4 5 6 7 8 9 0 ß ´", "Q W E R T Z U I O P Ü +", "A S D F G H J K L Ö Ä", "Y X C V B N M , . -", "# <"),
            Kind.JIS, rows("Han 1 2 3 4 5 6 7 8 9 0 - ^", "Q W E R T Y U I O P @ [", "A S D F G H J K L ; :", "Z X C V B N M , . /", "] <"));
    // yen, ro, muhenkan, henkan, kana. mac boards have eisu + kana either side of space and no third key
    private static final Map<Scan, int[]> JIS_SCANS = Map.of(
            Scan.WINDOWS, new int[] {0x7D, 0x73, 0x7B, 0x79, 0x70},
            Scan.LINUX, new int[] {132, 97, 102, 100, 101},
            Scan.MAC, new int[] {0x5D, 0x5E, 0x66, 0x68, -1},
            Scan.SDL, new int[] {137, 135, 139, 138, 136},
            Scan.SDL_MAC, new int[] {137, 135, 145, 144, -1});

    public record Cap(Combo combo, String label, double x, double y, double w, Zone zone, double reach) {
        public double cx() {
            return this.x + this.w / 2;
        }
    }

    public final List<Cap> caps = new ArrayList<>();
    private Map<Combo, Cap> index;
    private static final double NUMPAD_X = 19;
    public double width;
    public double height;

    private Layout() {
    }

    private double cursor;
    private double row;

    private void start(double y) {
        this.cursor = 0;
        this.row = y;
    }

    private void gap(double w) {
        this.cursor += w;
    }

    private void key(String label, int code, double w) {
        this.caps.add(new Cap(Combo.key(code), label, this.cursor, this.row, w, Zone.LEFT, 0));
        this.cursor += w;
        this.width = Math.max(this.width, this.cursor);
    }

    private void keyAt(String label, int code, double x, double y, double w) {
        this.caps.add(new Cap(Combo.key(code), label, x, y, w, Zone.NAV, 0));
        this.width = Math.max(this.width, x + w);
    }

    private int[] jisScans;
    private int jisNext;

    public static Layout standard() {
        return of(Kind.ANSI, Scan.NONE);
    }

    public static Layout of(Kind kind) {
        return of(kind, Scan.NONE);
    }

    public static Layout of(Kind kind, Scan scan) {
        String[][] lb = LABELS.get(kind);
        boolean mac = scan == Scan.MAC || scan == Scan.SDL_MAC;
        boolean ansi = kind == Kind.ANSI;
        boolean jis = kind == Kind.JIS;
        Layout l = new Layout();
        l.jisScans = JIS_SCANS.getOrDefault(scan, new int[] {-1, -1, -1, -1, -1});
        l.start(0);
        l.key("Esc", 256, 1);
        l.gap(1);
        for (int i = 0; i < 12; i++) {
            l.key("F" + (i + 1), 290 + i, 1);
            if (i == 3 || i == 7) {
                l.gap(0.5);
            }
        }
        l.start(1.25);
        l.row(NUM, lb[0]);
        if (jis) {
            l.extra("¥", 1);
            l.key("Back", 259, 1);
        } else {
            l.key("Back", 259, 2);
        }
        l.start(2.25);
        l.key("Tab", 258, 1.5);
        l.row(TOP, lb[1]);
        // iso + jis enter is two rows tall, drawn as two caps
        l.key(ansi ? "\\" : "Enter", ansi ? BACKSLASH : 257, 1.5);
        l.start(3.25);
        l.key("Caps", 280, 1.75);
        l.row(HOME, lb[2]);
        if (ansi) {
            l.key("Enter", 257, 2.25);
        } else {
            l.key(lb[4][0], BACKSLASH, 1);
            l.key("Enter", 257, 1.25);
        }
        l.start(4.25);
        if (ansi || jis) {
            l.key("Shift", 340, 2.25);
        } else {
            l.key("Shift", 340, 1.25);
            l.key(lb[4][1], WORLD_2, 1);
        }
        l.row(LOW, lb[3]);
        if (jis) {
            l.extra("\\", 1);
            l.key("Shift", 344, 1.75);
        } else {
            l.key("Shift", 344, 2.75);
        }
        l.start(5.25);
        l.key("Ctrl", 341, 1.5);
        l.key("Win", 343, 1.25);
        l.key("Alt", 342, 1.25);
        if (jis) {
            l.extra(mac ? "Eisu" : "Muh", 1.25);
            l.key("Space", 32, 3.25);
            l.extra(mac ? "Kana" : "Hen", 1.25);
            l.extra(mac ? "" : "Kana", 1.25);
        } else {
            l.key("Space", 32, 6.25);
        }
        l.key("Alt", 346, 1.25);
        l.key("Menu", 348, 1.25);
        l.key("Ctrl", 345, 1.5);
        double nx = 15.5;
        l.keyAt("Ins", 260, nx, 1.25, 1);
        l.keyAt("Home", 268, nx + 1, 1.25, 1);
        l.keyAt("PgUp", 266, nx + 2, 1.25, 1);
        l.keyAt("Del", 261, nx, 2.25, 1);
        l.keyAt("End", 269, nx + 1, 2.25, 1);
        l.keyAt("PgDn", 267, nx + 2, 2.25, 1);
        l.keyAt("Up", 265, nx + 1, 4.25, 1);
        l.keyAt("Left", 263, nx, 5.25, 1);
        l.keyAt("Down", 264, nx + 1, 5.25, 1);
        l.keyAt("Right", 262, nx + 2, 5.25, 1);
        double px = NUMPAD_X;
        String[] padTop = {"Num", "/", "*", "-"};
        int[] padCodes = {282, 331, 332, 333};
        for (int i = 0; i < 4; i++) {
            l.keyAt(padTop[i], padCodes[i], px + i, 1.25, 1);
        }
        int[][] grid = {{327, 328, 329}, {324, 325, 326}, {321, 322, 323}};
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                l.keyAt(String.valueOf(grid[r][c] - 320), grid[r][c], px + c, 2.25 + r, 1);
            }
        }
        l.keyAt("+", 334, px + 3, 2.25, 1);
        l.keyAt("Ent", 335, px + 3, 4.25, 1);
        l.keyAt("0", 320, px, 5.25, 2);
        l.keyAt(".", 330, px + 2, 5.25, 1);
        l.height = 6.25;
        l.finish();
        return l;
    }

    private void row(int[] codes, String[] labels) {
        for (int i = 0; i < codes.length; i++) {
            this.key(labels[i], codes[i], 1);
        }
    }

    // jis extras in board order. no scancode for this os means drawn but not clickable
    private void extra(String label, double w) {
        int code = this.jisScans[this.jisNext++];
        this.caps.add(new Cap(code < 0 ? Combo.NONE : new Combo(Combo.SCAN, code, Combo.NO_MOD), label, this.cursor, this.row, w, Zone.LEFT, 0));
        this.cursor += w;
    }

    private static String[][] rows(String... rows) {
        String[][] out = new String[rows.length][];
        for (int i = 0; i < rows.length; i++) {
            out[i] = rows[i].split(" ");
        }
        return out;
    }

    // reach = distance from the S key (resting middle finger) plus a penalty per zone
    private void finish() {
        Cap s = this.find(Combo.key('S'));
        Cap g = this.find(Combo.key('G'));
        double hx = s.cx();
        double hy = s.y() + 0.5;
        double edge = g.cx() + 0.6;
        List<Cap> out = new ArrayList<>();
        for (Cap cap : this.caps) {
            double dx = cap.cx() - hx;
            double dy = cap.y() + 0.5 - hy;
            double d = Math.sqrt(dx * dx + dy * dy);
            Zone zone;
            if (cap.zone() == Zone.NAV) {
                zone = cap.x() >= NUMPAD_X ? Zone.NUMPAD : Zone.NAV;
            } else if (cap.y() == 0) {
                zone = Zone.FUNCTION;
            } else if (cap.cx() <= edge) {
                zone = Zone.LEFT;
            } else {
                zone = Zone.RIGHT;
            }
            double reach = switch (zone) {
                case LEFT -> d;
                case RIGHT -> d + 3;
                case FUNCTION -> d + 2;
                case NAV -> d + 4;
                case NUMPAD -> d + 5;
                case MOUSE -> 1.5;
            };
            out.add(new Cap(cap.combo(), cap.label(), cap.x(), cap.y(), cap.w(), zone, reach));
        }
        this.caps.clear();
        this.caps.addAll(out);
        this.index = null;
        String[] mouse = {"L", "R", "M", "4", "5"};
        for (int b = 0; b < 5; b++) {
            this.caps.add(new Cap(Combo.mouse(b), mouse[b], 0, 0, 1, Zone.MOUSE, b >= 3 ? 1.5 : 1));
        }
    }

    // laptops and small boards: same keys, no number pad, so nothing gets planned onto it
    public Layout withoutNumpad() {
        Layout l = new Layout();
        for (Cap cap : this.caps) {
            if (cap.zone() != Zone.NUMPAD) {
                l.caps.add(cap);
                if (cap.zone() != Zone.MOUSE) {
                    l.width = Math.max(l.width, cap.x() + cap.w());
                }
            }
        }
        l.height = this.height;
        return l;
    }

    public boolean hasNumpad() {
        for (Cap cap : this.caps) {
            if (cap.zone() == Zone.NUMPAD) {
                return true;
            }
        }
        return false;
    }

    public Cap find(Combo combo) {
        // hot in the smart solver, so index once
        if (this.index == null || this.index.size() != this.caps.size()) {
            this.index = new HashMap<>();
            for (Cap cap : this.caps) {
                if (!cap.combo().isNone()) {
                    this.index.putIfAbsent(cap.combo(), cap);
                }
            }
        }
        return this.index.get(combo.plain());
    }
}
