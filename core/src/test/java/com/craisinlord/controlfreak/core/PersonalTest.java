package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PersonalTest {
    private static final Combo M = Combo.key('M');
    private static final Combo B = Combo.key('B');
    private static final Combo J = Combo.key('J');
    private static final Combo K = Combo.key('K');

    private static Bind bind(String id, Combo def, Combo cur) {
        return new Bind(id, id, "cat", "mod", Bind.Place.ANY, "", def, cur);
    }

    private static final class Keys implements Profiles.Access {
        final Map<String, Combo> map = new HashMap<>();

        @Override
        public Combo get(String id) {
            return this.map.get(id);
        }

        @Override
        public void set(String id, Combo combo) {
            this.map.put(id, combo);
        }
    }

    @Test
    void saveKeepsBindsFromOtherPacks() {
        Personal.Data d = new Personal.Data();
        d.keys.put("other.pack.bind", K);
        List<Bind> binds = List.of(bind("map", J, M));
        List<Personal.Line> lines = Personal.saveLines(d, binds, Set.of("map"), b -> b.modDefault);
        assertEquals(1, lines.size());
        assertEquals(Personal.Status.NEW, lines.get(0).status());
        Personal.merge(d, lines);
        assertEquals(M, d.keys.get("map"));
        assertEquals(K, d.keys.get("other.pack.bind"));
    }

    @Test
    void saveSkipsSameAndOffersRemove() {
        Personal.Data d = new Personal.Data();
        d.keys.put("same", M);
        d.keys.put("reset", B);
        List<Bind> binds = List.of(bind("same", J, M), bind("reset", J, J), bind("untouched", J, J));
        List<Personal.Line> lines = Personal.saveLines(d, binds, Set.of("same", "reset"), b -> b.modDefault);
        assertEquals(1, lines.size());
        assertEquals(Personal.Status.REMOVE, lines.get(0).status());
        Personal.merge(d, lines);
        assertFalse(d.keys.containsKey("reset"));
    }

    @Test
    void saveMarksMovedButNotHandSet() {
        Personal.Data d = new Personal.Data();
        List<Bind> binds = List.of(bind("smart", J, K), bind("pack", J, B));
        // pack put "pack" on B, Smart Keys moved "smart" to K
        List<Personal.Line> lines = Personal.saveLines(d, binds, Set.of(), b -> b.id.equals("pack") ? B : b.modDefault);
        assertEquals(1, lines.size());
        assertEquals("smart", lines.get(0).bind().id);
        assertFalse(lines.get(0).byHand());
    }

    @Test
    void applyLinesOnlyForBindsHere() {
        Personal.Data d = new Personal.Data();
        d.keys.put("map", M);
        d.keys.put("gone", K);
        d.keys.put("already", B);
        List<Bind> binds = List.of(bind("map", J, J), bind("already", J, B));
        List<Personal.Line> lines = Personal.applyLines(d, binds, Set.of(), c -> c);
        assertEquals(1, lines.size());
        assertEquals(M, lines.get(0).to());
    }

    @Test
    void autoBeatsPackButNotPlayer() {
        Personal.Data d = new Personal.Data();
        d.keys.put("map", M);
        d.keys.put("bag", B);
        Keys live = new Keys();
        live.map.put("map", K); // pack put it on K
        live.map.put("bag", J); // player moved it to J
        Map<String, Combo> pack = Map.of("map", K, "bag", K);
        Map<String, Combo> applied = new LinkedHashMap<>();
        List<String> changed = Personal.auto(d, applied, live, pack::get, c -> c);
        assertEquals(List.of("map"), changed);
        assertEquals(M, live.get("map"));
        assertEquals(J, live.get("bag"));
    }

    @Test
    void autoFollowsFileEditsOnlyForUntouched() {
        Personal.Data d = new Personal.Data();
        d.keys.put("a", M);
        d.keys.put("b", M);
        Keys live = new Keys();
        live.map.put("a", J);
        live.map.put("b", J);
        Map<String, Combo> applied = new LinkedHashMap<>();
        Personal.auto(d, applied, live, id -> J, c -> c);
        live.set("b", K); // player changes b in this instance
        d.keys.put("a", B);
        d.keys.put("b", B);
        Personal.auto(d, applied, live, id -> J, c -> c);
        assertEquals(B, live.get("a"));
        assertEquals(K, live.get("b"));
    }

    @Test
    void autoFitsCombos() {
        Personal.Data d = new Personal.Data();
        d.keys.put("a", Combo.key('M', 1));
        Keys live = new Keys();
        live.map.put("a", J);
        Personal.auto(d, new LinkedHashMap<>(), live, id -> J, Combo::plain);
        assertEquals(M, live.get("a"));
    }

    @Test
    void mergeScopedKeepsUnknown() {
        Set<String> file = new LinkedHashSet<>(List.of("here.unpinned", "elsewhere"));
        Personal.mergeScoped(file, List.of("here.pinned"), id -> id.startsWith("here."));
        assertEquals(Set.of("elsewhere", "here.pinned"), file);
    }

    @Test
    void folderPerOs() {
        Map<String, String> env = new HashMap<>();
        Map<String, String> props = new HashMap<>();
        props.put("user.home", "/home/p");
        props.put("os.name", "Linux");
        assertEquals(Path.of("/home/p/.config/control_freak"), Personal.folder(env::get, props::get));
        env.put("XDG_CONFIG_HOME", "/xdg");
        assertEquals(Path.of("/xdg/control_freak"), Personal.folder(env::get, props::get));
        props.put("os.name", "Mac OS X");
        assertEquals(Path.of("/home/p/Library/Application Support/control_freak"), Personal.folder(env::get, props::get));
        props.put("os.name", "Windows 11");
        env.put("APPDATA", "C:/Users/p/AppData/Roaming");
        assertEquals(Path.of("C:/Users/p/AppData/Roaming/control_freak"), Personal.folder(env::get, props::get));
        env.put("CONTROL_FREAK_HOME", "/sync/cf");
        assertEquals(Path.of("/sync/cf"), Personal.folder(env::get, props::get));
        props.put("control_freak.home", "/prop/cf");
        assertTrue(Personal.folder(env::get, props::get).endsWith(Path.of("prop", "cf")));
    }
}
