package com.craisinlord.controlfreak.neoforge;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "control_freak", dist = Dist.CLIENT)
public final class ControlFreakNeoForge {
    public ControlFreakNeoForge(IEventBus bus) {
        ControlFreak.init(new NeoForgeLoader());
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(ControlFreak.CATEGORY);
            e.register(ControlFreak.OPEN);
            e.register(ControlFreak.CYCLE);
        });
        // lowest so we win over controlling
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> e.setNewScreen(ControlFreak.opening(e.getNewScreen())));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> ControlFreak.tick());
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            if (e.getAction() == GLFW.GLFW_PRESS) {
                ControlFreak.input(Keys.combo(InputConstants.getKey(e.getKeyEvent())), e.getModifiers());
            }
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Post.class, e -> {
            if (e.getAction() == GLFW.GLFW_PRESS) {
                ControlFreak.input(Combo.mouse(e.getButton()), e.getModifiers());
            }
        });
    }
}
