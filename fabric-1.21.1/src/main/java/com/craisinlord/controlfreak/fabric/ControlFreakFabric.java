package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.WheelHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public final class ControlFreakFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ControlFreak.init(new FabricKeyLoader());
        ClientTickEvents.START_CLIENT_TICK.register(mc -> ControlFreak.preTick());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ControlFreak.tick());
        HudRenderCallback.EVENT.register((g, delta) -> WheelHud.render(g));
    }
}
