package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class PackRules {
    private PackRules() {
    }

    public static List<String> apply(Map<String, Combo> packKeys, Map<String, Combo> applied, Profiles.Access access, Function<String, Combo> modDefault) {
        List<String> changed = new ArrayList<>();
        for (Map.Entry<String, Combo> e : packKeys.entrySet()) {
            String id = e.getKey();
            Combo want = e.getValue();
            Combo now = access.get(id);
            if (now == null) {
                continue;
            }
            Combo before = applied.get(id);
            Combo untouched = before == null ? modDefault.apply(id) : before;
            if (want.equals(before)) {
                continue;
            }
            // only move keys the player never touched, a pack update mustnt undo their choice
            if (now.equals(untouched) && !now.equals(want)) {
                access.set(id, want);
                changed.add(id);
            }
            applied.put(id, want);
        }
        return changed;
    }
}
