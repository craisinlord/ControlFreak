package com.craisinlord.controlfreak.client;

import net.minecraft.util.Util;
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
import org.lwjgl.glfw.GLFW;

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
        return mc().screen;
    }

    static void setScreen(Screen s) {
        mc().setScreen(s);
    }

    static boolean loading() {
        return mc().getOverlay() != null;
    }

    static int scan(KeyEvent e) {
        return e.scancode();
    }

    static void toast(Component title, Component body) {
        SystemToast.addOrUpdate(mc().getToastManager(), TOAST, title, body);
    }

    static boolean toastShown() {
        return mc().getToastManager().getToast(SystemToast.class, TOAST) != null;
    }


    static KeyEvent keyEvent(int code, int mods) {
        return new KeyEvent(code, GLFW.glfwGetKeyScancode(code), mods);
    }

    static RenderTarget target() {
        return mc().getMainRenderTarget();
    }

    static void parkCursor() {
        GLFW.glfwSetCursorPos(mc().getWindow().handle(), 0, 0);
    }

    static void window(int w, int h) {
        GLFW.glfwSetWindowSize(mc().getWindow().handle(), w, h);
    }

    static void flatWorld(String name, LevelSettings settings, WorldOptions options) {
        mc().createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createFlatWorldDimensions, new TitleScreen());
    }

    static void openFolder(Path path) {
        Util.getPlatform().openPath(path);
    }

    static net.minecraft.world.item.ItemStack item(String id) {
        net.minecraft.resources.Identifier rl = id == null || id.isBlank() ? null : net.minecraft.resources.Identifier.tryParse(id);
        if (rl == null) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(rl).map(net.minecraft.world.item.ItemStack::new).orElse(net.minecraft.world.item.ItemStack.EMPTY);
    }

    static String itemId(net.minecraft.world.item.ItemStack stack) {
        return stack.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static java.util.List<String> itemIds() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream().map(Object::toString).filter(id -> !id.equals("minecraft:air")).sorted().toList();
    }
}
