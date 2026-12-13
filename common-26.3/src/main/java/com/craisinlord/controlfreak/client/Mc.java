package com.craisinlord.controlfreak.client;

import com.mojang.blaze3d.Blaze3D;
import java.nio.file.Path;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

// 26.3 moved screens onto Gui and input onto sdl, this keeps 26-shared the same for both
final class Mc {
    static void visible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    static SimpleSoundInstance clickSound() {
        return SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F);
    }

    static KeyEvent keyEvent(int key, int scan, int modifiers) {
        return new KeyEvent(key, scan, modifiers);
    }

    static ItemStack item(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null) {
            return ItemStack.EMPTY;
        }
        return BuiltInRegistries.ITEM.getOptional(key).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static List<String> itemIds() {
        return BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString).sorted().toList();
    }


    static double mouseX(Minecraft client) {
        return client.mouseHandler.xpos();
    }

    static double mouseY(Minecraft client) {
        return client.mouseHandler.ypos();
    }

    static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();

    private Mc() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    static Screen screen() {
        return mc().gui.screen();
    }

    static void setScreen(Screen s) {
        mc().gui.setScreen(s);
    }

    static boolean loading() {
        return mc().gui.overlay() != null;
    }

    static int scan(KeyEvent e) {
        return e.keycode();
    }

    static void toast(Component title, Component body) {
        SystemToast.addOrUpdate(mc().gui.toastManager(), TOAST, title, body);
    }

    static boolean toastShown() {
        return mc().gui.toastManager().getToast(SystemToast.class, TOAST) != null;
    }

    // dev test run only from here

    static KeyEvent keyEvent(int code, int mods) {
        return new KeyEvent(code, 0, mods);
    }

    static RenderTarget target() {
        return mc().gameRenderer.mainRenderTarget();
    }

    static void parkCursor() {
        // sdl reports the real cursor
        mc().mouseHandler.onMove(mc().getWindow().handle(), 0, 0, 0, 0);
    }

    static void window(int w, int h) {
        mc().getWindow().setWindowed(w, h);
    }

    static void flatWorld(String name, LevelSettings settings, WorldOptions options) {
        mc().createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createTestWorldDimensions, new TitleScreen());
    }

    static void openFolder(Path path) {
        Blaze3D.openPath(path);
    }
}
