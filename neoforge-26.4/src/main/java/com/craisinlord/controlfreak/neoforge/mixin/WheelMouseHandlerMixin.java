package com.craisinlord.controlfreak.neoforge.mixin;

import com.craisinlord.controlfreak.client.Keys;
import com.craisinlord.controlfreak.client.WheelRun;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class WheelMouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void controlFreak$wheelClick(long window, MouseButtonInfo info, int action, CallbackInfo result) {
        if (action == InputConstants.PRESS && WheelRun.click(Keys.button(info.button()))) {
            result.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void controlFreak$wheelScroll(long window, double x, double y, CallbackInfo result) {
        if (WheelRun.scroll(y)) {
            result.cancel();
        }
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void controlFreak$wheelMove(CallbackInfo result) {
        WheelRun.takeMouse();
    }
}
