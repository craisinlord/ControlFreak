package com.craisinlord.controlfreak.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

// the player's own keys, kept outside every instance so each new pack starts with them
public final class Personal {
    public static final String FILE = "personal.json";

    public static final class Data {
        public boolean autoApply = true;
        public final Map<String, Combo> keys = new LinkedHashMap<>();
        public final Set<String> pinned = new LinkedHashSet<>();
        public final Set<String> hidden = new LinkedHashSet<>();
        public final Set<String> hiddenCats = new LinkedHashSet<>();
        public final Set<String> fine = new LinkedHashSet<>();
        public String layout;
        public Boolean numpad;
        public String groupBy;
        public List<Wheels.Wheel> wheels;
        public List<TapHolds.Key> tapHolds;
        public Integer holdMs;
    }

    public enum Status { NEW, CHANGED, REMOVE }

    // one row of a preview: on save "to" goes in the file, on apply it goes on the bind
    public record Line(Bind bind, Combo from, Combo to, Status status, boolean byHand) {
    }

    private Personal() {
    }

    // what Save would write; binds already the same in the file are left out
    public static List<Line> saveLines(Data d, Collection<Bind> binds, Set<String> byHand, Function<Bind, Combo> packKey) {
        List<Line> out = new ArrayList<>();
        for (Bind b : binds) {
            Combo old = d.keys.get(b.id);
            Combo cur = b.current;
            boolean hand = byHand.contains(b.id);
            if (old != null && old.equals(cur)) {
                continue;
            }
            boolean backToPack = cur.equals(packKey.apply(b));
            if (old != null && hand && backToPack) {
                // put back to what this pack gives anyway, nothing personal left
                out.add(new Line(b, old, cur, Status.REMOVE, true));
            } else if (hand || !backToPack) {
                out.add(new Line(b, old == null ? Combo.NONE : old, cur, old == null ? Status.NEW : Status.CHANGED, hand));
            }
        }
        return out;
    }

    // what Apply would change in this pack
    public static List<Line> applyLines(Data d, Collection<Bind> binds, Set<String> byHand, UnaryOperator<Combo> fit) {
        List<Line> out = new ArrayList<>();
        for (Bind b : binds) {
            Combo want = d.keys.get(b.id);
            if (want == null) {
                continue;
            }
            want = fit.apply(want);
            if (!want.equals(b.current)) {
                out.add(new Line(b, b.current, want, Status.CHANGED, byHand.contains(b.id)));
            }
        }
        return out;
    }

    public static void merge(Data d, Collection<Line> picked) {
        for (Line l : picked) {
            if (l.status() == Status.REMOVE) {
                d.keys.remove(l.bind().id);
            } else {
                d.keys.put(l.bind().id, l.to());
            }
        }
    }

    // ids this pack knows get the pack's answer, the rest stay for other packs
    public static void mergeScoped(Set<String> file, Collection<String> here, Predicate<String> known) {
        file.removeIf(known);
        for (String id : here) {
            if (known.test(id)) {
                file.add(id);
            }
        }
    }

    // only binds nobody touched move: a key still on the pack's choice, or on what we put there last time
    public static List<String> auto(Data d, Map<String, Combo> applied, Profiles.Access access, Function<String, Combo> packKey, UnaryOperator<Combo> fit) {
        Map<String, Combo> want = new LinkedHashMap<>();
        d.keys.forEach((id, c) -> want.put(id, fit.apply(c)));
        return PackRules.apply(want, applied, access, packKey);
    }

    public static Path folder(Function<String, String> env, Function<String, String> props) {
        String own = blank(props.apply("control_freak.home")) ? env.apply("CONTROL_FREAK_HOME") : props.apply("control_freak.home");
        if (!blank(own)) {
            return Path.of(own);
        }
        String os = props.apply("os.name") == null ? "" : props.apply("os.name").toLowerCase(Locale.ROOT);
        Path home = Path.of(props.apply("user.home") == null ? "." : props.apply("user.home"));
        Path base;
        if (os.contains("win")) {
            String appData = env.apply("APPDATA");
            base = blank(appData) ? home.resolve("AppData").resolve("Roaming") : Path.of(appData);
        } else if (os.contains("mac")) {
            base = home.resolve("Library").resolve("Application Support");
        } else {
            String xdg = env.apply("XDG_CONFIG_HOME");
            base = blank(xdg) ? home.resolve(".config") : Path.of(xdg);
        }
        return base.resolve("control_freak");
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
