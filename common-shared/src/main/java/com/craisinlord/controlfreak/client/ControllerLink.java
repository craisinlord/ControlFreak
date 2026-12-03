package com.craisinlord.controlfreak.client;

import net.minecraft.client.gui.screens.Screen;

// controlify keeps controller binds itself and has no stable api for them, so we only open its screen.
// the loader's mod config hook first (fabric only has one with mod menu), then its own screens by name: v4, v3, v2
final class ControllerLink {
    static final String ID = "controlify";
    private static final String[] SCREENS = {"dev.isxander.controlify.impl.gui.screen.ControlifySettingsScreen", "dev.isxander.controlify.gui.screen.ControlifySettingsScreen",
            "dev.isxander.controlify.gui.screen.ModConfigOpenerScreen"};

    private ControllerLink() {
    }

    static boolean present() {
        return Keys.loader.isLoaded(ID);
    }

    static Screen screen(Screen parent) {
        try {
            Screen s = Keys.loader.configScreen(ID, parent);
            if (s != null) {
                return s;
            }
        } catch (Throwable ignored) {
        }
        for (String name : SCREENS) {
            try {
                return (Screen) Class.forName(name).getConstructor(Screen.class).newInstance(parent);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
