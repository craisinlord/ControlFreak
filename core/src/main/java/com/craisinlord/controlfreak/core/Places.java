package com.craisinlord.controlfreak.core;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Places {
    public enum From { PACK, TABLE, NAME }

    public record Guess(Bind.Place place, From from) {
    }

    public static final Map<String, Bind.Place> TABLE = table(
            "@Just Enough Items", "@EMI", "@Roughly Enough Items", "@Inventory Essentials", "@Item Scroller", "@Reliable Remover",
            "@Great Scrollable Tooltips", "@Scrollable Tooltips",
            "quark.keybind.sort_player", "quark.keybind.sort_container",
            "keybind.sophisticatedcore.sort", "key.travelersbackpack.sort",
            "key.refinedstorage.focus_search_bar", "key.refinedstorage.clear_crafting_grid_matrix_to_inventory",
            "gui.xaero_map_zoom_in", "gui.xaero_map_zoom_out", "xaeroplus.gui.world_map.start_drawing",
            "xaeroplus.keybind.world_map_baritone_elytra_here", "xaeroplus.keybind.world_map_baritone_goal_here", "xaeroplus.keybind.world_map_baritone_path_here");

    private Places() {
    }

    private static Map<String, Bind.Place> table(String... menuOnly) {
        Map<String, Bind.Place> out = new LinkedHashMap<>();
        for (String entry : menuOnly) {
            out.put(entry, Bind.Place.GUI);
        }
        return Map.copyOf(out);
    }

    public static Bind.Place parse(String word) {
        return switch (word.trim().toUpperCase(Locale.ROOT)) {
            case "GUI", "MENU", "SCREEN" -> Bind.Place.GUI;
            case "GAME", "WORLD", "IN_GAME" -> Bind.Place.GAME;
            default -> null;
        };
    }

    public static void apply(Collection<Bind> binds, Map<String, Bind.Place> pack) {
        for (Bind b : binds) {
            b.guess = guess(b, pack);
        }
    }

    public static Guess guess(Bind b, Map<String, Bind.Place> pack) {
        if (b.place != Bind.Place.ANY && b.place != Bind.Place.OTHER) {
            return null;
        }
        Bind.Place p = lookup(b, pack);
        if (p != null) {
            return new Guess(p, From.PACK);
        }
        p = lookup(b, TABLE);
        if (p != null) {
            return new Guess(p, From.TABLE);
        }
        if (b.place == Bind.Place.OTHER) {
            return null;
        }
        p = Smart.nameGuess(b);
        return p == null ? null : new Guess(p, From.NAME);
    }

    private static Bind.Place lookup(Bind b, Map<String, Bind.Place> map) {
        Bind.Place p = map.get(b.id);
        if (p != null) {
            return p;
        }
        for (Map.Entry<String, Bind.Place> e : map.entrySet()) {
            if (e.getKey().startsWith("@") && e.getKey().substring(1).equalsIgnoreCase(b.modName)) {
                return e.getValue();
            }
        }
        return null;
    }

    public static Bind.Place where(Bind b) {
        return b.guess != null ? b.guess.place() : b.place;
    }

    private static boolean menu(Bind.Place p) {
        return p == Bind.Place.GUI;
    }

    public static boolean apart(Bind a, Bind b) {
        if (a.guess == null && b.guess == null) {
            return false;
        }
        Bind.Place x = where(a);
        Bind.Place y = where(b);
        return (menu(x) && y == Bind.Place.GAME) || (menu(y) && x == Bind.Place.GAME);
    }
}
