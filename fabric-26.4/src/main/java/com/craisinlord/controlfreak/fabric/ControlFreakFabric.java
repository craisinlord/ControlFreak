package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.WheelHud;
import com.craisinlord.controlfreak.client.WheelRun;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class ControlFreakFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category.register(ControlFreak.CATEGORY.id());
        ControlFreak.init(new FabricPlatform());
        KeyMappingHelper.registerKeyMapping(ControlFreak.OPEN);
        KeyMappingHelper.registerKeyMapping(ControlFreak.CYCLE);
        for (KeyMapping key : ControlFreak.TAP_HOLD) KeyMappingHelper.registerKeyMapping(key);
        for (KeyMapping key : ControlFreak.WHEEL_OPEN) KeyMappingHelper.registerKeyMapping(key);
        for (KeyMapping key : ControlFreak.WHEEL_FIRE) KeyMappingHelper.registerKeyMapping(key);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath("control_freak", "wheel"), WheelHud::render);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> WheelRun.preTick());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ControlFreak.tick());
    }
}

