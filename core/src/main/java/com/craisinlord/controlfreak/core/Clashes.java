package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Clashes {
    public interface Overlap {
        boolean overlap(Bind a, Bind b);
    }

    // vanilla puts these on one key itself, they never fire in the same place
    public static final Set<String> VANILLA_FINE = Set.of(pair("key.pickItem", "key.spectatorHotbar"));

    private Clashes() {
    }

    public static String pair(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    public static Map<Bind, List<Bind>> find(Collection<Bind> binds, Overlap overlap, Set<String> fine) {
        Map<Combo, List<Bind>> byCombo = new HashMap<>();
        for (Bind bind : binds) {
            if (!bind.current.isNone()) {
                byCombo.computeIfAbsent(bind.current, c -> new ArrayList<>()).add(bind);
            }
        }
        Map<Bind, List<Bind>> out = new HashMap<>();
        for (List<Bind> group : byCombo.values()) {
            if (group.size() < 2) {
                continue;
            }
            for (int i = 0; i < group.size(); i++) {
                for (int j = i + 1; j < group.size(); j++) {
                    Bind a = group.get(i);
                    Bind b = group.get(j);
                    if (overlap.overlap(a, b) && !fine.contains(pair(a.id, b.id))) {
                        out.computeIfAbsent(a, x -> new ArrayList<>()).add(b);
                        out.computeIfAbsent(b, x -> new ArrayList<>()).add(a);
                    }
                }
            }
        }
        return out;
    }

    public static int keysInClash(Map<Bind, List<Bind>> clashes) {
        return (int) clashes.keySet().stream().map(b -> b.current).distinct().count();
    }
}
