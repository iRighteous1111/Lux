package dev.lux.mixin;

import dev.lux.event.EventBus;
import dev.lux.event.impl.ClientTickEvent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft {
    @Inject(method = "tick", at = @At("TAIL"))
    private void lux$tick(CallbackInfo ci) {
        EventBus.post(new ClientTickEvent());
    }
}
