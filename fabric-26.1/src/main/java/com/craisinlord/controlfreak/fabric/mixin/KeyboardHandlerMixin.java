package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("TAIL"))
    private void control_freak$key(long handle, int action, KeyEvent event, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS) {
            ControlFreak.input(Keys.combo(InputConstants.getKey(event)), event.modifiers());
        } else if (action == GLFW.GLFW_RELEASE) {
            ControlFreak.release(Keys.combo(InputConstants.getKey(event)));
        }
    }
}
