package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Layout;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class Keys {
    static final Set<String> VANILLA_CATS = Set.of("key.categories.movement", "key.categories.misc", "key.categories.multiplayer", "key.categories.gameplay",
            "key.categories.inventory", "key.categories.creative", "key.categories.spectator", "key.categories.debug");
    static final Set<String> VANILLA = Set.of("key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.drop",
            "key.inventory", "key.chat", "key.playerlist", "key.pickItem", "key.command", "key.socialInteractions", "key.screenshot", "key.togglePerspective", "key.smoothCamera",
            "key.fullscreen", "key.spectatorOutlines", "key.swapOffhand", "key.saveToolbarActivator", "key.loadToolbarActivator", "key.advancements",
            "key.quickActions", "key.toggleGui", "key.toggleSpectatorShaderEffects", "key.spectatorHotbar");
    private static Map<String, String> modNames;
    static Loader loader;

    private Keys() {
    }

    public static Combo combo(InputConstants.Key key) {
        return combo(key, Combo.NO_MOD);
    }

    public static Combo combo(InputConstants.Key key, int mod) {
        if (key == null || key.getValue() == -1) {
            return Combo.NONE;
        }
        int type = switch (key.getType()) {
            case KEYSYM -> Combo.KEY;
            case MOUSE -> Combo.MOUSE;
            case SCANCODE -> Combo.SCAN;
        };
        return new Combo(type, key.getValue(), mod);
    }

    public static Combo current(KeyMapping k) {
        return loader.current(k);
    }

    public static Combo modDefault(KeyMapping k) {
        return loader.modDefault(k);
    }

    public static InputConstants.Key key(Combo c) {
        return switch (c.type()) {
            case Combo.KEY -> InputConstants.Type.KEYSYM.getOrCreate(c.code());
            case Combo.MOUSE -> InputConstants.Type.MOUSE.getOrCreate(c.code());
            case Combo.SCAN -> InputConstants.Type.SCANCODE.getOrCreate(c.code());
            default -> InputConstants.UNKNOWN;
        };
    }

    // glfw codes are what core uses already, 26.3 has to convert
    public static Combo ofCode(int key) {
        return Combo.key(key);
    }

    public static int button(int b) {
        return b;
    }

    public static int sdlButton(int b) {
        return b;
    }

    public static int modFromBits(int bits) {
        return ((bits & GLFW.GLFW_MOD_CONTROL) != 0 ? Combo.CTRL : 0) | ((bits & GLFW.GLFW_MOD_SHIFT) != 0 ? Combo.SHIFT : 0) | ((bits & GLFW.GLFW_MOD_ALT) != 0 ? Combo.ALT : 0);
    }

    // what this loader can bind: nothing, one modifier, or any mix
    public static int fit(int mod) {
        return !loader.modifiers() ? Combo.NO_MOD : loader.multiMods() ? mod : Combo.first(mod);
    }

    public static boolean isModifierKey(int code) {
        return code == GLFW.GLFW_KEY_LEFT_SHIFT || code == GLFW.GLFW_KEY_RIGHT_SHIFT || code == GLFW.GLFW_KEY_LEFT_CONTROL || code == GLFW.GLFW_KEY_RIGHT_CONTROL
                || code == GLFW.GLFW_KEY_LEFT_ALT || code == GLFW.GLFW_KEY_RIGHT_ALT;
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
        return mac ? Layout.Scan.MAC : os.contains("win") ? Layout.Scan.WINDOWS : Layout.Scan.LINUX;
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
        if (I18n.exists(id)) {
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
