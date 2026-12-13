package dev.lux.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.lux.features.impl.cosmetics.chams.HeldChams;
import dev.lux.features.impl.cosmetics.jumpcircle.JumpCircleRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPipelines.class)
public abstract class MixinRenderPipelines {
    @Shadow
    private static RenderPipeline register(RenderPipeline pipeline) {
        throw new AssertionError();
    }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void lux$register(CallbackInfo ci) {
        register(HeldChams.PIPELINE);
        for (RenderPipeline pipeline : JumpCircleRenderer.PIPELINES) {
            register(pipeline);
        }
    }
}
