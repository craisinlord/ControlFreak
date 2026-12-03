package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;

// fabric has no modifiers or conflict contexts -> plain keys, Place.ANY
public interface Loader {
    String name();

    Path configDir();

    Map<String, String> modNames();

    boolean isLoaded(String modId);

    boolean modifiers();

    // false when the game fires only one bind per key (vanilla on fabric)
    default boolean allFire() {
        return true;
    }

    // more than one modifier on a key at once
    default boolean multiMods() {
        return false;
    }

    // another mod's own settings screen, null if the loader cant find one
    default Screen configScreen(String modId, Screen parent) throws Exception {
        return null;
    }

    boolean contexts();

    Combo current(KeyMapping k);

    Combo modDefault(KeyMapping k);

    void apply(KeyMapping k, Combo c);

    Bind.Place place(KeyMapping k);

    String contextName(KeyMapping k);

    boolean overlap(KeyMapping a, KeyMapping b);

    KeyMapping newKey(String name, KeyMapping.Category category);

    // only used by the dev test run
    void screenOnly(KeyMapping k, boolean on);
}
