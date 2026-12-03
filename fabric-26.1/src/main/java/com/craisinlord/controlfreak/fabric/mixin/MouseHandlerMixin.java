package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.core.Combo;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("TAIL"))
    private void control_freak$button(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS) {
            ControlFreak.input(Combo.mouse(info.button()), info.modifiers());
        }
    }
}
