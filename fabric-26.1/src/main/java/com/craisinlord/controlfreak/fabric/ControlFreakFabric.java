package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.WheelHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class ControlFreakFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category.register(ControlFreak.CATEGORY.id());
        ControlFreak.init(new FabricPlatform());
        ControlFreak.keys().forEach(KeyMappingHelper::registerKeyMapping);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> ControlFreak.preTick());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ControlFreak.tick());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("control_freak", "wheel"), (g, delta) -> WheelHud.render(g));
    }
}
