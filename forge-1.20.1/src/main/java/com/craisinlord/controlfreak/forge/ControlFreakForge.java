package com.craisinlord.controlfreak.forge;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.WheelHud;
import com.craisinlord.controlfreak.client.WheelRun;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

@Mod("control_freak")
public final class ControlFreakForge {
    public ControlFreakForge(FMLJavaModLoadingContext ctx) {
        if (FMLEnvironment.dist.isClient()) {
            client(ctx.getModEventBus());
        }
    }

    private static void client(IEventBus bus) {
        ControlFreak.init(new ForgeLoader());
        bus.addListener((RegisterKeyMappingsEvent e) -> ControlFreak.keys().forEach(e::register));
        // lowest so we win over controlling
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ScreenEvent.Opening e) -> e.setNewScreen(ControlFreak.opening(e.getNewScreen())));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) {
                ControlFreak.preTick();
            } else {
                ControlFreak.tick();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((InputEvent.Key e) -> {
            if (e.getAction() == GLFW.GLFW_PRESS) {
                ControlFreak.input(Keys.combo(InputConstants.getKey(e.getKey(), e.getScanCode())), e.getModifiers());
            } else if (e.getAction() == GLFW.GLFW_RELEASE) {
                ControlFreak.release(Keys.combo(InputConstants.getKey(e.getKey(), e.getScanCode())));
            }
        });
        MinecraftForge.EVENT_BUS.addListener((InputEvent.MouseButton.Post e) -> {
            if (e.getAction() == GLFW.GLFW_PRESS) {
                ControlFreak.input(Combo.mouse(e.getButton()), e.getModifiers());
            } else if (e.getAction() == GLFW.GLFW_RELEASE) {
                ControlFreak.release(Combo.mouse(e.getButton()));
            }
        });
        // wheels eat clicks and scrolls while open
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.MouseButton.Pre e) -> {
            if (e.getAction() == GLFW.GLFW_PRESS && WheelRun.click(e.getButton())) {
                e.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.MouseScrollingEvent e) -> {
            if (WheelRun.scroll(e.getScrollDelta())) {
                e.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) {
                WheelRun.lockView();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> WheelHud.render(e.getGuiGraphics()));
    }
}
