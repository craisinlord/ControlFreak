package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class SoftTest {
    private static Bind bind(String id, String name, String mod, Combo key) {
        return new Bind(id, name, "key.categories." + mod, mod, Bind.Place.ANY, "Anywhere", key, key);
    }

    private static Clashes.Found sort(List<Bind> binds, Set<String> fine, Smart.Rules rules) {
        return Clashes.sort(binds, Bind::placesOverlap, fine, Smart.softener(binds, SmartTest.LOCKED, rules));
    }

    private static Smart.Rules rules(boolean allFire, Set<String> real) {
        return new Smart.Rules(Map.of(), List.of(), true, allFire, real);
    }

    @Test
    void twoModsGunReloadsAreProbablyFine() {
        Bind a = bind("key.guna.reload", "Reload", "Gun Mod A", Combo.key('R'));
        Bind b = bind("key.gunb.reload", "Reload Gun", "Gun Mod B", Combo.key('R'));
        Clashes.Found f = sort(List.of(a, b), Set.of(), rules(true, Set.of()));
        assertTrue(f.hard().isEmpty());
        assertEquals(List.of(b), f.soft().get(a));
        assertEquals(Clashes.Why.OWN_ITEM, f.why(a, b));
    }

    @Test
    void realBeatsTheGuess() {
        Bind a = bind("key.guna.reload", "Reload", "Gun Mod A", Combo.key('R'));
        Bind b = bind("key.gunb.reload", "Reload Gun", "Gun Mod B", Combo.key('R'));
        Clashes.Found f = sort(List.of(a, b), Set.of(), rules(true, Set.of(Clashes.pair(a.id, b.id))));
        assertEquals(List.of(b), f.hard().get(a));
        assertTrue(f.soft().isEmpty());
        assertNull(f.why(a, b));
    }

    @Test
    void fineBeatsEverything() {
        Bind a = bind("key.guna.reload", "Reload", "Gun Mod A", Combo.key('R'));
        Bind b = bind("key.gunb.reload", "Reload Gun", "Gun Mod B", Combo.key('R'));
        String pair = Clashes.pair(a.id, b.id);
        Clashes.Found f = sort(List.of(a, b), Set.of(pair), rules(true, Set.of(pair)));
        assertTrue(f.hard().isEmpty());
        assertTrue(f.soft().isEmpty());
    }

    @Test
    void menuBindNextToWorldBind() {
        Bind a = bind("key.viewer.recipe", "Show Recipe", "Recipe Viewer", Combo.key('F'));
        Bind b = bind("key.magic.cast", "Cast Spell", "Magic Mod", Combo.key('F'));
        Clashes.Found f = sort(List.of(a, b), Set.of(), rules(true, Set.of()));
        assertEquals(Clashes.Why.MENU, f.why(a, b));
    }

    @Test
    void twoWorldAbilitiesStayRed() {
        Bind a = bind("key.magic.cast", "Cast Spell", "Magic Mod", Combo.key('F'));
        Bind b = bind("key.dash.dash", "Dash", "Dash Mod", Combo.key('F'));
        Clashes.Found f = sort(List.of(a, b), Set.of(), rules(true, Set.of()));
        assertEquals(List.of(b), f.hard().get(a));
    }

    @Test
    void noGuessesOnFabricButPackSharesStay() {
        Bind a = bind("key.guna.reload", "Reload", "Gun Mod A", Combo.key('R'));
        Bind b = bind("key.gunb.reload", "Reload Gun", "Gun Mod B", Combo.key('R'));
        assertEquals(List.of(b), sort(List.of(a, b), Set.of(), rules(false, Set.of())).hard().get(a));
        Smart.Rules pack = new Smart.Rules(Map.of(), List.of(List.of(List.of("@Gun Mod A"), List.of("@Gun Mod B"))), true, false, Set.of());
        Clashes.Found f = sort(List.of(a, b), Set.of(), pack);
        assertEquals(Clashes.Why.PACK, f.why(a, b));
    }

    private static Bind any(String id, String name, String mod, Combo key) {
        return bind(id, name, mod, key);
    }

    @Test
    void tableGuessMakesASortKeyProbablyFine() {
        Bind sort = any("quark.keybind.sort_player", "Sort Player Inventory", "Quark", Combo.key('G'));
        Bind roll = any("key.combatroll.roll", "Roll", "Combat Roll", Combo.key('G'));
        List<Bind> binds = List.of(sort, roll);
        assertEquals(List.of(roll), sort(binds, Set.of(), rules(true, Set.of())).hard().get(sort));
        Places.apply(binds, Map.of());
        assertEquals(Places.From.TABLE, sort.guess.from());
        assertEquals(Bind.Place.GAME, roll.guess.place());
        assertEquals(Clashes.Why.GUESSED, sort(binds, Set.of(), rules(true, Set.of())).why(sort, roll));
        assertEquals(Clashes.Why.GUESSED, sort(binds, Set.of(), rules(false, Set.of())).why(sort, roll));
    }

    @Test
    void packPlacesBeatTheTable() {
        Bind sort = any("quark.keybind.sort_player", "Sort Player Inventory", "Quark", Combo.key('G'));
        Bind roll = any("key.combatroll.roll", "Roll", "Combat Roll", Combo.key('G'));
        List<Bind> binds = List.of(sort, roll);
        Places.apply(binds, Map.of("@Quark", Bind.Place.GAME));
        assertEquals(Places.From.PACK, sort.guess.from());
        assertEquals(List.of(roll), sort(binds, Set.of(), rules(true, Set.of())).hard().get(sort));
    }

    @Test
    void twoWorldGuessesStayRedAndRealContextsAreNotGuessed() {
        Bind a = any("key.magic.cast", "Cast Spell", "Magic Mod", Combo.key('F'));
        Bind b = any("key.dash.dash", "Dash", "Dash Mod", Combo.key('F'));
        Bind gui = new Bind("key.x.y", "Y", "c", "X", Bind.Place.GUI, "In menus", Combo.key('F'), Combo.key('F'));
        Places.apply(List.of(a, b, gui), Map.of());
        assertNull(gui.guess);
        assertFalse(Places.apart(a, b));
        assertTrue(Places.apart(a, gui));
        assertEquals(Bind.Place.GUI, Places.parse("menu"));
        assertEquals(Bind.Place.GAME, Places.parse("World"));
        assertNull(Places.parse("sometimes"));
        Bind gadget = new Bind("key.gadget.range", "Range", "c", "Building Gadgets 2", Bind.Place.OTHER, "Special", Combo.key('F'), Combo.key('F'));
        Places.apply(List.of(a, gadget), Map.of());
        assertNull(gadget.guess);
        assertFalse(Places.apart(a, gadget));
        Bind jei = new Bind("key.jei.showRecipe", "Show Recipe", "c", "Just Enough Items", Bind.Place.OTHER, "Special", Combo.key('F'), Combo.key('F'));
        Places.apply(List.of(a, jei), Map.of());
        assertEquals(Places.From.TABLE, jei.guess.from());
        assertTrue(Places.apart(a, jei));
    }

    @ParameterizedTest
    @CsvSource({"boogaloo.tsv,false,true", "boogaloo.tsv,true,true", "boogaloo.tsv,true,false", "intmc-before.tsv,false,true", "intmc-before.tsv,true,true",
            "intmc-before.tsv,true,false", "imc-real.tsv,false,true", "imc-real.tsv,true,true"})
    void packLists(String file, boolean guesses, boolean allFire) throws Exception {
        List<Bind> binds = PackTest.load(file, false);
        if (guesses) {
            Places.apply(binds, Map.of());
        }
        file = file + (guesses ? " with guesses" : "") + (allFire ? "" : " as on fabric");
        Set<String> fine = new HashSet<>(Clashes.VANILLA_FINE);
        Smart.Rules rules = rules(allFire, Set.of());
        Map<Bind, List<Bind>> before = Clashes.find(binds, Bind::placesOverlap, fine);
        Clashes.Found f = sort(binds, fine, rules);
        int pairsBefore = before.values().stream().mapToInt(List::size).sum() / 2;
        int hard = f.hard().values().stream().mapToInt(List::size).sum() / 2;
        int soft = f.soft().values().stream().mapToInt(List::size).sum() / 2;
        System.out.println(file + ": pairs " + pairsBefore + " -> " + hard + " conflicts + " + soft + " probably fine; binds " + before.size() + " -> " + f.hard().size());
        assertEquals(pairsBefore, hard + soft, file);
        Map<Clashes.Why, Long> byWhy = new java.util.TreeMap<>();
        f.why().values().forEach(w -> byWhy.merge(w, 1L, Long::sum));
        System.out.println(file + ": reasons " + byWhy);
        if (System.getenv("SOFT_DUMP") != null) {
            f.soft().forEach((x, l) -> l.forEach(y -> { if (x.id.compareTo(y.id) < 0) System.out.println("  SOFT " + f.why(x, y) + ": " + x.name + " [" + x.modName + "] / " + y.name + " [" + y.modName + "] on " + x.current.save()); }));
        }
        Smart.Plan fix = Smart.plan(binds, Smart.Mode.FIX, Bind::placesOverlap, fine, SmartTest.LOCKED, Layout.standard(), rules);
        assertEquals(f.hard().size(), fix.clashesBefore(), file);
        for (Smart.Move m : fix.moves()) {
            boolean softOnly = f.soft().containsKey(m.bind()) && !f.hard().containsKey(m.bind());
            assertFalse(softOnly && m.reason() == Smart.Reason.CLASH, file + ": fix moved probably fine " + m.bind().name);
        }
    }
}
