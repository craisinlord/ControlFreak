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

    public enum Why { PACK, SAME_MOD, COPIES, MENU, OWN_SCREEN, RIDING, MOUNTS, TALK, SAME_TOGGLE, SAME_SLOT, OWN_ITEM, GUESSED }

    public interface Soft {
        Why why(Bind a, Bind b);
    }

    public record Found(Map<Bind, List<Bind>> hard, Map<Bind, List<Bind>> soft, Map<String, Why> why) {
        public static final Found NONE = new Found(Map.of(), Map.of(), Map.of());

        public Why why(Bind a, Bind b) {
            return this.why.get(pair(a.id, b.id));
        }
    }

    public static final Set<String> VANILLA_FINE = Set.of(pair("key.pickItem", "key.spectatorHotbar"));

    private Clashes() {
    }

    public static String pair(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    public static Map<Bind, List<Bind>> find(Collection<Bind> binds, Overlap overlap, Set<String> fine) {
        return sort(binds, overlap, fine, null).hard();
    }

    public static Found sort(Collection<Bind> binds, Overlap overlap, Set<String> fine, Soft soft) {
        Map<Combo, List<Bind>> byCombo = new HashMap<>();
        for (Bind bind : binds) {
            if (!bind.current.isNone()) {
                byCombo.computeIfAbsent(bind.current, c -> new ArrayList<>()).add(bind);
            }
        }
        Map<Bind, List<Bind>> hard = new HashMap<>();
        Map<Bind, List<Bind>> soft2 = new HashMap<>();
        Map<String, Why> why = new HashMap<>();
        for (List<Bind> group : byCombo.values()) {
            if (group.size() < 2) {
                continue;
            }
            for (int i = 0; i < group.size(); i++) {
                for (int j = i + 1; j < group.size(); j++) {
                    Bind a = group.get(i);
                    Bind b = group.get(j);
                    String pair = pair(a.id, b.id);
                    if (!overlap.overlap(a, b) || fine.contains(pair)) {
                        continue;
                    }
                    Why w = soft == null ? null : soft.why(a, b);
                    Map<Bind, List<Bind>> into = w == null ? hard : soft2;
                    if (w != null) {
                        why.put(pair, w);
                    }
                    into.computeIfAbsent(a, x -> new ArrayList<>()).add(b);
                    into.computeIfAbsent(b, x -> new ArrayList<>()).add(a);
                }
            }
        }
        return new Found(hard, soft2, why);
    }

    public static int keysInClash(Map<Bind, List<Bind>> clashes) {
        return (int) clashes.keySet().stream().map(b -> b.current).distinct().count();
    }
}
