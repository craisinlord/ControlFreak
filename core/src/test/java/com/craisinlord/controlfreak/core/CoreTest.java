package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoreTest {
    private static final class Live implements Profiles.Access {
        final Map<String, Combo> keys = new HashMap<>();

        @Override
        public Combo get(String id) {
            return this.keys.get(id);
        }

        @Override
        public void set(String id, Combo combo) {
            this.keys.put(id, combo);
        }
    }

    @Test
    void hungarianPicksCheapest() {
        double[][] cost = {{4, 1, 3}, {2, 0, 5}, {3, 2, 2}};
        int[] pick = Hungarian.solve(cost);
        double total = 0;
        for (int i = 0; i < pick.length; i++) {
            total += cost[i][pick[i]];
        }
        assertEquals(5, total, 1e-9);
    }

    @Test
    void profilesSwitchAndRestore() {
        Live live = new Live();
        live.set("a", Combo.key('A'));
        live.set("b", Combo.key('B'));
        Profiles p = new Profiles();
        p.create("Fight");
        p.switchTo("Fight", live);
        p.edit("a", Combo.key('Z'), live);
        assertEquals(Combo.key('Z'), live.get("a"));
        assertTrue(p.onlyHere("a"));
        p.switchTo(Profiles.DEFAULT, live);
        assertEquals(Combo.key('A'), live.get("a"));
        p.edit("b", Combo.key('C'), live);
        p.switchTo("Fight", live);
        assertEquals(Combo.key('Z'), live.get("a"));
        assertEquals(Combo.key('C'), live.get("b"));
        p.delete("Fight", live);
        assertEquals(Combo.key('A'), live.get("a"));
        assertEquals(Profiles.DEFAULT, p.active());
    }

    @Test
    void profilesKeepOwnHiddenAndPinned() {
        Profiles p = new Profiles();
        p.current().pinned.add("x");
        Profiles.Profile f = p.create("Fight");
        f.hidden.add("y");
        assertTrue(f.pinned.contains("x"));
        assertFalse(p.find(Profiles.DEFAULT).hidden.contains("y"));
    }

    @Test
    void packRulesNeverOverwritePlayer() {
        Live live = new Live();
        live.set("a", Combo.key('A'));
        live.set("b", Combo.key('Q'));
        Map<String, Combo> applied = new HashMap<>();
        Map<String, Combo> defaults = Map.of("a", Combo.key('A'), "b", Combo.key('B'));
        List<String> changed = PackRules.apply(Map.of("a", Combo.key('G'), "b", Combo.key('H')), applied, live, defaults::get);
        assertEquals(List.of("a"), changed);
        assertEquals(Combo.key('G'), live.get("a"));
        assertEquals(Combo.key('Q'), live.get("b"));
        PackRules.apply(Map.of("a", Combo.key('K')), applied, live, defaults::get);
        assertEquals(Combo.key('K'), live.get("a"));
        live.set("a", Combo.key('P'));
        PackRules.apply(Map.of("a", Combo.key('M')), applied, live, defaults::get);
        assertEquals(Combo.key('P'), live.get("a"));
    }

    @Test
    void querySearches() {
        Bind b = new Bind("key.quark.autorun", "Toggle Autorun", "quark", "Quark", Bind.Place.GAME, "IN_GAME", Combo.NONE, Combo.key('W', Combo.ALT));
        b.keyLabel = "Alt + W";
        b.keyOnlyLabel = "W";
        assertTrue(Query.parse("auto").matches(b, "Quark Misc"));
        assertTrue(Query.parse("key:w").matches(b, "Quark Misc"));
        assertTrue(Query.parse("key:alt+w @quark").matches(b, "Quark Misc"));
        assertTrue(Query.parse("#misc").matches(b, "Quark Misc"));
        assertFalse(Query.parse("@jei").matches(b, "Quark Misc"));
    }

    @Test
    void clashesRespectPlacesAndFine() {
        Bind a = Bind.simple("a", "c", Bind.Place.GAME, Combo.key('A'));
        Bind b = Bind.simple("b", "c", Bind.Place.GUI, Combo.key('A'));
        Bind c = Bind.simple("c", "c", Bind.Place.ANY, Combo.key('A'));
        Map<Bind, List<Bind>> found = Clashes.find(List.of(a, b, c), Bind::placesOverlap, Set.of());
        assertEquals(1, found.get(a).size());
        assertEquals(2, found.get(c).size());
        Map<Bind, List<Bind>> fine = Clashes.find(List.of(a, b, c), Bind::placesOverlap, Set.of(Clashes.pair("a", "c"), Clashes.pair("b", "c")));
        assertTrue(fine.isEmpty());
    }

    @Test
    void comboSaves() {
        Combo c = Combo.key(87, Combo.ALT);
        assertEquals(c, Combo.load(c.save()));
        Combo all = Combo.key(87, Combo.CTRL | Combo.SHIFT | Combo.ALT);
        assertEquals(all, Combo.load(all.save()));
        assertEquals("1:87:cs", Combo.key(87, Combo.CTRL | Combo.SHIFT).save());
        // files from before modifiers were a bit set
        assertEquals(Combo.key(87, Combo.ALT), Combo.load("1:87:3"));
        assertEquals(Combo.key(87, Combo.CTRL), Combo.load("1:87:2"));
        assertEquals(Combo.key(87), Combo.load("1:87:0"));
        assertEquals(Combo.CTRL, Combo.key(87, Combo.SHIFT | Combo.CTRL | Combo.ALT).single().mod());
        assertEquals(Combo.NONE, Combo.load("none"));
    }

    @Test
    void jisExtrasBindByScancode() {
        Layout win = Layout.of(Layout.Kind.JIS, Layout.Scan.WINDOWS);
        Combo yen = new Combo(Combo.SCAN, 0x7D, Combo.NO_MOD);
        assertEquals("¥", win.find(yen).label());
        long scans = win.caps.stream().filter(c -> c.combo().type() == Combo.SCAN).count();
        assertEquals(5, scans);
        assertTrue(Smart.slots(win, true).stream().noneMatch(c -> c.type() == Combo.SCAN));
        // mac has no third key, and unknown os leaves them all unclickable
        assertEquals(4, Layout.of(Layout.Kind.JIS, Layout.Scan.MAC).caps.stream().filter(c -> c.combo().type() == Combo.SCAN).count());
        assertEquals(0, Layout.of(Layout.Kind.JIS).caps.stream().filter(c -> c.combo().type() == Combo.SCAN).count());
    }

    @Test
    void layoutsKeepPhysicalCodes() {
        for (Layout.Kind kind : Layout.Kind.values()) {
            Layout l = Layout.of(kind);
            // typing rows all 15 wide
            for (double y : new double[] {1.25, 2.25, 3.25, 4.25}) {
                double w = l.caps.stream().filter(c -> c.y() == y && c.zone() != Layout.Zone.NAV && c.zone() != Layout.Zone.NUMPAD && c.x() < 15).mapToDouble(Layout.Cap::w).sum();
                assertEquals(15, w, 0.001, kind + " row " + y);
            }
            List<Combo> slots = Smart.slots(l, false);
            assertEquals(slots.size(), Set.copyOf(slots).size(), kind + " slots unique");
            assertFalse(slots.contains(Combo.NONE));
        }
        assertEquals("A", Layout.of(Layout.Kind.AZERTY).find(Combo.key('Q')).label());
        assertEquals("Z", Layout.of(Layout.Kind.QWERTZ).find(Combo.key('Y')).label());
        assertEquals("<", Layout.of(Layout.Kind.QWERTZ).find(Combo.key(162)).label());
        assertEquals(null, Layout.of(Layout.Kind.ANSI).find(Combo.key(162)));
    }

    @Test
    void undoFollowsProfileRename() {
        Undo undo = new Undo();
        Combo k = Combo.key(75, Combo.NO_MOD);
        undo.push(List.of(new Undo.Change("a", Combo.NONE, k, "Mine"), new Undo.Change("b", Combo.NONE, k, "Other")));
        undo.renameProfile("Mine", "Renamed");
        List<Undo.Change> step = undo.pop();
        assertEquals("Renamed", step.get(0).profile());
        assertEquals("Other", step.get(1).profile());
    }
}
