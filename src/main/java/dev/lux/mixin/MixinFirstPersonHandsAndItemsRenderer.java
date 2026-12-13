package dev.lux.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lux.event.EventBus;
import dev.lux.event.impl.SwordTransformEvent;
import dev.lux.features.impl.cosmetics.chams.HeldChams;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class MixinFirstPersonHandsAndItemsRenderer {
    @Inject(
        method = "submitArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
        )
    )
    private void lux$pose(
        PlayerRenderState player,
        FirstPersonHandsAndItemsRenderState state,
        float partial,
        float pitch,
        InteractionHand hand,
        float swing,
        ItemStack stack,
        float height,
        PoseStack pose,
        SubmitNodeCollector collector,
        int light,
        CallbackInfo ci
    ) {
        boolean right = (player.avatarRenderState.mainArm == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        EventBus.post(new SwordTransformEvent(stack, hand, pose, right ? 1 : -1));
    }

    @ModifyArg(
        method = "submitArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
        ),
        index = 1
    )
    private SubmitNodeCollector lux$items(SubmitNodeCollector normal) {
        return HeldChams.collect(normal);
    }
}
