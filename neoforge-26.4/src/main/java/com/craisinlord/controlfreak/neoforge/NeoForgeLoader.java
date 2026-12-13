package com.craisinlord.controlfreak.neoforge;

import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.Loader;
import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforgespi.language.IModInfo;

final class NeoForgeLoader implements Loader {
    @Override
    public Screen configScreen(String modId, Screen parent) {
        return ModList.get().getModContainerById(modId).flatMap(c -> c.getCustomExtension(IConfigScreenFactory.class).map(f -> f.createScreen(c, parent))).orElse(null);
    }

    @Override
    public String name() {
        return "NeoForge";
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Map<String, String> modNames() {
        Map<String, String> out = new HashMap<>();
        for (IModInfo info : ModList.get().getMods()) {
            out.put(info.getModId(), info.getDisplayName());
        }
        return out;
    }

    @Override
    public boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean modifiers() {
        return true;
    }

    @Override
    public boolean contexts() {
        return true;
    }

    @Override
    public Combo current(KeyMapping k) {
        return Keys.combo(k.getKey(), mod(k.getKeyModifier()));
    }

    @Override
    public Combo modDefault(KeyMapping k) {
        return Keys.combo(k.getDefaultKey(), mod(k.getDefaultKeyModifier()));
    }

    @Override
    public void apply(KeyMapping k, Combo c) {
        KeyModifier m = switch (Combo.first(c.mod())) {
            case Combo.SHIFT -> KeyModifier.SHIFT;
            case Combo.CTRL -> KeyModifier.CONTROL;
            case Combo.ALT -> KeyModifier.ALT;
            default -> KeyModifier.NONE;
        };
        k.setKeyModifierAndCode(m, Keys.key(c));
    }

    private static int mod(KeyModifier m) {
        return switch (m) {
            case SHIFT -> Combo.SHIFT;
            case CONTROL -> Combo.CTRL;
            case ALT -> Combo.ALT;
            default -> Combo.NO_MOD;
        };
    }

    @Override
    public Bind.Place place(KeyMapping k) {
        IKeyConflictContext ctx = k.getKeyConflictContext();
        if (ctx == KeyConflictContext.UNIVERSAL) {
            return Bind.Place.ANY;
        }
        if (ctx == KeyConflictContext.IN_GAME) {
            return Bind.Place.GAME;
        }
        if (ctx == KeyConflictContext.GUI) {
            return Bind.Place.GUI;
        }
        return Bind.Place.OTHER;
    }

    @Override
    public String contextName(KeyMapping k) {
        String name = k.getKeyConflictContext().getClass().getSimpleName();
        return name.isEmpty() ? k.getKeyConflictContext().toString() : name;
    }

    @Override
    public boolean overlap(KeyMapping a, KeyMapping b) {
        IKeyConflictContext x = a.getKeyConflictContext();
        IKeyConflictContext y = b.getKeyConflictContext();
        return x.conflicts(y) || y.conflicts(x);
    }

    @Override
    public KeyMapping newKey(String name, KeyMapping.Category category) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category);
    }

    @Override
    public void screenOnly(KeyMapping k, boolean on) {
        k.setKeyConflictContext(on ? KeyConflictContext.GUI : KeyConflictContext.IN_GAME);
    }
}

