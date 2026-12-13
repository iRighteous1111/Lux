package dev.lux.mixin;

import dev.lux.event.EventBus;
import dev.lux.event.impl.PlayerJumpEvent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity {
    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void lux$jump(CallbackInfo ci) {
        EventBus.post(new PlayerJumpEvent(this));
    }
}
