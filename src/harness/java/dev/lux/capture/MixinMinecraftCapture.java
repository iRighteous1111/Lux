package dev.lux.capture;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftCapture {
    @Inject(method = "tick", at = @At("TAIL"))
    private void lux$runTest(CallbackInfo ci) {
        LabHarness.tick();
    }

    @Inject(method = "renderFrame", at = @At("TAIL"))
    private void lux$capture(boolean tick, CallbackInfo ci) {
        LabHarness.capture();
    }
}
