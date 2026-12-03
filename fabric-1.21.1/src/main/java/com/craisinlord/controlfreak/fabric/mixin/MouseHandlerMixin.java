package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.core.Combo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onPress", at = @At("RETURN"))
    private void control_freak$button(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && window == Minecraft.getInstance().getWindow().getWindow()) {
            ControlFreak.input(Combo.mouse(button), mods);
        }
    }
}
