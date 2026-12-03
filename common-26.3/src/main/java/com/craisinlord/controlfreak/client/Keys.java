package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Layout;
import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;

public final class Keys {
    static final Set<String> VANILLA_CATS = Set.of("key.categories.movement", "key.categories.misc", "key.categories.multiplayer", "key.categories.gameplay",
            "key.categories.inventory", "key.categories.creative", "key.categories.spectator", "key.categories.debug");
    static final Set<String> VANILLA = Set.of("key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.drop",
            "key.inventory", "key.chat", "key.playerlist", "key.pickItem", "key.command", "key.socialInteractions", "key.screenshot", "key.togglePerspective", "key.smoothCamera",
            "key.fullscreen", "key.spectatorOutlines", "key.swapOffhand", "key.saveToolbarActivator", "key.loadToolbarActivator", "key.advancements",
            "key.quickActions", "key.toggleGui", "key.toggleSpectatorShaderEffects", "key.spectatorHotbar");
    // combos, layouts and saved files speak glfw codes, 26.3 runs on sdl scancodes. pairs matched by key name
    private static final Int2IntMap TO_SDL = new Int2IntOpenHashMap();
    private static final Int2IntMap TO_GLFW = new Int2IntOpenHashMap();
    private static Map<String, String> modNames;
    static Loader loader;

    static {
        for (int i = 0; i < 26; i++) {
            pair(65 + i, 4 + i);
        }
        for (int i = 0; i < 9; i++) {
            pair(49 + i, 30 + i);
            pair(321 + i, 89 + i);
        }
        for (int i = 0; i < 12; i++) {
            pair(290 + i, 58 + i);
            pair(302 + i, 104 + i);
        }
        int[] rest = {48, 39, 320, 98, 32, 44, 39, 52, 44, 54, 45, 45, 46, 55, 47, 56, 59, 51, 61, 46, 91, 47, 92, 49, 93, 48, 96, 53, 161, 100, 162, 50, 256, 41, 257, 40,
                258, 43, 259, 42, 260, 73, 261, 76, 262, 79, 263, 80, 264, 81, 265, 82, 266, 75, 267, 78, 268, 74, 269, 77, 280, 57, 281, 71, 282, 83, 283, 70, 284, 72,
                330, 99, 331, 84, 332, 85, 333, 86, 334, 87, 335, 88, 336, 103, 340, 225, 341, 224, 342, 226, 343, 227, 344, 229, 345, 228, 346, 230, 347, 231, 348, 118};
        for (int i = 0; i < rest.length; i += 2) {
            pair(rest[i], rest[i + 1]);
        }
        TO_GLFW.put(220, 330);
        TO_GLFW.defaultReturnValue(-1);
        TO_SDL.defaultReturnValue(-1);
    }

    private static void pair(int glfw, int sdl) {
        TO_SDL.put(glfw, sdl);
        TO_GLFW.put(sdl, glfw);
    }

    private Keys() {
    }

    public static Combo combo(InputConstants.Key key) {
        return combo(key, Combo.NO_MOD);
    }

    public static Combo combo(InputConstants.Key key, int mod) {
        if (key == null || key.equals(InputConstants.UNKNOWN)) {
            return Combo.NONE;
        }
        int v = key.getValue();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return new Combo(Combo.MOUSE, button(v), mod);
        }
        int glfw = TO_GLFW.get(v);
        // keys glfw never had keep their scancode
        return glfw == -1 ? new Combo(Combo.SCAN, v, mod) : new Combo(Combo.KEY, glfw, mod);
    }

    public static Combo current(KeyMapping k) {
        return loader.current(k);
    }

    public static Combo modDefault(KeyMapping k) {
        return loader.modDefault(k);
    }

    public static InputConstants.Key key(Combo c) {
        return switch (c.type()) {
            case Combo.KEY -> TO_SDL.containsKey(c.code()) ? InputConstants.Type.KEYBOARD.getOrCreate(TO_SDL.get(c.code())) : InputConstants.UNKNOWN;
            case Combo.MOUSE -> InputConstants.Type.MOUSE.getOrCreate(sdlButton(c.code()));
            case Combo.SCAN -> InputConstants.Type.KEYBOARD.getOrCreate(c.code());
            default -> InputConstants.UNKNOWN;
        };
    }

    public static Combo ofCode(int sdl) {
        return combo(InputConstants.Type.KEYBOARD.getOrCreate(sdl));
    }

    // sdl buttons start at 1 and swap middle and right
    public static int button(int sdl) {
        return sdl == 1 ? 0 : sdl == 3 ? 1 : sdl == 2 ? 2 : sdl - 1;
    }

    public static int sdlButton(int button) {
        return button == 0 ? 1 : button == 1 ? 3 : button == 2 ? 2 : button + 1;
    }

    public static int modFromBits(int bits) {
        return ((bits & InputConstants.MOD_CONTROL) != 0 ? Combo.CTRL : 0) | ((bits & InputConstants.MOD_SHIFT) != 0 ? Combo.SHIFT : 0) | ((bits & InputConstants.MOD_ALT) != 0 ? Combo.ALT : 0);
    }

    // what this loader can bind: nothing, one modifier, or any mix
    public static int fit(int mod) {
        return !loader.modifiers() ? Combo.NO_MOD : loader.multiMods() ? mod : Combo.first(mod);
    }

    public static boolean isModifierKey(int code) {
        return code == InputConstants.KEY_LSHIFT || code == InputConstants.KEY_RSHIFT || code == InputConstants.KEY_LCONTROL || code == InputConstants.KEY_RCONTROL
                || code == InputConstants.KEY_LALT || code == InputConstants.KEY_RALT;
    }

    public static void apply(KeyMapping k, Combo c) {
        loader.apply(k, c);
    }

    public static String label(Combo c) {
        if (c == null || c.isNone()) {
            return I18n.get("control_freak.key.none");
        }
        // innermost first so it reads Ctrl + Shift + Alt + key
        String out = keyOnly(c);
        if ((c.mod() & Combo.ALT) != 0) {
            out = I18n.get("control_freak.mod.alt", out);
        }
        if ((c.mod() & Combo.SHIFT) != 0) {
            out = I18n.get("control_freak.mod.shift", out);
        }
        if ((c.mod() & Combo.CTRL) != 0) {
            out = I18n.get("control_freak.mod.ctrl", out);
        }
        return out;
    }

    public static String keyOnly(Combo c) {
        if (c == null || c.isNone()) {
            return "";
        }
        // the game often has no name for scancode keys, the board does
        if (c.type() == Combo.SCAN && State.I != null) {
            Layout.Cap cap = State.I.layout().find(c);
            if (cap != null && !cap.label().isEmpty()) {
                return cap.label();
            }
        }
        return key(c).getDisplayName().getString();
    }

    static Layout.Scan scan() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        boolean mac = os.contains("mac");
        return mac ? Layout.Scan.SDL_MAC : Layout.Scan.SDL;
    }

    public static int held() {
        Minecraft mc = Minecraft.getInstance();
        return (mc.hasControlDown() ? Combo.CTRL : 0) | (mc.hasShiftDown() ? Combo.SHIFT : 0) | (mc.hasAltDown() ? Combo.ALT : 0);
    }

    public static Bind.Place place(KeyMapping k) {
        return loader.place(k);
    }

    public static String placeLabel(KeyMapping k) {
        return switch (place(k)) {
            case ANY -> I18n.get("control_freak.place.any");
            case GAME -> I18n.get("control_freak.place.game");
            case GUI -> I18n.get("control_freak.place.gui");
            case OTHER -> I18n.get("control_freak.place.other", loader.contextName(k));
        };
    }

    public static String name(KeyMapping k) {
        String id = k.getName();
        if (Language.getInstance().has(id)) {
            return I18n.get(id);
        }
        String last = id.substring(id.lastIndexOf('.') + 1).replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').trim();
        return last.isEmpty() ? id : Character.toUpperCase(last.charAt(0)) + last.substring(1);
    }

    public static boolean overlap(KeyMapping a, KeyMapping b) {
        if (a.getCategory() == KeyMapping.Category.DEBUG && b.getCategory() == KeyMapping.Category.DEBUG) {
            // overlay + modifier share F3, crash is a 10s hold sharing C with copy location
            return f3(a) && f3(b) && !a.getName().equals("key.debug.crash") && !b.getName().equals("key.debug.crash");
        }
        return !f3(a) && !f3(b) && loader.overlap(a, b);
    }

    // debug keys are F3 + key, they only meet each other
    static boolean f3(KeyMapping k) {
        return k.getCategory() == KeyMapping.Category.DEBUG && !k.getName().equals("key.debug.overlay") && !k.getName().equals("key.debug.modifier");
    }

    // vanilla keeps the 1.21 ids so core rules and pack files still match
    public static String category(KeyMapping k) {
        Identifier id = k.getCategory().id();
        return id.getNamespace().equals("minecraft") ? "key.categories." + id.getPath() : id.toLanguageKey("key.category");
    }

    static String catKey(String cat) {
        return cat.startsWith("key.categories.") ? "key.category.minecraft." + cat.substring("key.categories.".length()) : cat;
    }

    public static String modName(KeyMapping k) {
        if (modNames == null) {
            modNames = loader.modNames();
        }
        String id = k.getName();
        String cat = category(k);
        if (VANILLA.contains(id) || id.startsWith("key.hotbar.") || id.startsWith("key.spectator")) {
            return "Minecraft";
        }
        for (String text : new String[] {id, cat}) {
            for (String part : text.split("\\.")) {
                String found = modNames.get(part);
                if (found != null && !part.equals("minecraft") && !part.equals("neoforge")) {
                    return found;
                }
            }
        }
        for (String text : new String[] {id, cat}) {
            for (String part : text.split("[._]")) {
                String found = modNames.get(part);
                if (found != null && part.length() > 2 && !part.equals("minecraft") && !part.equals("key")) {
                    return found;
                }
            }
        }
        // vanilla category and an id that names no mod: ask the lang files who ships its name
        String ns = id.startsWith("key.control_freak") ? null : LangOwners.owner(id);
        if (ns != null && modNames.containsKey(ns)) {
            return modNames.get(ns);
        }
        if (VANILLA_CATS.contains(cat)) {
            return id.startsWith("key.control_freak") ? "Control Freak" : "Minecraft";
        }
        return I18n.get(catKey(cat));
    }
}
