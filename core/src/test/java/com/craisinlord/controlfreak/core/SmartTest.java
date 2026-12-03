package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class SmartTest {
    private static final Set<String> VANILLA = Set.of("key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.drop",
            "key.inventory", "key.chat", "key.playerlist", "key.pickItem", "key.command", "key.socialInteractions", "key.screenshot", "key.togglePerspective", "key.smoothCamera",
            "key.fullscreen", "key.spectatorOutlines", "key.swapOffhand", "key.saveToolbarActivator", "key.loadToolbarActivator", "key.advancements");

    static Combo parse(String name) {
        if (name.startsWith("key.mouse.")) {
            String b = name.substring(10);
            return switch (b) {
                case "left" -> Combo.mouse(0);
                case "right" -> Combo.mouse(1);
                case "middle" -> Combo.mouse(2);
                default -> Combo.mouse(Integer.parseInt(b) - 1);
            };
        }
        String k = name.replace("key.keyboard.", "");
        if (k.length() == 1 && Character.isLetterOrDigit(k.charAt(0))) {
            return Combo.key(Character.toUpperCase(k.charAt(0)));
        }
        if (k.matches("f\\d+")) {
            return Combo.key(289 + Integer.parseInt(k.substring(1)));
        }
        if (k.startsWith("keypad.") && k.substring(7).matches("\\d")) {
            return Combo.key(320 + Integer.parseInt(k.substring(7)));
        }
        Map<String, Integer> named = new HashMap<>();
        named.put("space", 32);
        named.put("left.shift", 340);
        named.put("left.control", 341);
        named.put("left.alt", 342);
        named.put("tab", 258);
        named.put("escape", 256);
        named.put("semicolon", 59);
        named.put("slash", 47);
        named.put("grave.accent", 96);
        named.put("end", 269);
        named.put("home", 268);
        named.put("delete", 261);
        named.put("insert", 260);
        named.put("page.up", 266);
        named.put("page.down", 267);
        named.put("left.bracket", 91);
        named.put("right.bracket", 93);
        named.put("backspace", 259);
        named.put("enter", 257);
        named.put("up", 265);
        named.put("down", 264);
        named.put("left", 263);
        named.put("right", 262);
        named.put("comma", 44);
        named.put("period", 46);
        named.put("apostrophe", 39);
        named.put("minus", 45);
        named.put("equal", 61);
        named.put("caps.lock", 280);
        Integer code = named.get(k);
        return code == null ? Combo.NONE : Combo.key(code);
    }

    static List<Bind> imc() throws Exception {
        List<Bind> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(SmartTest.class.getResourceAsStream("/imc-binds.tsv"), StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                Bind.Place place = f[1].startsWith("jei.") ? Bind.Place.GUI : Bind.Place.ANY;
                Combo c = f[3].equals("modifier") ? Combo.NONE : parse(f[2]);
                String name = f[0].replaceAll("^key\\.|^[a-z_]+\\.key(bind)?\\.", "").replace('.', ' ').replace('_', ' ');
                if (f.length > 7 && !f[7].isEmpty()) {
                    name = f[7];
                }
                String mod = f.length > 8 && !f[8].isEmpty() ? f[8] : f[1];
                out.add(new Bind(f[0], name, f[1], mod, place, place.name(), c, c));
            }
        }
        return out;
    }

    static final Predicate<Bind> LOCKED = b -> (VANILLA.contains(b.id) && !Smart.VANILLA_SPARE.contains(b.id)) || b.id.startsWith("key.hotbar.");

    static String key(Layout layout, Combo c) {
        if (c.isNone()) {
            return "(free)";
        }
        Layout.Cap cap = layout.find(c);
        String m = switch (c.mod()) {
            case Combo.SHIFT -> "Shift+";
            case Combo.CTRL -> "Ctrl+";
            case Combo.ALT -> "Alt+";
            default -> "";
        };
        return m + (cap != null && cap.zone() == Layout.Zone.NUMPAD ? "Num" : cap != null && cap.zone() == Layout.Zone.MOUSE ? "Mouse" : "") + (cap == null ? (c.type() == Combo.MOUSE ? "Mouse" + (c.code() + 1) : "#" + c.code()) : cap.label());
    }

    static void report(String title, Smart.Plan plan, Layout layout) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(title).append(System.lineSeparator()).append(System.lineSeparator());
        sb.append("Clashes ").append(plan.clashesBefore()).append(" -> ").append(plan.clashesAfter()).append(", moves ").append(plan.moves().size())
                .append(", ").append(plan.score()).append(", ").append(plan.millis()).append(" ms").append(System.lineSeparator()).append(System.lineSeparator());
        for (Smart.Move m : plan.moves()) {
            sb.append(String.format("%-8s %-45.45s %-14s %-10s -> %-10s %s %s%n", m.kind(), m.bind().name, m.bind().modName, key(layout, m.from()), key(layout, m.to()), m.reason(), m.detail()));
        }
        sb.append(System.lineSeparator()).append("Left hand after:").append(System.lineSeparator());
        Map<String, List<String>> after = new LinkedHashMap<>();
        String[] near = {"Q", "W", "E", "R", "T", "Y", "A", "S", "D", "F", "G", "H", "Z", "X", "C", "V", "B", "N", "`", "Mouse4", "Mouse5"};
        for (String k : near) {
            after.put(k, new ArrayList<>());
        }
        Map<Bind, Combo> moved = new HashMap<>();
        plan.moves().forEach(m -> moved.put(m.bind(), m.to()));
        for (Bind b : plan.kinds().keySet()) {
            Combo c = moved.getOrDefault(b, b.current);
            String k = key(layout, c);
            if (after.containsKey(k)) {
                after.get(k).add(b.name + (moved.containsKey(b) ? "*" : ""));
            }
        }
        after.forEach((k, v) -> sb.append(String.format("  %-7s %s%n", k, String.join(" | ", v))));
        sb.append(System.lineSeparator()).append("Shares:").append(System.lineSeparator());
        for (Smart.Share s : plan.shares()) {
            sb.append(String.format("  %-10s %s  +  %s%n", key(layout, s.key()), s.a().name, s.b().name));
        }
        java.nio.file.Path out = java.nio.file.Path.of("build", "smart-" + title.toLowerCase().replace(' ', '-') + ".txt");
        java.nio.file.Files.writeString(out, sb.toString());
    }

    static void quality(Smart.Plan plan) {
        int combos = 0;
        for (Smart.Move m : plan.moves()) {
            if (!m.to().isNone() && m.to().mod() != Combo.NO_MOD && !m.to().equals(m.bind().modDefault)) {
                combos++;
                assertTrue(m.kind() != Smart.Kind.ABILITY, "ability on a combo: " + m.bind().id);
            }
        }
        assertTrue(combos <= Smart.COMBO_BUDGET, "combos " + combos);
    }

    @Test
    void fixClashesOnImc() throws Exception {
        List<Bind> binds = imc();
        assertEquals(307, binds.size());
        Layout layout = Layout.standard();
        Smart.Plan plan = Smart.plan(binds, Smart.Mode.FIX, Bind::placesOverlap, Set.of(), LOCKED, layout);
        report("Fix clashes", plan, layout);
        for (Smart.Move m : plan.moves()) {
            m.bind().current = m.to();
        }
        Set<String> after = new HashSet<>();
        plan.shares().forEach(sh -> after.add(sh.pair()));
        Clashes.find(binds, Bind::placesOverlap, after).forEach((b, l) -> System.out.println("LEFT " + b.name + " [" + b.modName + "] " + key(layout, b.current) + " with " + l));
        System.out.println("FIX: clashes before " + plan.clashesBefore() + ", after " + plan.clashesAfter() + ", moves " + plan.moves().size() + ", " + plan.score() + ", " + plan.millis() + " ms");
        assertEquals(0, plan.clashesAfter());
        quality(plan);
        assertTrue(plan.millis() < 3000);
    }

    @Test
    void fullLayoutOnImc() throws Exception {
        List<Bind> binds = imc();
        Layout layout = Layout.standard();
        Smart.Plan plan = Smart.plan(binds, Smart.Mode.FULL, Bind::placesOverlap, Set.of(), LOCKED, layout);
        report("Full layout", plan, layout);
        System.out.println("FULL: clashes before " + plan.clashesBefore() + ", after " + plan.clashesAfter() + ", moves " + plan.moves().size() + ", " + plan.score() + ", " + plan.millis() + " ms");
        assertEquals(0, plan.clashesAfter());
        quality(plan);
        assertTrue(plan.millis() < 5000);
    }

    @Test
    void secondRunChangesNothing() throws Exception {
        Layout layout = Layout.standard();
        for (Smart.Mode mode : Smart.Mode.values()) {
            List<Bind> binds = imc();
            Set<String> fine = new HashSet<>();
            Smart.Plan first = Smart.plan(binds, mode, Bind::placesOverlap, fine, LOCKED, layout);
            for (Smart.Move m : first.moves()) {
                m.bind().current = m.to();
            }
            first.shares().forEach(sh -> fine.add(sh.pair()));
            assertEquals(0, Clashes.find(binds, Bind::placesOverlap, fine).size(), mode + " leaves clashes");
            Smart.Plan second = Smart.plan(binds, mode, Bind::placesOverlap, fine, LOCKED, layout);
            System.out.println(mode + " second run: " + second.moves().size() + " moves");
            for (Smart.Move m : second.moves()) {
                System.out.println("   " + m.bind().name + " " + key(layout, m.from()) + " -> " + key(layout, m.to()) + " " + m.reason());
            }
            assertTrue(second.moves().size() <= (mode == Smart.Mode.FIX ? 0 : 3), mode + " second run moved " + second.moves().size());
        }
    }

    static List<Bind> real(boolean fresh) throws Exception {
        List<Bind> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(SmartTest.class.getResourceAsStream("/imc-real.tsv"), StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("	", -1);
                Combo def = Combo.load(f[6]);
                out.add(new Bind(f[0], f[1], f[2], f[3], Bind.Place.valueOf(f[4]), f[5], def, fresh ? def : Combo.load(f[7])));
            }
        }
        return out;
    }

    void realRun(String title, boolean fresh, Smart.Mode mode) throws Exception {
        this.realRun(title, fresh, mode, List.of());
    }

    Smart.Plan realRun(String title, boolean fresh, Smart.Mode mode, List<List<List<String>>> groups) throws Exception {
        List<Bind> binds = real(fresh);
        Layout layout = Layout.standard();
        Set<String> fine = new HashSet<>();
        Smart.Plan plan = Smart.plan(binds, mode, Bind::placesOverlap, fine, LOCKED, layout, new Smart.Rules(Map.of(), groups, true));
        report(title, plan, layout);
        System.out.println(title + ": clashes " + plan.clashesBefore() + " -> " + plan.clashesAfter() + ", moves " + plan.moves().size() + ", " + plan.score());
        assertEquals(0, plan.clashesAfter(), title);
        quality(plan);
        for (Smart.Move m : plan.moves()) {
            m.bind().current = m.to();
        }
        plan.shares().forEach(sh -> fine.add(sh.pair()));
        int combos = 0;
        for (Bind b : binds) {
            Smart.Situation sit = Smart.situation(b);
            if (b.current.mod() != Combo.NO_MOD && !b.current.equals(b.modDefault) && sit != Smart.Situation.SCREEN && sit != Smart.Situation.OWN_SCREEN && !LOCKED.test(b)) {
                combos++;
                if (mode == Smart.Mode.FULL) {
                    assertTrue(Smart.classify(b) != Smart.Kind.ABILITY, title + ": ability left on a combo: " + b.name);
                }
            }
        }
        System.out.println(title + ": made combos after " + combos);
        if (mode == Smart.Mode.FULL) {
            assertTrue(combos <= Smart.COMBO_BUDGET, title + ": combos after " + combos);
        }
        Smart.Plan again = Smart.plan(binds, mode, Bind::placesOverlap, fine, LOCKED, layout, new Smart.Rules(Map.of(), groups, true));
        StringBuilder sb = new StringBuilder();
        for (Smart.Move m : again.moves()) {
            sb.append(m.bind().name).append(' ').append(key(layout, m.from())).append("->").append(key(layout, m.to())).append(' ').append(m.reason()).append("; ");
        }
        assertEquals(0, again.moves().size(), title + " second run: " + sb);
        return plan;
    }

    @Test
    void noModifiersMeansNoCombos() throws Exception {
        List<Bind> binds = real(true);
        Smart.Plan plan = Smart.plan(binds, Smart.Mode.FULL, Bind::placesOverlap, new HashSet<>(), LOCKED, Layout.standard(), new Smart.Rules(Map.of(), List.of(), false));
        System.out.println("No modifiers: clashes " + plan.clashesBefore() + " -> " + plan.clashesAfter() + ", " + plan.score());
        assertTrue(plan.moves().stream().noneMatch(m -> m.to().mod() != Combo.NO_MOD), "a move went to a combo");
        assertEquals(0, plan.clashesAfter());
    }

    @Test
    void heldItemSlots() {
        Bind main = new Bind("key.simplyswords.mainhand_ability", "Use Mainhand Weapon Ability", "c", "Simply Swords", Bind.Place.GAME, "", Combo.NONE, Combo.NONE);
        Bind off = new Bind("key.simplyswords.offhand_ability", "Use Offhand Weapon Ability", "c", "Simply Swords", Bind.Place.GAME, "", Combo.NONE, Combo.NONE);
        Bind other = new Bind("key.otherblades.skill", "Weapon Skill", "c", "Other Blades", Bind.Place.GAME, "", Combo.key('R'), Combo.key('R'));
        Bind plain = new Bind("key.x.roll", "Roll", "c", "Rolls", Bind.Place.GAME, "", Combo.key('R'), Combo.key('R'));
        assertEquals("mainhand", Smart.gear(main));
        assertEquals("offhand", Smart.gear(off));
        assertEquals("mainhand", Smart.gear(other));
        assertTrue(Smart.share(main, other));
        assertTrue(!Smart.share(main, off));
        assertTrue(!Smart.share(other, plain));
    }

    @Test
    void packShareGroups() throws Exception {
        List<List<List<String>>> groups = List.of(List.of(List.of("@Iron's Spells 'n Spellbooks"), List.of("@Ars Nouveau")));
        Smart.Plan with = this.realRun("Real fresh full, Iron's and Ars share", true, Smart.Mode.FULL, groups);
        Smart.Plan without = Smart.plan(real(true), Smart.Mode.FULL, Bind::placesOverlap, new HashSet<>(), LOCKED, Layout.standard());
        long crossed = with.shares().stream().filter(sh -> !sh.a().modName.equals(sh.b().modName)
                && Set.of("Iron's Spells 'n Spellbooks", "Ars Nouveau").containsAll(Set.of(sh.a().modName, sh.b().modName))).count();
        System.out.println("Pack groups: " + with.score() + " vs " + without.score() + ", Iron's and Ars pairs sharing " + crossed);
        assertTrue(crossed > 0, "no Iron's and Ars pair shares a key");
    }

    @Test
    void realFreshFix() throws Exception {
        this.realRun("Real fresh fix", true, Smart.Mode.FIX);
    }

    @Test
    void realFreshFull() throws Exception {
        this.realRun("Real fresh full", true, Smart.Mode.FULL);
    }

    @Test
    void realAfterOldFull() throws Exception {
        this.realRun("Real after old full", false, Smart.Mode.FULL);
    }

    static Bind b(String id, String name, String mod, Combo def) {
        return new Bind(id, name, "c." + mod, mod, Bind.Place.ANY, "", def, def);
    }

    @Test
    void driverOverlayKeysAreNeverPlanned() {
        assertTrue(Smart.driverKey(Combo.key('Z', Combo.ALT)));
        assertTrue(Smart.driverKey(Combo.key('R', Combo.ALT)));
        assertTrue(Smart.driverKey(Combo.key(293, Combo.ALT)));
        assertTrue(!Smart.driverKey(Combo.key('V', Combo.ALT)));
        assertTrue(!Smart.driverKey(Combo.key('Z')));
        assertTrue(Smart.slots(Layout.standard(), true).stream().noneMatch(Smart::driverKey));
    }

    @Test
    void heroPowerSlotsShareAcrossMods() {
        Bind a = b("key.viltrumite.ability1", "Ability 1", "Viltrumite", Combo.key('R'));
        Bind c = b("key.marvel.ability1", "Ability #1", "Marvel Legacy", Combo.key('R'));
        Bind d = b("key.viltrumite.ability2", "Ability 2", "Viltrumite", Combo.key('G'));
        Bind cast = b("key.irons.quick_cast_3", "Quick Cast Slot 3", "Iron's", Combo.NONE);
        assertEquals("power 1", Smart.gear(a));
        assertTrue(Smart.share(a, c));
        assertTrue(!Smart.share(a, d));
        assertEquals(null, Smart.gear(cast));
    }

    @Test
    void ridingSharesWithAbilitiesNotMenusOrMovement() {
        Bind breath = b("key.dragon_fireAttack", "Dragon Breath", "Ice and Fire", Combo.key('R'));
        Bind roll = b("key.combatroll.roll", "Roll", "Combat Roll", Combo.key('R'));
        Bind map = b("key.xaero.map", "Open World Map", "Xaero", Combo.key('R'));
        Bind back = new Bind("key.back", "Walk Backwards", "key.categories.movement", "Minecraft", Bind.Place.GAME, "", Combo.key('S'), Combo.key('S'));
        Bind cloak = b("key.tardis.cloak", "Cloak (at the Helm)", "Time Vortex", Combo.key('I'));
        assertTrue(Smart.share(breath, roll));
        assertTrue(!Smart.share(breath, map));
        assertTrue(!Smart.share(cloak, back));
    }

    @Test
    void heldItemsShareButWeaponsNeverShareWithArmor() {
        Bind reload = b("key.scguns.reload", "Reload", "Scorched Guns", Combo.key('R'));
        Bind gauntlet = b("key.gauntlet.power", "Gauntlet Power", "infinity gauntlet", Combo.key('Y'));
        Bind sword = b("key.simplyswords.mainhand_ability", "Use Mainhand Weapon Ability", "Simply Swords", Combo.key('X'));
        Bind helmet = b("key.cataclysm.helmet_ability", "Helmet Ability", "Cataclysm", Combo.key('X'));
        assertEquals(Smart.Kind.ABILITY, Smart.classify(reload));
        assertEquals(Smart.Kind.RARE, Smart.classify(b("key.iris.reload", "Reload Shaders", "Iris", Combo.key('R'))));
        assertTrue(Smart.share(reload, gauntlet));
        assertTrue(!Smart.share(sword, helmet));
    }

    @Test
    void sameNamedTogglesShare() {
        Bind z1 = b("key.chloride.zoom", "Zoom", "Chloride", Combo.key('C'));
        Bind z2 = b("key.hexerei.zoom", "Zoom", "Hexerei", Combo.key('C'));
        assertTrue(Smart.share(z1, z2));
    }

    @Test
    void pairsLandSideBySide() {
        Layout layout = Layout.standard();
        List<Bind> binds = new ArrayList<>();
        Bind next = b("key.ars.next", "Next Slot", "Ars", Combo.key('X'));
        Bind prev = b("key.ars.prev", "Previous Slot", "Ars", Combo.key('Z'));
        binds.add(next);
        binds.add(prev);
        binds.add(b("key.a.x", "Big Attack", "A", Combo.key('X')));
        binds.add(b("key.b.z", "Strike Hard", "B", Combo.key('Z')));
        for (String[] v : new String[][] {{"key.forward", "W"}, {"key.left", "A"}, {"key.back", "S"}, {"key.right", "D"}, {"key.drop", "Q"}, {"key.inventory", "E"}}) {
            binds.add(new Bind(v[0], v[0], "key.categories.movement", "Minecraft", Bind.Place.GAME, "", Combo.key(v[1].charAt(0)), Combo.key(v[1].charAt(0))));
        }
        Smart.Plan plan = Smart.plan(binds, Smart.Mode.FIX, Bind::placesOverlap, new HashSet<>(), LOCKED, layout);
        Map<Bind, Combo> to = new HashMap<>();
        plan.moves().forEach(m -> to.put(m.bind(), m.to()));
        Combo n = to.getOrDefault(next, next.current);
        Combo p = to.getOrDefault(prev, prev.current);
        System.out.println("pair: next " + key(layout, n) + ", previous " + key(layout, p));
        assertTrue(Smart.partners(n, layout).contains(p), "next " + key(layout, n) + " and previous " + key(layout, p) + " are not side by side");
    }
}
