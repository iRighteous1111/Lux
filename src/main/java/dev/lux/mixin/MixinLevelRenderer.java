package dev.lux.mixin;

import dev.lux.event.EventBus;
import dev.lux.event.impl.WorldRenderEvent;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class MixinLevelRenderer {
    @Inject(method = "submitFeatures", at = @At("TAIL"))
    private void lux$submitFeatures(
        LevelRenderState levelRenderState,
        SubmitNodeCollector submitNodeCollector,
        boolean renderBlockOutline,
        CallbackInfo ci
    ) {
        EventBus.post(new WorldRenderEvent(levelRenderState.cameraRenderState, submitNodeCollector));
    }
}
