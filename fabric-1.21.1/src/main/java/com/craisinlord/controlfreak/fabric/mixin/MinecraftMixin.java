package com.craisinlord.controlfreak.fabric.mixin;

import com.craisinlord.controlfreak.client.ControlFreak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen control_freak$swap(Screen screen) {
        return ControlFreak.opening(screen);
    }
}
