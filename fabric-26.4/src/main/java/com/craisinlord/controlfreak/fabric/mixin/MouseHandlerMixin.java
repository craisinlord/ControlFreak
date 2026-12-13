package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.WheelRun;
import com.craisinlord.controlfreak.core.Combo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("TAIL"))
    private void control_freak$button(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action == InputConstants.PRESS) {
            ControlFreak.input(Combo.mouse(Keys.button(info.button())), info.modifiers());
        } else if (action == InputConstants.RELEASE) {
            ControlFreak.release(Combo.mouse(Keys.button(info.button())));
        }
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void control_freak$wheelClick(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action == InputConstants.PRESS && WheelRun.click(Keys.button(info.button()))) {
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void control_freak$wheelScroll(long handle, double x, double y, CallbackInfo ci) {
        if (WheelRun.scroll(y)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void control_freak$wheelMove(CallbackInfo ci) {
        WheelRun.takeMouse();
    }
}

