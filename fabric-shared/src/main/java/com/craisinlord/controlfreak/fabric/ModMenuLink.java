package com.craisinlord.controlfreak.fabric;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;

// a mod's config screen through its mod menu entrypoint, without needing mod menu to build
final class ModMenuLink {
    private ModMenuLink() {
    }

    static Screen screen(String modId, Screen parent) throws ReflectiveOperationException {
        for (EntrypointContainer<Object> e : FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class)) {
            if (!e.getProvider().getMetadata().getId().equals(modId)) {
                continue;
            }
            Object api = e.getEntrypoint();
            Object factory = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi").getMethod("getModConfigScreenFactory").invoke(api);
            Method create = Class.forName("com.terraformersmc.modmenu.api.ConfigScreenFactory").getMethod("create", Screen.class);
            return factory == null ? null : (Screen) create.invoke(factory, parent);
        }
        return null;
    }
}
