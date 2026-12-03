package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.client.ControlFreak;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class ControlFreakFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ControlFreak.init(new FabricKeyLoader());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ControlFreak.tick());
    }
}
