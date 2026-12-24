package dev.lux.mixin;

import dev.lux.features.impl.cosmetics.chams.HeldChams;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemStackRenderState.class)
public abstract class MixinItemStackRenderState {
    // Intercept at submit so custom hand-animation mods that bypass submitArmWithItem still get chams.
    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, index = 2)
    private SubmitNodeCollector lux$redirectCollector(SubmitNodeCollector collector) {
        return HeldChams.collect(collector);
    }
}
