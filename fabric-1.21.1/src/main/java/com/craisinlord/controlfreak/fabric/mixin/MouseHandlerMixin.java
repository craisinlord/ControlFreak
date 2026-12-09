package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.WheelRun;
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
        } else if (action == GLFW.GLFW_RELEASE && window == Minecraft.getInstance().getWindow().getWindow()) {
            ControlFreak.release(Combo.mouse(button));
        }
    }

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void control_freak$wheelClick(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && window == Minecraft.getInstance().getWindow().getWindow() && WheelRun.click(button)) {
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void control_freak$wheelScroll(long window, double x, double y, CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().getWindow() && WheelRun.scroll(y)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void control_freak$wheelMove(CallbackInfo ci) {
        WheelRun.takeMouse();
    }
}
