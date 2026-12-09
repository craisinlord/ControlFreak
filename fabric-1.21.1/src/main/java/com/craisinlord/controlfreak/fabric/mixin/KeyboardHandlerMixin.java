package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("RETURN"))
    private void control_freak$key(long window, int key, int scan, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && window == Minecraft.getInstance().getWindow().getWindow()) {
            ControlFreak.input(Keys.combo(InputConstants.getKey(key, scan)), mods);
        } else if (action == GLFW.GLFW_RELEASE && window == Minecraft.getInstance().getWindow().getWindow()) {
            ControlFreak.release(Keys.combo(InputConstants.getKey(key, scan)));
        }
    }
}
