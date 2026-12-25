package dev.lux.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.lux.features.impl.cosmetics.chams.HeldChams;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class MixinGameRenderer {
    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void lux$beginHandPass(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci) {
        HeldChams.beginHandPass();
    }

    @Inject(
        method = "renderItemInHand",
        at = @At(
            value = "INVOKE",
            target = "Lorg/joml/Matrix4fStack;popMatrix()Lorg/joml/Matrix4fStack;"
        )
    )
    private void lux$draw(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci) {
        HeldChams.draw((GameRenderer) (Object) this, camera, depth);
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void lux$endHandPass(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci) {
        HeldChams.endHandPass((GameRenderer) (Object) this, camera, depth);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void lux$close(CallbackInfo ci) {
        HeldChams.close();
    }
}
