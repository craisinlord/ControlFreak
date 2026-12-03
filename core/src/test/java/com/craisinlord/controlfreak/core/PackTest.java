package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PackTest {
    static List<Bind> load(String file, boolean fresh) throws Exception {
        InputStream in = PackTest.class.getResourceAsStream("/" + file);
        Assumptions.assumeTrue(in != null, file + " missing");
        List<Bind> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                Combo def = Combo.load(f[6]);
                out.add(new Bind(f[0], f[1], f[2], f[3], Bind.Place.valueOf(f[4]), f[5], def, fresh ? def : Combo.load(f[7])));
            }
        }
        return out;
    }

    @ParameterizedTest
    @CsvSource({"intmc-before.tsv,false,FIX", "intmc-before.tsv,false,FULL", "intmc-pack.tsv,true,FIX", "intmc-pack.tsv,true,FULL",
            "boogaloo.tsv,true,FIX", "boogaloo.tsv,true,FULL", "boogaloo.tsv,false,FIX", "boogaloo.tsv,false,FULL"})
    void pack(String file, boolean fresh, Smart.Mode mode) throws Exception {
        List<Bind> binds = load(file, fresh);
        Layout layout = Layout.standard();
        Set<String> fine = new HashSet<>(Clashes.VANILLA_FINE);
        Smart.Plan plan = Smart.plan(binds, mode, Bind::placesOverlap, fine, SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), true));
        String title = file.replace(".tsv", "") + (fresh ? " fresh " : " current ") + mode.name().toLowerCase();
        SmartTest.report(title, plan, layout);
        System.out.println(title + ": clashes " + plan.clashesBefore() + " -> " + plan.clashesAfter() + ", moves " + plan.moves().size() + ", " + plan.score() + ", " + plan.millis() + " ms");
        assertEquals(0, plan.clashesAfter(), title);
        SmartTest.quality(plan);
        for (Smart.Move m : plan.moves()) {
            m.bind().current = m.to();
        }
        plan.shares().forEach(sh -> fine.add(sh.pair()));
        Smart.Plan again = Smart.plan(binds, mode, Bind::placesOverlap, fine, SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), true));
        StringBuilder sb = new StringBuilder();
        for (Smart.Move m : again.moves()) {
            sb.append(m.bind().name).append(' ').append(SmartTest.key(layout, m.from())).append("->").append(SmartTest.key(layout, m.to())).append("; ");
        }
        assertTrue(again.moves().isEmpty(), title + " second run: " + sb);
    }

    @ParameterizedTest
    @CsvSource({"intmc-pack.tsv,FIX", "intmc-pack.tsv,FULL", "boogaloo.tsv,FIX", "boogaloo.tsv,FULL"})
    void noGuessedSharesWhenOneBindFiresPerKey(String file, Smart.Mode mode) throws Exception {
        Layout layout = Layout.standard();
        Smart.Plan multi = Smart.plan(load(file, true), mode, Bind::placesOverlap, new HashSet<>(Clashes.VANILLA_FINE), SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), true, true));
        List<Bind> binds = load(file, true);
        Set<String> fine = new HashSet<>(Clashes.VANILLA_FINE);
        Smart.Plan plan = Smart.plan(binds, mode, Bind::placesOverlap, fine, SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), true, false));
        System.out.println(file + " one-fire " + mode + ": moves " + plan.moves().size() + " (all-fire " + multi.moves().size() + "), shares " + plan.shares().size() + " (all-fire " + multi.shares().size() + "), " + plan.score());
        assertEquals(0, plan.clashesAfter());
        int world = 0;
        for (Smart.Move m : plan.moves()) {
            if (!m.to().isNone() && m.to().mod() != Combo.NO_MOD && !m.to().equals(m.bind().modDefault)) {
                assertTrue(m.kind() != Smart.Kind.ABILITY, "ability on a combo: " + m.bind().name);
                Smart.Situation sit = Smart.situation(m.bind());
                if (sit != Smart.Situation.SCREEN && sit != Smart.Situation.OWN_SCREEN) {
                    world++;
                    assertTrue(m.to().mod() == Combo.ALT, "shift or ctrl outside screens: " + m.bind().name);
                }
            }
        }
        assertTrue(world <= Smart.COMBO_BUDGET, "alt combos " + world);
        Smart.Plan plain = Smart.plan(load(file, true), mode, Bind::placesOverlap, new HashSet<>(Clashes.VANILLA_FINE), SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), false, false));
        assertEquals(0, plain.clashesAfter());
        System.out.println(file + " fabric no amecs " + mode + ": moves " + plain.moves().size() + ", " + plain.score());
        assertTrue(plan.shares().size() < multi.shares().size());
        for (Smart.Share sh : plan.shares()) {
            boolean kept = sh.a().modDefault.equals(sh.a().current) && sh.b().modDefault.equals(sh.b().current);
            assertTrue(kept, "guessed share " + sh.a().name + " + " + sh.b().name);
        }
        for (Smart.Move m : plan.moves()) {
            m.bind().current = m.to();
        }
        plan.shares().forEach(sh -> fine.add(sh.pair()));
        Smart.Plan again = Smart.plan(binds, mode, Bind::placesOverlap, fine, SmartTest.LOCKED, layout, new Smart.Rules(Map.of(), List.of(), true, false));
        assertTrue(again.moves().isEmpty());
    }
}
