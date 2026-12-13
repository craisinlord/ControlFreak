package com.craisinlord.controlfreak.neoforge;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.WheelHud;
import com.craisinlord.controlfreak.client.WheelRun;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "control_freak", dist = Dist.CLIENT)
public final class ControlFreakNeoForge {
    public ControlFreakNeoForge(IEventBus bus) {
        ControlFreak.init(new NeoForgeLoader());
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(ControlFreak.CATEGORY);
            ControlFreak.keys().forEach(e::register);
        });
        // lowest so we win over controlling
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> e.setNewScreen(ControlFreak.opening(e.getNewScreen())));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> ControlFreak.preTick());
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
        // wheels eat clicks and scrolls while open
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.MouseButton.Pre.class, e -> {
            if (e.getAction() == InputConstants.PRESS && WheelRun.click(Keys.button(e.getButton()))) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.MouseScrollingEvent.class, e -> {
            if (WheelRun.scroll(e.getScrollDeltaY())) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(CalculatePlayerTurnEvent.class, e -> WheelRun.takeMouse());
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Post.class, e -> WheelHud.render(e.getGuiGraphics()));
    }
}
