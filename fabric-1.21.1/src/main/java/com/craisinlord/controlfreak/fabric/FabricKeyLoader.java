package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.Loader;
import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;

// no conflict contexts on fabric, everything is ANY. modifiers only with amecs
final class FabricKeyLoader implements Loader {
    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public Map<String, String> modNames() {
        Map<String, String> out = new HashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            out.put(mod.getMetadata().getId(), mod.getMetadata().getName());
        }
        return out;
    }

    @Override
    public boolean isLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean allFire() {
        return false;
    }

    @Override
    public boolean modifiers() {
        return Amecs.LOADED;
    }

    @Override
    public boolean multiMods() {
        return Amecs.LOADED;
    }

    @Override
    public Screen configScreen(String modId, Screen parent) throws ReflectiveOperationException {
        return ModMenuLink.screen(modId, parent);
    }

    @Override
    public boolean contexts() {
        return false;
    }

    @Override
    public Combo current(KeyMapping k) {
        Combo key = Keys.combo(KeyBindingHelper.getBoundKeyOf(k));
        return Amecs.LOADED ? key.withMod(Amecs.mod(k)) : key;
    }

    @Override
    public Combo modDefault(KeyMapping k) {
        Combo key = Keys.combo(k.getDefaultKey());
        return Amecs.LOADED ? key.withMod(Amecs.defaultMod(k)) : key;
    }

    @Override
    public void apply(KeyMapping k, Combo c) {
        k.setKey(Keys.key(c));
        if (Amecs.LOADED) {
            Amecs.set(k, c.mod());
        }
    }

    @Override
    public Bind.Place place(KeyMapping k) {
        return Bind.Place.ANY;
    }

    @Override
    public String contextName(KeyMapping k) {
        return "";
    }

    @Override
    public boolean overlap(KeyMapping a, KeyMapping b) {
        return true;
    }

    @Override
    public KeyMapping newKey(String name, String category) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
    }

    @Override
    public void screenOnly(KeyMapping k, boolean on) {
    }
}
