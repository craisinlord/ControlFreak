package com.craisinlord.controlfreak.client;

import net.minecraft.util.Util;
import java.nio.file.Path;
import com.mojang.blaze3d.pipeline.RenderTarget;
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

// 26.3 moved screens onto Gui and input onto sdl, this keeps 26-shared the same for both
final class Mc {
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

    // dev test run only from here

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
}
