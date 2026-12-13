package dev.lux.capture;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Window.class)
public abstract class MixinWindowHidden {
    @ModifyArg(
        method = "createWindow",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"
        ),
        index = 3
    )
    private long lux$hidden(long flags) {
        System.out.println("LAB: SDL_WINDOW_HIDDEN");
        return flags | 8L;
    }
}
