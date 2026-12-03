package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.ControlFreak;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public final class ControlFreakFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category.register(ControlFreak.CATEGORY.id());
        ControlFreak.init(new FabricPlatform());
        KeyMappingHelper.registerKeyMapping(ControlFreak.OPEN);
        KeyMappingHelper.registerKeyMapping(ControlFreak.CYCLE);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ControlFreak.tick());
    }
}
