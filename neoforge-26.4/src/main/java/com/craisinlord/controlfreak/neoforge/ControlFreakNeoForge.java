package com.craisinlord.controlfreak.neoforge;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.WheelHud;
import com.craisinlord.controlfreak.client.WheelRun;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "control_freak", dist = Dist.CLIENT)
public final class ControlFreakNeoForge {
    public ControlFreakNeoForge(IEventBus bus) {
        ControlFreak.init(new NeoForgeLoader());
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(ControlFreak.CATEGORY);
            e.register(ControlFreak.OPEN);
            e.register(ControlFreak.CYCLE);
            for (KeyMapping key : ControlFreak.TAP_HOLD) e.register(key);
            for (KeyMapping key : ControlFreak.WHEEL_OPEN) e.register(key);
            for (KeyMapping key : ControlFreak.WHEEL_FIRE) e.register(key);
        });
        // lowest so we win over controlling
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> e.setNewScreen(ControlFreak.opening(e.getNewScreen())));
        bus.addListener(RegisterHudLayersEvent.class, e -> e.registerAbove(VanillaHudLayers.CROSSHAIR, Identifier.fromNamespaceAndPath("control_freak", "wheel"), WheelHud::render));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> WheelRun.preTick());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> ControlFreak.tick());
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            if (e.getAction() == InputConstants.PRESS) {
                ControlFreak.input(Keys.combo(InputConstants.getKey(e.getKeyEvent())), e.getModifiers());
            } else if (e.getAction() == InputConstants.RELEASE) {
                ControlFreak.release(Keys.combo(InputConstants.getKey(e.getKeyEvent())));
            }
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Post.class, e -> {
            if (e.getAction() == InputConstants.PRESS) {
                ControlFreak.input(Combo.mouse(Keys.button(e.getButton())), e.getModifiers());
            } else if (e.getAction() == InputConstants.RELEASE) {
                ControlFreak.release(Combo.mouse(Keys.button(e.getButton())));
            }
        });
    }
}

