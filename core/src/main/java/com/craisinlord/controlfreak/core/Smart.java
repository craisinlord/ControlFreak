package com.craisinlord.controlfreak.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Smart {
    public enum Mode { FIX, FULL }

    public enum Kind {
        ABILITY(1.0), MENU(0.6), TOGGLE(0.45), SCREEN(0.3), OTHER(0.35), RARE(0.08);

        public final double weight;

        Kind(double weight) {
            this.weight = weight;
        }
    }

    public enum Situation { NORMAL, SCREEN, OWN_SCREEN, RIDING, TALK }

    public enum Reason { CLASH, NEAR, NAME, DEFAULT, BETTER, SLOT, RARE, NO_ROOM, PAIR }

    public record Move(Bind bind, Combo from, Combo to, Kind kind, Reason reason, String detail) {
    }

    public record Share(Bind a, Bind b, Combo key) {
        public String pair() {
            return Clashes.pair(this.a.id, this.b.id);
        }
    }

    public record Score(int plain, int combo, int freed, int shared) {
    }

    public record Plan(List<Move> moves, int clashesBefore, int clashesAfter, Map<Bind, Kind> kinds, long millis, List<Share> shares, Score score) {
    }

    public static final Set<Combo> RESERVED = Set.of(Combo.key(256), Combo.key(290), Combo.key(291), Combo.key(292), Combo.key(300), Combo.mouse(0), Combo.mouse(1), Combo.mouse(2));
    public static final int COMBO_BUDGET = 6;
    private static final Set<String> VANILLA_CORE = Set.of("key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.drop",
            "key.inventory", "key.chat", "key.playerlist", "key.pickItem", "key.command", "key.swapOffhand", "key.togglePerspective", "key.screenshot", "key.fullscreen");
    public static final Set<String> VANILLA_SPARE = Set.of("key.saveToolbarActivator", "key.loadToolbarActivator", "key.socialInteractions", "key.smoothCamera", "key.spectatorOutlines");
    private static final Set<Integer> MODIFIER_KEYS = Set.of(340, 341, 342, 343, 344, 345, 346, 347);
    private static final Set<Integer> AWKWARD_KEYS = Set.of(280, 281, 282, 283, 284, 348);
    private static final int[][] PAIR_KEYS = {{265, 264}, {266, 267}, {268, 269}, {260, 261}, {333, 334}};
    private static final String[][] PAIR_WORDS = {{"next", "previous"}, {"next", "prev"}, {"up", "down"}, {"raise", "lower"}, {"in", "out"}, {"increase", "decrease"},
            {"forward", "backward"}, {"forwards", "backwards"}, {"left", "right"}, {"plus", "minus"}, {"higher", "lower"}};

    public static boolean driverKey(Combo c) {
        if (c.type() != Combo.KEY || (c.mod() & Combo.ALT) == 0) {
            return false;
        }
        int k = c.code();
        return k == 'Z' || k == 'R' || (k >= 290 && k <= 301) || k == 32 || k == 258 || k == 257 || k == 256;
    }

    public static List<Combo> partners(Combo c, Layout layout) {
        List<Combo> out = new ArrayList<>();
        if (c.type() == Combo.MOUSE && (c.code() == 3 || c.code() == 4)) {
            out.add(Combo.mouse(c.code() == 3 ? 4 : 3));
            return out;
        }
        if (c.type() != Combo.KEY) {
            return out;
        }
        for (int[] p : PAIR_KEYS) {
            if (p[0] == c.code()) {
                out.add(Combo.key(p[1], c.mod()));
            } else if (p[1] == c.code()) {
                out.add(Combo.key(p[0], c.mod()));
            }
        }
        Layout.Cap cap = layout.find(c);
        if (cap == null || cap.zone() == Layout.Zone.MOUSE || cap.zone() == Layout.Zone.NUMPAD) {
            return out;
        }
        for (Layout.Cap o : layout.caps) {
            if (o == cap || o.combo().type() != Combo.KEY || o.y() != cap.y() || o.zone() == Layout.Zone.NUMPAD) {
                continue;
            }
            boolean beside = Math.abs(o.x() + o.w() - cap.x()) < 0.01 || Math.abs(cap.x() + cap.w() - o.x()) < 0.01;
            int code = o.combo().code();
            if (beside && !MODIFIER_KEYS.contains(code) && !AWKWARD_KEYS.contains(code) && !RESERVED.contains(o.combo())) {
                Combo n = Combo.key(code, c.mod());
                if (!out.contains(n)) {
                    out.add(n);
                }
            }
        }
        return out;
    }

    static String pairStem(Bind b, int[] side) {
        String[] words = b.name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        for (int i = 0; i < words.length; i++) {
            for (String[] pw : PAIR_WORDS) {
                for (int s = 0; s < 2; s++) {
                    if (words[i].equals(pw[s])) {
                        String[] copy = words.clone();
                        copy[i] = "~" + pw[0];
                        side[0] = s;
                        return String.join(" ", copy);
                    }
                }
            }
        }
        return null;
    }
    private static final Pattern RARE = Pattern.compile("debug|\\bdev\\b|dev_|capture|gif|profil|reload (shader|resource|config|chunk|texture)|config|settings|options|narrat|record|editor|edit_mode|editmode|emote|shader|supporter|patreon|t-pose|camera mode|wings|trails");
    private static final Pattern ABILITY = Pattern.compile("\\breload\\b|cast|spell|abilit|skill|dash|\\broll\\b|strike|roar|special|attack|summon|shoot|throw|power|activate|ultimate|dodge|parry|\\bfly\\b|boost|breath|blink|teleport");
    private static final Pattern MENU = Pattern.compile("open|menu|book|map|journal|quest|codex|guide|wiki|list|backpack|pouch|atlas|claim|inventory|inbox|todo|screen|gui|backlog|curio|accessor|wheel|radial|bag|selection");
    private static final Pattern MENU_FIRST = Pattern.compile("\\bopen|menu|screen|\\bgui\\b|journal|codex|\\bmap\\b|inbox|\\blist\\b");
    private static final Pattern TOGGLE_FIRST = Pattern.compile("next|previous|\\bprev\\b|cycle|zoom|toggle");
    private static final Pattern TOGGLE = Pattern.compile("toggle|hide|show|zoom|switch|cycle|lock|mode|next|previous|prev");
    private static final Pattern IN_SCREEN = Pattern.compile("hovered|tooltip|recipe|search|ingredient|bookmark|crafting grid|transfer to|storage|cheat|\\bjei\\b|\\bemi\\b|compare");
    private static final Pattern OWN_SCREEN = Pattern.compile("quest map|selected quest|preview|\\bpage\\b");
    private static final Pattern RIDING = Pattern.compile("dragon|broom|\\bmount|dismount|vehicle|riding|\\bboat|\\btrain\\b|aircraft|glider|steer|at the helm|\\bpilot|throttle|\\bhorse\\b");
    private static final Pattern HELD_ITEM = Pattern.compile("\\bguns?\\b|\\breload\\b|\\bammo\\b|attachment|fire ?mode|gauntlet|gadget|\\bwand\\b|\\bstaff\\b");
    private static final Pattern POWER = Pattern.compile("abilit|power|skill|spell");
    private static final Pattern ARMOR = Pattern.compile("\\b(helmet|helm|chestplate|leggings|boots)\\b.*abilit|abilit.*\\b(helmet|helm|chestplate|leggings|boots)\\b");
    private static final Pattern HELD = Pattern.compile("\\b(main ?hand|off ?hand|weapon|held item)\\b.*(abilit|skill|special)|(abilit|skill|special).*\\b(main ?hand|off ?hand|weapon|held item)\\b");
    private static final Pattern WORN = Pattern.compile("\\bsuit\\b|armou?r|costume|\\bmorph|transform");
    private static final Pattern TALK = Pattern.compile("dialogue|cutscene");
    private static final Pattern CYCLER = Pattern.compile("next|previous|prev\\b|cycle|wheel|selection|radial|scroll|summon|swap");
    private static final Pattern NUMBER = Pattern.compile("^(.*?)(\\d+)$");
    private static final Set<String> STOP = Set.of("open", "the", "a", "of", "key", "keys", "toggle", "show", "menu", "screen", "gui", "to", "and", "your", "use", "close");

    private static final double NO = 1e7;

    private Smart() {
    }

    private static String text(Bind bind) {
        return (bind.id.substring(bind.id.lastIndexOf('.') + 1) + " " + bind.name).toLowerCase(Locale.ROOT);
    }

    private static final Map<Bind, Situation> SITUATIONS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Bind, Optional<String>> GEAR = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Bind, Integer> INITIALS = Collections.synchronizedMap(new WeakHashMap<>());

    public static Situation situation(Bind bind) {
        return SITUATIONS.computeIfAbsent(bind, Smart::findSituation);
    }

    private static Situation findSituation(Bind bind) {
        if (bind.place == Bind.Place.GUI) {
            return Situation.SCREEN;
        }
        String text = bind.name.toLowerCase(Locale.ROOT) + " " + bind.id.toLowerCase(Locale.ROOT);
        if (IN_SCREEN.matcher(text).find()) {
            return Situation.SCREEN;
        }
        if (OWN_SCREEN.matcher(text).find()) {
            return Situation.OWN_SCREEN;
        }
        if (RIDING.matcher(text).find()) {
            return Situation.RIDING;
        }
        if (TALK.matcher(text).find()) {
            return Situation.TALK;
        }
        return Situation.NORMAL;
    }

    private static final Map<Bind, Kind> KINDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Bind, String> PLAIN = Collections.synchronizedMap(new WeakHashMap<>());

    public static Kind classify(Bind bind) {
        return KINDS.computeIfAbsent(bind, Smart::findKind);
    }

    private static Kind findKind(Bind bind) {
        Situation sit = situation(bind);
        if (sit == Situation.SCREEN || sit == Situation.OWN_SCREEN) {
            return Kind.SCREEN;
        }
        if (VANILLA_SPARE.contains(bind.id)) {
            return Kind.RARE;
        }
        String text = text(bind);
        if (RARE.matcher(text).find()) {
            return Kind.RARE;
        }
        if (text.contains("modifier")) {
            return Kind.OTHER;
        }
        if (MENU_FIRST.matcher(text).find()) {
            return Kind.MENU;
        }
        if (TOGGLE_FIRST.matcher(text).find()) {
            return Kind.TOGGLE;
        }
        if (ABILITY.matcher(text).find()) {
            return Kind.ABILITY;
        }
        if (MENU.matcher(text).find()) {
            return Kind.MENU;
        }
        if (TOGGLE.matcher(text).find()) {
            return Kind.TOGGLE;
        }
        return Kind.OTHER;
    }

    public static boolean share(Bind a, Bind b) {
        return shareWhy(a, b) != null;
    }

    public static Clashes.Why shareWhy(Bind a, Bind b) {
        Situation sa = situation(a);
        Situation sb = situation(b);
        boolean otherMod = !a.modName.equals(b.modName);
        if (sa == Situation.OWN_SCREEN || sb == Situation.OWN_SCREEN) {
            return sa != sb || otherMod ? Clashes.Why.OWN_SCREEN : null;
        }
        if (sa == sb) {
            if (sa == Situation.RIDING || sa == Situation.TALK) {
                return otherMod ? (sa == Situation.RIDING ? Clashes.Why.MOUNTS : Clashes.Why.TALK) : null;
            }
            String slot = gear(a);
            String other = gear(b);
            if (sa != Situation.NORMAL || !otherMod) {
                return null;
            }
            if (classify(a) == Kind.TOGGLE && classify(b) == Kind.TOGGLE && plainName(a).equals(plainName(b))) {
                return Clashes.Why.SAME_TOGGLE;
            }
            if (slot != null && slot.equals(other)) {
                return Clashes.Why.SAME_SLOT;
            }
            boolean ca = slot != null || held(a);
            boolean cb = other != null || held(b);
            boolean ok = ca && cb && !(isHand(slot) && other != null && !isHand(other)) && !(isHand(other) && slot != null && !isHand(slot));
            return ok ? Clashes.Why.OWN_ITEM : null;
        }
        if (sa == Situation.SCREEN || sb == Situation.SCREEN) {
            return Clashes.Why.MENU;
        }
        if (sa == Situation.RIDING && sb == Situation.NORMAL) {
            return otherMod && classify(b) != Kind.MENU && !core(b) ? Clashes.Why.RIDING : null;
        }
        if (sb == Situation.RIDING && sa == Situation.NORMAL) {
            return otherMod && classify(a) != Kind.MENU && !core(a) ? Clashes.Why.RIDING : null;
        }
        if (sa != Situation.NORMAL && sb != Situation.NORMAL) {
            return sa == Situation.RIDING || sb == Situation.RIDING ? Clashes.Why.RIDING : Clashes.Why.TALK;
        }
        return null;
    }

    public static Clashes.Soft softener(Collection<Bind> binds, Predicate<Bind> locked, Rules rules) {
        Map<Bind, List<int[]>> sides = sides(binds, rules.shares());
        Set<Combo> anchors = anchors(binds, locked);
        return (a, b) -> {
            if (rules.real().contains(Clashes.pair(a.id, b.id))) {
                return null;
            }
            if (copies(a, locked, anchors) || copies(b, locked, anchors)) {
                return Clashes.Why.COPIES;
            }
            if (packShare(sides, a, b)) {
                return Clashes.Why.PACK;
            }
            Clashes.Why w = rules.allFire() ? shareWhy(a, b) : null;
            if (w != null) {
                return w;
            }
            if (Places.apart(a, b)) {
                return Clashes.Why.GUESSED;
            }
            return sameModDefaults(a, b) ? Clashes.Why.SAME_MOD : null;
        };
    }

    private static Map<Bind, List<int[]>> sides(Collection<Bind> binds, List<List<List<String>>> shareGroups) {
        Map<Bind, List<int[]>> out = new HashMap<>();
        for (int g = 0; g < shareGroups.size(); g++) {
            List<List<String>> group = shareGroups.get(g);
            for (int side = 0; side < group.size(); side++) {
                for (Bind b : binds) {
                    if (inSide(b, group.get(side))) {
                        out.computeIfAbsent(b, k -> new ArrayList<>()).add(new int[] {g, side});
                    }
                }
            }
        }
        return out;
    }

    private static boolean packShare(Map<Bind, List<int[]>> sides, Bind a, Bind b) {
        List<int[]> x = sides.get(a);
        List<int[]> y = sides.get(b);
        if (x == null || y == null) {
            return false;
        }
        for (int[] p : x) {
            for (int[] q : y) {
                if (p[0] == q[0] && p[1] != q[1]) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Set<Combo> anchors(Collection<Bind> binds, Predicate<Bind> locked) {
        Set<Combo> anchors = new HashSet<>();
        for (Bind b : binds) {
            if (locked.test(b) && b.category.equals("key.categories.movement") && !b.current.isNone()) {
                anchors.add(b.current);
            }
        }
        return anchors;
    }

    private static boolean copies(Bind b, Predicate<Bind> locked, Set<Combo> anchors) {
        return !locked.test(b) && !b.current.isNone() && b.current.equals(b.modDefault) && (modifierKey(b.current) || anchors.contains(b.current) || RESERVED.contains(b.current));
    }

    private static final Pattern GUI_GUESS = Pattern.compile("\\bsort\\b|scroll (up|down|left|right)|\\(world ?map\\)|hovered");

    static Bind.Place nameGuess(Bind b) {
        String t = (b.name + " " + b.id).toLowerCase(Locale.ROOT);
        if (RARE.matcher(t).find()) {
            return null;
        }
        if (!MENU_FIRST.matcher(t).find() && (IN_SCREEN.matcher(t).find() || GUI_GUESS.matcher(t).find())) {
            return Bind.Place.GUI;
        }
        Kind k = classify(b);
        if (situation(b) == Situation.RIDING || k == Kind.ABILITY || k == Kind.MENU || k == Kind.TOGGLE) {
            return Bind.Place.GAME;
        }
        return null;
    }

    private static String plainName(Bind b) {
        return PLAIN.computeIfAbsent(b, k -> k.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", ""));
    }

    private static boolean core(Bind b) {
        return VANILLA_CORE.contains(b.id) || b.id.startsWith("key.hotbar.") || b.category.equals("key.categories.movement");
    }

    private static boolean isHand(String slot) {
        return "mainhand".equals(slot) || "offhand".equals(slot);
    }

    private static final Map<Bind, Boolean> HELD_MEMO = Collections.synchronizedMap(new WeakHashMap<>());

    public static boolean held(Bind b) {
        return HELD_MEMO.computeIfAbsent(b, k -> {
            String t = (k.name + " " + k.id + " " + k.modName).toLowerCase(Locale.ROOT);
            return "mainhand".equals(gear(k)) || (HELD_ITEM.matcher(t).find() && !RARE.matcher(t).find());
        });
    }

    public static String gear(Bind b) {
        return GEAR.computeIfAbsent(b, k -> Optional.ofNullable(findGear(k))).orElse(null);
    }

    private static String findGear(Bind b) {
        String text = b.name.toLowerCase(Locale.ROOT) + " " + b.id.toLowerCase(Locale.ROOT);
        Matcher n = NUMBER.matcher(b.name.trim());
        if (n.matches() && !b.modDefault.isNone() && POWER.matcher(n.group(1).toLowerCase(Locale.ROOT)).find()) {
            return "power " + Integer.parseInt(n.group(2));
        }
        Matcher h = HELD.matcher(text);
        if (h.find()) {
            String hand = h.group(1) != null ? h.group(1) : h.group(4);
            return hand.startsWith("off") ? "offhand" : "mainhand";
        }
        Matcher m = ARMOR.matcher(text);
        if (!m.find()) {
            return WORN.matcher(text).find() && ABILITY.matcher(text).find() ? "worn" : null;
        }
        return switch (m.group(1) != null ? m.group(1) : m.group(2)) {
            case "helmet", "helm" -> "head";
            case "chestplate" -> "chest";
            case "leggings" -> "legs";
            default -> "feet";
        };
    }

    public static boolean inSide(Bind b, List<String> side) {
        for (String entry : side) {
            if (entry.startsWith("@") ? entry.substring(1).equalsIgnoreCase(b.modName) : entry.equals(b.id)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameModDefaults(Bind a, Bind b) {
        return a.modName.equals(b.modName) && a.current.equals(a.modDefault) && b.current.equals(b.modDefault);
    }

    private static boolean madeCombo(Bind b, Combo c) {
        Situation sit = situation(b);
        return c.mod() != Combo.NO_MOD && !c.equals(b.modDefault) && sit != Situation.SCREEN && sit != Situation.OWN_SCREEN;
    }

    private static boolean modifierKey(Combo c) {
        return c.type() == Combo.KEY && c.mod() == Combo.NO_MOD && MODIFIER_KEYS.contains(c.code());
    }

    private static final class Ctx {
        final Mode mode;
        final Clashes.Overlap overlap;
        final Set<String> fine;
        final Layout layout;
        final Map<Bind, Kind> kinds = new LinkedHashMap<>();
        final Map<Bind, Double> imp = new HashMap<>();
        final Map<Bind, String> family = new HashMap<>();
        final Set<Bind> mirror = new HashSet<>();
        final Map<Combo, List<Bind>> taken = new HashMap<>();
        final Set<Bind> noCombo = new HashSet<>();
        final Set<Combo> screenKeys = new HashSet<>();
        final Set<Bind> core = new HashSet<>();
        final Set<Combo> ownOnly = new HashSet<>();
        final Map<Bind, Double> need = new HashMap<>();
        final Map<Bind, Integer> size = new HashMap<>();
        final Map<Bind, List<int[]>> sides = new HashMap<>();
        final Map<Bind, Bind> pairLead = new HashMap<>();
        final Map<Bind, Bind> mate = new HashMap<>();
        boolean modifiers = true;
        boolean allFire = true;
        Set<String> real = Set.of();

        Ctx(Mode mode, Clashes.Overlap overlap, Set<String> fine, Layout layout) {
            this.mode = mode;
            this.overlap = overlap;
            this.fine = fine;
            this.layout = layout;
        }

        boolean clash(Bind a, Bind b) {
            return a != b && this.overlap.overlap(a, b) && !this.fine.contains(Clashes.pair(a.id, b.id)) && !this.sharedOk(a, b);
        }

        boolean sharedOk(Bind a, Bind b) {
            if (this.real.contains(Clashes.pair(a.id, b.id))) {
                return false;
            }
            return this.mirror.contains(a) || this.mirror.contains(b) || this.canShare(a, b) || sameModDefaults(a, b);
        }

        boolean canShare(Bind a, Bind b) {
            if (this.real.contains(Clashes.pair(a.id, b.id))) {
                return false;
            }
            return (this.allFire && share(a, b)) || this.packShare(a, b) || Places.apart(a, b);
        }

        boolean packShare(Bind a, Bind b) {
            List<int[]> x = this.sides.get(a);
            List<int[]> y = this.sides.get(b);
            if (x == null || y == null) {
                return false;
            }
            for (int[] p : x) {
                for (int[] q : y) {
                    if (p[0] == q[0] && p[1] != q[1]) {
                        return true;
                    }
                }
            }
            return false;
        }

        boolean clashPlaced(Bind a, Bind b) {
            return a != b && !this.fine.contains(Clashes.pair(a.id, b.id)) && !this.canShare(a, b) && (this.overlap.overlap(a, b) || (a.place != Bind.Place.GUI && b.place != Bind.Place.GUI));
        }

        boolean blocked(Bind b, Combo slot) {
            Situation sit = situation(b);
            if (RESERVED.contains(slot) || ((sit == Situation.SCREEN || sit == Situation.OWN_SCREEN) && this.screenKeys.contains(slot))) {
                return true;
            }
            List<Bind> there = this.taken.get(slot);
            if (there == null) {
                return false;
            }
            for (Bind o : there) {
                if (this.clashPlaced(b, o)) {
                    return true;
                }
            }
            return false;
        }

        void take(Bind b, Combo c) {
            if (!c.isNone()) {
                this.taken.computeIfAbsent(c, k -> new ArrayList<>()).add(b);
            }
        }
    }

    public record Rules(Map<String, Kind> kinds, List<List<List<String>>> shares, boolean modifiers, boolean allFire, Set<String> real) {
        public static final Rules DEFAULT = new Rules(Map.of(), List.of(), true, true);

        public Rules(Map<String, Kind> kinds, List<List<List<String>>> shares, boolean modifiers, boolean allFire) {
            this(kinds, shares, modifiers, allFire, Set.of());
        }

        public Rules(Map<String, Kind> kinds, List<List<List<String>>> shares, boolean modifiers) {
            this(kinds, shares, modifiers, true);
        }
    }

    public static Plan plan(List<Bind> binds, Mode mode, Clashes.Overlap overlap, Set<String> fine, Predicate<Bind> locked, Layout layout) {
        return plan(binds, mode, overlap, fine, locked, layout, Rules.DEFAULT);
    }

    public static Plan plan(List<Bind> binds, Mode mode, Clashes.Overlap overlap, Set<String> fine, Predicate<Bind> locked, Layout layout, Rules rules) {
        Map<Bind, Combo> real = new HashMap<>();
        binds.forEach(b -> real.put(b, b.current));
        try {
            long start = System.currentTimeMillis();
            Plan first = solve(binds, mode, overlap, fine, locked, layout, rules);
            if (mode != Mode.FULL || first.moves().isEmpty()) {
                return first;
            }
            Map<Bind, Move> last = new LinkedHashMap<>();
            first.moves().forEach(m -> last.put(m.bind(), m));
            List<Share> shares = new ArrayList<>(first.shares());
            Set<String> fineNow = new HashSet<>(fine);
            Plan step = first;
            for (int i = 0; i < 4 && !step.moves().isEmpty(); i++) {
                step.moves().forEach(m -> m.bind().current = m.to());
                step.shares().forEach(sh -> fineNow.add(sh.pair()));
                step = solve(binds, mode, overlap, fineNow, locked, layout, rules);
                step.moves().forEach(m -> last.put(m.bind(), m));
                shares.addAll(step.shares());
            }
            if (!step.moves().isEmpty()) {
                step.moves().forEach(m -> m.bind().current = m.to());
            }
            List<Move> moves = new ArrayList<>();
            for (Move m : last.values()) {
                Combo from = real.get(m.bind());
                if (!from.equals(m.bind().current)) {
                    moves.add(new Move(m.bind(), from, m.bind().current, m.kind(), m.reason(), m.detail()));
                }
            }
            Map<String, Share> kept = new LinkedHashMap<>();
            for (Share sh : shares) {
                if (!sh.a().current.isNone() && sh.a().current.equals(sh.b().current)) {
                    kept.putIfAbsent(sh.pair(), new Share(sh.a(), sh.b(), sh.a().current));
                }
            }
            Set<String> after = new HashSet<>(fine);
            after.addAll(kept.keySet());
            int clashesAfter = count(binds, overlap, after, locked, rules);
            Set<Bind> sharing = new HashSet<>();
            for (Share sh : kept.values()) {
                for (Bind x : new Bind[] {sh.a(), sh.b()}) {
                    if (!locked.test(x)) {
                        sharing.add(x);
                    }
                }
            }
            moves.sort(Comparator.comparing((Move m) -> m.kind().ordinal()).thenComparing(m -> m.bind().name));
            return new Plan(moves, first.clashesBefore(), clashesAfter, first.kinds(), System.currentTimeMillis() - start, new ArrayList<>(kept.values()), score(moves, sharing.size()));
        } finally {
            real.forEach((b, c) -> b.current = c);
        }
    }

    private static int count(List<Bind> binds, Clashes.Overlap overlap, Set<String> fine, Predicate<Bind> locked, Rules rules) {
        return Clashes.sort(binds, overlap, fine, softener(binds, locked, rules)).hard().size();
    }

    private static Score score(List<Move> moves, int shared) {
        int plain = 0;
        int combo = 0;
        int freed = 0;
        for (Move m : moves) {
            if (m.to().isNone()) {
                freed++;
            } else if (m.to().mod() != Combo.NO_MOD) {
                combo++;
            } else {
                plain++;
            }
        }
        return new Score(plain, combo, freed, shared);
    }

    private static Plan solve(List<Bind> binds, Mode mode, Clashes.Overlap overlap, Set<String> fine, Predicate<Bind> locked, Layout layout, Rules rules) {
        long start = System.currentTimeMillis();
        Map<String, Kind> overrides = rules.kinds();
        List<List<List<String>>> shareGroups = rules.shares();
        Ctx ctx = new Ctx(mode, overlap, fine, layout);
        ctx.modifiers = rules.modifiers();
        ctx.allFire = rules.allFire();
        ctx.real = rules.real();
        for (int g = 0; g < shareGroups.size(); g++) {
            List<List<String>> group = shareGroups.get(g);
            for (int side = 0; side < group.size(); side++) {
                for (Bind b : binds) {
                    if (inSide(b, group.get(side))) {
                        ctx.sides.computeIfAbsent(b, k -> new ArrayList<>()).add(new int[] {g, side});
                    }
                }
            }
        }
        for (Bind b : binds) {
            Kind k = overrides.get(b.id);
            ctx.kinds.put(b, k != null ? k : classify(b));
        }
        Set<Combo> anchors = new HashSet<>();
        for (Bind b : binds) {
            if (locked.test(b) && b.category.equals("key.categories.movement") && !b.current.isNone()) {
                anchors.add(b.current);
            }
        }
        for (Bind b : binds) {
            if (!locked.test(b) && !b.current.isNone() && b.current.equals(b.modDefault)
                    && (modifierKey(b.current) || anchors.contains(b.current) || RESERVED.contains(b.current))) {
                ctx.mirror.add(b);
            }
            if (locked.test(b) && !b.current.isNone() && (b.category.equals("key.categories.movement") || b.id.startsWith("key.hotbar.") || b.id.equals("key.inventory") || b.id.equals("key.drop") || b.id.equals("key.swapOffhand"))) {
                ctx.screenKeys.add(b.current);
            }
        }
        findFamilies(binds, ctx);
        Map<String, Integer> perMod = new HashMap<>();
        for (Bind b : binds) {
            perMod.merge(b.modName, 1, Integer::sum);
        }
        for (Bind b : binds) {
            double i = ctx.kinds.get(b).weight;
            double need = Math.max(i, 0.35);
            Situation sit = situation(b);
            if (sit == Situation.RIDING || sit == Situation.TALK) {
                i *= 0.6;
                need = Math.max(need, 0.6);
            }
            if (gear(b) != null) {
                i *= 0.7;
            }
            if (perMod.get(b.modName) <= 2 && !b.modDefault.isNone() && ctx.kinds.get(b) == Kind.ABILITY) {
                i *= 1.3;
                ctx.core.add(b);
            }
            ctx.size.put(b, perMod.get(b.modName));
            if (b.modDefault.isNone()) {
                i *= 0.5;
                need *= 0.5;
            }
            if (ctx.family.containsKey(b)) {
                i *= 0.25;
                need *= 0.25;
            }
            if (VANILLA_SPARE.contains(b.id)) {
                i *= 0.5;
                need = 0.04;
            }
            if (ctx.kinds.get(b) == Kind.RARE) {
                need = Math.min(need, 0.08);
            }
            ctx.imp.put(b, i);
            ctx.need.put(b, need);
        }
        int before = count(binds, overlap, fine, locked, rules);
        Set<Bind> real = new HashSet<>();
        Map<Combo, List<Bind>> byKey = new HashMap<>();
        for (Bind b : binds) {
            if (!b.current.isNone()) {
                byKey.computeIfAbsent(b.current, c -> new ArrayList<>()).add(b);
            }
        }
        for (List<Bind> group : byKey.values()) {
            for (Bind a : group) {
                for (Bind o : group) {
                    if (ctx.clash(a, o)) {
                        real.add(a);
                    }
                }
            }
        }
        Map<Bind, Combo> home = new HashMap<>();
        for (Bind b : binds) {
            Combo d = b.modDefault;
            if (!locked.test(b) && !d.isNone() && !b.current.equals(d) && (modifierKey(d) || anchors.contains(d) || RESERVED.contains(d)) && (mode == Mode.FULL || real.contains(b))) {
                home.put(b, d);
                ctx.mirror.add(b);
            }
        }
        List<Bind> solve = new ArrayList<>();
        for (Bind b : binds) {
            if (home.containsKey(b)) {
                ctx.take(b, home.get(b));
                continue;
            }
            Situation sit = situation(b);
            boolean screen = sit == Situation.SCREEN || sit == Situation.OWN_SCREEN;
            boolean movable = !locked.test(b) && !ctx.mirror.contains(b) && (real.contains(b) || (mode == Mode.FULL && !screen));
            if (movable) {
                solve.add(b);
            } else {
                ctx.take(b, b.current);
            }
        }
        keepStrongest(solve, ctx);
        int made = 0;
        Set<Bind> moving = new HashSet<>(solve);
        for (Bind b : binds) {
            if (!moving.contains(b) && !home.containsKey(b) && madeCombo(b, b.current)) {
                made++;
            }
        }
        int budget = Math.max(0, COMBO_BUDGET - made);
        if (budget == 0) {
            ctx.noCombo.addAll(solve);
        }
        findMates(binds, new HashSet<>(solve), ctx);
        Map<Bind, Combo> result = solveAll(solve, ctx, layout);
        for (int round = 0; round < 12; round++) {
            List<Bind> combos = new ArrayList<>();
            for (Bind b : solve) {
                Combo to = result.get(b);
                if (madeCombo(b, to)) {
                    combos.add(b);
                }
            }
            if (combos.size() <= budget) {
                break;
            }
            combos.sort(Comparator.comparingDouble((Bind b) -> -ctx.imp.get(b)).thenComparing(b -> b.id));
            Map<Bind, Bind> twins = twins(solve);
            Set<Bind> keep = new HashSet<>();
            for (Bind b : combos) {
                if (keep.contains(b)) {
                    continue;
                }
                Bind t = twins.get(b);
                boolean both = t != null && combos.contains(t);
                if (keep.size() + (both ? 2 : 1) <= budget) {
                    keep.add(b);
                    if (both) {
                        keep.add(t);
                    }
                }
            }
            for (Bind b : solve) {
                if (!keep.contains(b)) {
                    ctx.noCombo.add(b);
                }
            }
            for (Bind b : solve) {
                List<Bind> there = ctx.taken.get(result.get(b));
                if (there != null) {
                    there.remove(b);
                }
            }
            result = solveAll(solve, ctx, layout);
        }
        result.putAll(home);
        List<Move> moves = new ArrayList<>();
        Map<Bind, Combo> old = new HashMap<>();
        for (Bind b : binds) {
            Combo to = result.getOrDefault(b, b.current);
            if (!to.equals(b.current)) {
                old.put(b, b.current);
            }
        }
        for (Bind b : old.keySet()) {
            b.current = result.get(b);
        }
        List<Share> shares = new ArrayList<>();
        Set<String> after = new LinkedHashSet<>(fine);
        Map<Combo, List<Bind>> finalKeys = new HashMap<>();
        for (Bind b : binds) {
            if (!b.current.isNone()) {
                finalKeys.computeIfAbsent(b.current, c -> new ArrayList<>()).add(b);
            }
        }
        for (List<Bind> group : finalKeys.values()) {
            for (int i = 0; i < group.size(); i++) {
                for (int j = i + 1; j < group.size(); j++) {
                    Bind a = group.get(i);
                    Bind o = group.get(j);
                    String pair = Clashes.pair(a.id, o.id);
                    boolean kept = (!old.containsKey(a) || home.containsKey(a)) && (!old.containsKey(o) || home.containsKey(o));
                    if (overlap.overlap(a, o) && !fine.contains(pair) && (ctx.canShare(a, o) || (kept && ctx.sharedOk(a, o)))) {
                        shares.add(new Share(a, o, a.current));
                        after.add(pair);
                    }
                }
            }
        }
        int clashesAfter = count(binds, overlap, after, locked, rules);
        Map<Bind, Bind> twins = twins(binds);
        for (Map.Entry<Bind, Combo> e : old.entrySet()) {
            Bind b = e.getKey();
            Combo from = e.getValue();
            Combo to = b.current;
            Reason reason;
            String detail = "";
            Layout.Cap cap = layout.find(to);
            if (to.isNone()) {
                if (ctx.family.containsKey(b)) {
                    reason = Reason.SLOT;
                    detail = ctx.family.get(b);
                } else if (ctx.need.get(b) >= 0.3) {
                    reason = Reason.NO_ROOM;
                } else {
                    reason = Reason.RARE;
                }
            } else if (mode == Mode.FIX && real.contains(b)) {
                reason = Reason.CLASH;
                List<Bind> there = finalKeys.get(from);
                if (there != null) {
                    for (Bind o : there) {
                        if (ctx.clashPlaced(b, o)) {
                            detail = o.name;
                            break;
                        }
                    }
                }
            } else if (to.equals(b.modDefault)) {
                reason = Reason.DEFAULT;
            } else if (to.mod() == Combo.NO_MOD && mnemonic(b, cap)) {
                reason = Reason.NAME;
            } else if (twins.containsKey(b) && partners(to, layout).contains(twins.get(b).current)) {
                reason = Reason.PAIR;
                detail = twins.get(b).name;
            } else if (ctx.kinds.get(b) == Kind.ABILITY && cap != null && cap.reach() <= 3) {
                reason = Reason.NEAR;
            } else {
                reason = Reason.BETTER;
            }
            moves.add(new Move(b, from, to, ctx.kinds.get(b), reason, detail));
        }
        old.forEach((b, c) -> b.current = c);
        Set<Bind> sharing = new HashSet<>();
        for (Share sh : shares) {
            for (Bind x : new Bind[] {sh.a(), sh.b()}) {
                if (!locked.test(x)) {
                    sharing.add(x);
                }
            }
        }
        int plain = 0;
        int combo = 0;
        int freed = 0;
        for (Move m : moves) {
            if (m.to().isNone()) {
                freed++;
            } else if (m.to().mod() != Combo.NO_MOD) {
                combo++;
            } else {
                plain++;
            }
        }
        moves.sort(Comparator.comparing((Move m) -> m.kind().ordinal()).thenComparing(m -> m.bind().name));
        return new Plan(moves, before, clashesAfter, ctx.kinds, System.currentTimeMillis() - start, shares, new Score(plain, combo, freed, sharing.size()));
    }

    private static void findFamilies(List<Bind> binds, Ctx ctx) {
        Map<String, List<Bind>> fams = new LinkedHashMap<>();
        for (Bind b : binds) {
            Matcher m = NUMBER.matcher(b.name.trim());
            if (m.matches() && !b.id.startsWith("key.hotbar.")) {
                fams.computeIfAbsent(b.category + "/" + m.group(1).trim().toLowerCase(Locale.ROOT), s -> new ArrayList<>()).add(b);
            }
        }
        for (List<Bind> fam : fams.values()) {
            if (fam.size() < 3) {
                continue;
            }
            Bind first = fam.get(0);
            String cycler = "";
            for (Bind o : binds) {
                if (!fam.contains(o) && o.category.equals(first.category) && CYCLER.matcher(o.name.toLowerCase(Locale.ROOT)).find()) {
                    cycler = o.name;
                    break;
                }
            }
            for (Bind b : fam) {
                if (b.modDefault.isNone()) {
                    ctx.family.put(b, cycler);
                }
            }
        }
    }

    private static int placeOrder(Bind.Place place) {
        return switch (place) {
            case ANY -> 0;
            case GAME -> 1;
            case OTHER -> 2;
            case GUI -> 3;
        };
    }

    private static Map<Bind, Combo> solveAll(List<Bind> solve, Ctx ctx, Layout layout) {
        List<Combo> slots = slots(layout, ctx.modifiers);
        Set<Combo> held = new HashSet<>();
        for (List<Bind> there : ctx.taken.values()) {
            for (Bind b : there) {
                if (b.category.equals("key.categories.movement") && !b.current.isNone()) {
                    held.add(b.current.plain());
                }
            }
        }
        slots.removeIf(c -> c.mod() != Combo.NO_MOD && held.contains(c.plain()));
        List<Bind> order = new ArrayList<>(solve);
        order.sort(Comparator.comparingInt((Bind b) -> placeOrder(b.place)).thenComparing(b -> b.id));
        Set<Combo> extra = new HashSet<>();
        Set<Combo> have = new HashSet<>(slots);
        for (Bind b : order) {
            if (!b.modDefault.isNone() && !RESERVED.contains(b.modDefault) && !have.contains(b.modDefault) && !(ctx.mode == Mode.FULL && driverKey(b.modDefault))) {
                extra.add(b.modDefault);
            }
        }
        slots.addAll(extra);
        ctx.ownOnly.addAll(extra);
        Map<String, List<Bind>> groups = new LinkedHashMap<>();
        for (Bind b : order) {
            Situation sit = situation(b);
            groups.computeIfAbsent(sit == Situation.SCREEN || sit == Situation.OWN_SCREEN ? "screen" : "world", g -> new ArrayList<>()).add(b);
        }
        if (groups.containsKey("screen") && groups.containsKey("world")) {
            groups.put("screen", groups.remove("screen"));
        }
        Map<Bind, Combo> result = new HashMap<>();
        for (List<Bind> group : groups.values()) {
            Map<String, List<Bind>> bundles = new LinkedHashMap<>();
            for (Bind b : group) {
                String slot = gear(b);
                if (slot != null && !slot.equals("worn") && situation(b) == Situation.NORMAL) {
                    bundles.computeIfAbsent(slot, k -> new ArrayList<>()).add(b);
                }
            }
            Map<Bind, List<Bind>> riders = new HashMap<>();
            for (List<Bind> bundle : bundles.values()) {
                bundle.sort(Comparator.comparingDouble((Bind b) -> -ctx.imp.get(b)).thenComparing(b -> b.id));
                Bind lead = bundle.get(0);
                Set<String> mods = new HashSet<>();
                mods.add(lead.modName);
                for (Bind b : bundle.subList(1, bundle.size())) {
                    if (mods.add(b.modName)) {
                        riders.computeIfAbsent(lead, k -> new ArrayList<>()).add(b);
                        group.remove(b);
                    }
                }
            }
            pairUp(group, ctx);
            Map<Bind, Combo> kept = new HashMap<>();
            ctx.pairLead.forEach((lead, follower) -> {
                Combo c = follower.current;
                if (!c.isNone() && partners(lead.current, layout).contains(c) && !ctx.blocked(follower, c) && !(ctx.mode == Mode.FULL && driverKey(c))) {
                    ctx.take(follower, c);
                    kept.put(follower, c);
                }
            });
            assign(group, ctx, slots, layout, result);
            kept.forEach((follower, c) -> ctx.taken.get(c).remove(follower));
            List<Bind> lonely = new ArrayList<>();
            ctx.pairLead.forEach((lead, follower) -> {
                Combo to = result.get(lead);
                Combo p = to == null || to.isNone() ? null : bestPartner(follower, to, ctx, slots);
                if (p == null && to != null && !to.isNone()) {
                    ctx.taken.getOrDefault(to, new ArrayList<>()).remove(lead);
                    Combo bestLead = to;
                    double bestCost = NO;
                    for (Combo x : slots) {
                        if (ctx.blocked(lead, x) || (ctx.mode == Mode.FULL && driverKey(x)) || (ctx.ownOnly.contains(x) && !x.equals(lead.modDefault))) {
                            continue;
                        }
                        double bl = badness(lead, ctx, x, layout);
                        if (bl >= NO) {
                            continue;
                        }
                        Combo y = bestPartner(follower, x, ctx, slots);
                        if (y == null) {
                            continue;
                        }
                        double c = ctx.imp.get(lead) * bl + ctx.imp.get(follower) * badness(follower, ctx, y, layout) + (x.equals(lead.current) ? 0 : 1);
                        if (c < bestCost) {
                            bestCost = c;
                            bestLead = x;
                            p = y;
                        }
                    }
                    result.put(lead, bestLead);
                    ctx.take(lead, bestLead);
                }
                if (p != null) {
                    result.put(follower, p);
                    ctx.take(follower, p);
                } else {
                    ctx.mate.put(follower, lead);
                    lonely.add(follower);
                }
            });
            ctx.pairLead.clear();
            if (!lonely.isEmpty()) {
                assign(lonely, ctx, slots, layout, result);
                group.addAll(lonely);
            }
            List<Bind> stray = new ArrayList<>();
            riders.forEach((lead, list) -> {
                Combo to = result.get(lead);
                for (Bind b : list) {
                    if (to.isNone() || ctx.blocked(b, to) || ctx.family.containsKey(b) || badness(b, ctx, to, layout) >= NO) {
                        stray.add(b);
                        continue;
                    }
                    result.put(b, to);
                    ctx.take(b, to);
                }
            });
            if (!stray.isEmpty()) {
                assign(stray, ctx, slots, layout, result);
            }
            List<Bind> repick = new ArrayList<>();
            for (Bind b : group) {
                if (!riders.containsKey(b) && ctx.sides.getOrDefault(b, List.of()).stream().anyMatch(x -> x[1] > 0)) {
                    repick.add(b);
                    List<Bind> there = ctx.taken.get(result.get(b));
                    if (there != null) {
                        there.remove(b);
                    }
                }
            }
            if (!repick.isEmpty()) {
                assign(repick, ctx, slots, layout, result);
            }
        }
        return result;
    }

    private static Combo bestPartner(Bind b, Combo to, Ctx ctx, Collection<Combo> slots) {
        Combo best = null;
        double cost = NO;
        for (Combo p : partners(to, ctx.layout)) {
            if (ctx.blocked(b, p) || (ctx.mode == Mode.FULL && driverKey(p)) || !(slots.contains(p) || p.equals(b.modDefault))) {
                continue;
            }
            double c = badness(b, ctx, p, ctx.layout) - (p.equals(b.current) ? 0.5 : 0);
            if (c < cost) {
                cost = c;
                best = p;
            }
        }
        return best;
    }

    private static void pairUp(List<Bind> group, Ctx ctx) {
        ctx.pairLead.clear();
        Map<String, Bind[]> stems = new LinkedHashMap<>();
        for (Bind b : group) {
            int[] side = new int[1];
            String stem = pairStem(b, side);
            if (stem != null && !ctx.family.containsKey(b)) {
                Bind[] two = stems.computeIfAbsent(b.modName + "|" + stem, k -> new Bind[2]);
                if (two[side[0]] == null) {
                    two[side[0]] = b;
                }
            }
        }
        for (Bind[] two : stems.values()) {
            if (two[0] != null && two[1] != null && ctx.kinds.get(two[0]) == ctx.kinds.get(two[1])) {
                ctx.pairLead.put(two[0], two[1]);
                group.remove(two[1]);
            }
        }
    }

    private static Map<Bind, Bind> twins(List<Bind> binds) {
        Map<String, Bind[]> stems = new HashMap<>();
        for (Bind b : binds) {
            int[] side = new int[1];
            String stem = pairStem(b, side);
            if (stem != null) {
                Bind[] two = stems.computeIfAbsent(b.modName + "|" + stem, k -> new Bind[2]);
                if (two[side[0]] == null) {
                    two[side[0]] = b;
                }
            }
        }
        Map<Bind, Bind> out = new HashMap<>();
        for (Bind[] two : stems.values()) {
            if (two[0] != null && two[1] != null) {
                out.put(two[0], two[1]);
                out.put(two[1], two[0]);
            }
        }
        return out;
    }

    private static void findMates(List<Bind> binds, Set<Bind> moving, Ctx ctx) {
        Map<String, Bind[]> stems = new HashMap<>();
        for (Bind b : binds) {
            int[] side = new int[1];
            String stem = pairStem(b, side);
            if (stem != null) {
                Bind[] two = stems.computeIfAbsent(b.modName + "|" + stem, k -> new Bind[2]);
                if (two[side[0]] == null) {
                    two[side[0]] = b;
                }
            }
        }
        for (Bind[] two : stems.values()) {
            if (two[0] == null || two[1] == null) {
                continue;
            }
            if (moving.contains(two[0]) && !moving.contains(two[1]) && !two[1].current.isNone()) {
                ctx.mate.put(two[0], two[1]);
            } else if (moving.contains(two[1]) && !moving.contains(two[0]) && !two[0].current.isNone()) {
                ctx.mate.put(two[1], two[0]);
            }
        }
    }

    public static List<Combo> slots(Layout layout, boolean modifiers) {
        List<Combo> out = new ArrayList<>();
        Set<Combo> seen = new HashSet<>();
        for (Layout.Cap cap : layout.caps) {
            Combo c = cap.combo();
            if (c.isNone() || c.type() == Combo.SCAN || !seen.add(c)) {
                continue;
            }
            if (RESERVED.contains(c) || (c.type() == Combo.KEY && (MODIFIER_KEYS.contains(c.code()) || AWKWARD_KEYS.contains(c.code())))) {
                continue;
            }
            if (c.type() == Combo.MOUSE) {
                out.add(c);
                continue;
            }
            out.add(c);
            if (modifiers) {
                for (int mod : new int[] {Combo.SHIFT, Combo.CTRL, Combo.ALT}) {
                    if (!driverKey(c.withMod(mod))) {
                        out.add(c.withMod(mod));
                    }
                }
            }
        }
        return out;
    }

    private static Layout.Cap home0(Layout layout, Bind b) {
        return layout.find(b.current);
    }

    private static double claim(Bind b, Ctx ctx) {
        return 1 + 2 * ctx.imp.get(b) + (b.current.equals(b.modDefault) ? 0.5 : 0) + (mnemonic(b, ctx.layout.find(b.current)) ? 0.3 : 0);
    }

    private static void keepStrongest(List<Bind> solve, Ctx ctx) {
        Map<Combo, List<Bind>> on = new LinkedHashMap<>();
        for (Bind b : solve) {
            if (!b.current.isNone() && !RESERVED.contains(b.current)) {
                on.computeIfAbsent(b.current, c -> new ArrayList<>()).add(b);
            }
        }
        for (Map.Entry<Combo, List<Bind>> e : on.entrySet()) {
            List<Bind> group = e.getValue();
            Map<Bind, Double> weight = new HashMap<>();
            for (Bind b : group) {
                double w = claim(b, ctx);
                for (Bind o : group) {
                    if (o != b && !ctx.clashPlaced(b, o)) {
                        w += 0.5 * claim(o, ctx);
                    }
                }
                weight.put(b, w);
            }
            group.sort(Comparator.comparingDouble((Bind b) -> -weight.get(b)).thenComparing(b -> -ctx.size.get(b)).thenComparing(b -> b.id));
            Bind first = group.get(0);
            for (Bind b : group) {
                if (ctx.mode == Mode.FULL && ((b == first && (ctx.imp.get(b) < 0.9 || group.size() < 2 || madeCombo(b, e.getKey()))) || (b != first && ctx.clashPlaced(b, first)))) {
                    continue;
                }
                if (!ctx.blocked(b, e.getKey())) {
                    ctx.take(b, e.getKey());
                    solve.remove(b);
                }
            }
        }
    }

    private static void assign(List<Bind> rows, Ctx ctx, List<Combo> slots, Layout layout, Map<Bind, Combo> result) {
        int n = rows.size();
        if (n == 0) {
            return;
        }
        int m = slots.size();
        Set<Combo> slotSet = new HashSet<>(slots);
        double big = NO;
        double[][] cost = new double[n][m + n];
        for (int i = 0; i < n; i++) {
            Bind b = rows.get(i);
            double imp = ctx.imp.get(b);
            boolean onDefault = !b.current.isNone() && b.current.equals(b.modDefault);
            double move = ctx.mode == Mode.FIX ? 40 * claim(b, ctx) : onDefault ? 3 + (mnemonic(b, home0(layout, b)) ? 2 : 0) : 1.5;
            boolean screen = situation(b) == Situation.SCREEN || situation(b) == Situation.OWN_SCREEN;
            Layout.Cap home = layout.find(b.current);
            for (int j = 0; j < m; j++) {
                Combo slot = slots.get(j);
                if (ctx.blocked(b, slot)) {
                    cost[i][j] = big;
                    continue;
                }
                boolean stayFree = b.modDefault.isNone() && ((b.current.isNone() && ctx.kinds.get(b) != Kind.ABILITY) || ctx.family.containsKey(b));
                boolean notOwn = ctx.ownOnly.contains(slot) && !slot.equals(b.modDefault);
                double bad = stayFree || notOwn ? big : badness(b, ctx, slot, layout);
                if (bad >= big) {
                    cost[i][j] = big;
                    continue;
                }
                double c = imp * bad;
                Bind follower = ctx.pairLead.get(b);
                if (follower != null && !slot.equals(b.current) && bestPartner(follower, slot, ctx, slotSet) == null) {
                    c += 3 + 6 * Math.max(imp, ctx.imp.get(follower));
                }
                if (follower != null && slot.equals(Combo.mouse(3))) {
                    c += 1;
                }
                Bind mate = ctx.mate.get(b);
                if (mate != null) {
                    for (Combo p : partners(slot, layout)) {
                        if (ctx.taken.getOrDefault(p, List.of()).contains(mate)) {
                            c -= 2.5;
                            break;
                        }
                    }
                }
                if (!slot.equals(b.current)) {
                    c += move;
                    if (slot.equals(b.modDefault)) {
                        c -= mnemonic(b, layout.find(slot)) ? 2 : 0.5;
                    }
                    Layout.Cap cap = layout.find(slot);
                    if ((ctx.mode == Mode.FIX || screen) && home != null && cap != null && home.zone() != Layout.Zone.MOUSE && cap.zone() != Layout.Zone.MOUSE) {
                        double dx = home.cx() - cap.cx();
                        double dy = home.y() - cap.y();
                        c += Math.max(imp, 0.4) * 0.3 * Math.sqrt(dx * dx + dy * dy);
                    }
                }
                cost[i][j] = c;
            }
            for (int j = m; j < m + n; j++) {
                double need = ctx.need.get(b);
                double free = b.current.isNone() ? need * 12 : need * 25 + move + (b.modDefault.isNone() ? 0 : 2);
                cost[i][j] = j - m == i ? free : big;
            }
        }
        int[] pick = Hungarian.solve(cost);
        for (int i = 0; i < n; i++) {
            Bind b = rows.get(i);
            int j = pick[i];
            Combo to = j >= 0 && j < m && cost[i][j] < big ? slots.get(j) : Combo.NONE;
            result.put(b, to);
            ctx.take(b, to);
        }
    }

    private static double badness(Bind b, Ctx ctx, Combo slot, Layout layout) {
        Kind kind = ctx.kinds.get(b);
        Situation sit = situation(b);
        Layout.Cap cap = layout.find(slot);
        double reach = cap == null ? 10 : cap.reach();
        double extra = 0;
        if (slot.mod() != Combo.NO_MOD && !slot.equals(b.modDefault)) {
            boolean screen = sit == Situation.SCREEN || sit == Situation.OWN_SCREEN;
            if (kind == Kind.ABILITY || ctx.noCombo.contains(b) || ctx.family.containsKey(b) || b.modDefault.isNone() || cap == null || cap.zone() == Layout.Zone.MOUSE) {
                return NO;
            }
            if (!screen && (slot.mod() != Combo.ALT || !mnemonic(b, cap))) {
                return NO;
            }
            extra = screen ? 3 : 7;
        }
        boolean name = mnemonic(b, cap);
        double base = switch (kind) {
            case ABILITY -> reach + (name ? -1 : 0);
            case MENU -> Math.abs(reach - 4) * 0.6 + 1 + (name ? -2.5 : 0) + (cap != null && cap.zone() == Layout.Zone.MOUSE ? 6 : 0);
            case TOGGLE, OTHER -> reach * 0.7 + (name ? -1.5 : 0);
            case SCREEN -> reach * 0.3 + (name ? -1 : 0);
            case RARE -> Math.max(0, 8 - reach) * 0.5;
        };
        return Math.max(0, base) + extra;
    }

    private static boolean mnemonic(Bind b, Layout.Cap cap) {
        if (cap == null || cap.label().length() != 1 || !Character.isLetter(cap.label().charAt(0))) {
            return false;
        }
        char letter = Character.toLowerCase(cap.label().charAt(0));
        if (letter < 'a' || letter > 'z') {
            return false;
        }
        return (INITIALS.computeIfAbsent(b, Smart::initials) & (1 << (letter - 'a'))) != 0;
    }

    private static int initials(Bind b) {
        int bits = 0;
        for (String word : b.name.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            if (!word.isEmpty() && !STOP.contains(word)) {
                bits |= 1 << (word.charAt(0) - 'a');
            }
        }
        return bits;
    }
}
