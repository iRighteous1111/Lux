package dev.lux.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lux.features.impl.cosmetics.chams.HeldChams;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
public abstract class MixinSubmitNodeCollection {
    // Catch mods that invoke submitItem directly instead of going through ItemStackRenderState.submit.
    @Inject(method = "submitItem", at = @At("HEAD"), cancellable = true)
    private void lux$redirectItem(
        PoseStack poseStack,
        ItemDisplayContext displayContext,
        int light,
        int overlay,
        int outlineColor,
        int[] tintLayers,
        ItemQuads itemQuads,
        ItemStackRenderState.FoilType foilType,
        CallbackInfo ci
    ) {
        if (HeldChams.redirectDirectItem((SubmitNodeCollection) (Object) this, poseStack, displayContext, light, overlay, outlineColor, tintLayers, itemQuads, foilType)) {
            ci.cancel();
        }
    }
}
