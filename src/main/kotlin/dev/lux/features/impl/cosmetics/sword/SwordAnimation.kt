package dev.lux.features.impl.cosmetics.sword

import com.mojang.math.Axis
import dev.lux.event.impl.ClientTickEvent
import dev.lux.event.impl.SwordTransformEvent
import dev.lux.features.Feature
import net.minecraft.tags.ItemTags
import net.minecraft.world.InteractionHand

object SwordAnimation : Feature("Applies custom first-person sword swing poses.") {
    private var owner: Any? = null
    private var useDown = false
    private val edge = SwingEdge()
    private val mainHand = SwingTimeline()
    private val offHand = SwingTimeline()

    private fun timeline(hand: InteractionHand): SwingTimeline =
        if (hand == InteractionHand.MAIN_HAND) mainHand else offHand

    override fun init() {
        register<ClientTickEvent> {
            val currentPlayer = mc.player
            if (owner !== currentPlayer) {
                owner = currentPlayer
                mainHand.clear()
                offHand.clear()
                edge.update(false, 0f)
                useDown = false
            }
            if (currentPlayer == null || mc.isPaused) return@register

            val swing = edge.update(currentPlayer.isSwinging, currentPlayer.getSwingAnimation(1f))
            val use = mc.options.keyUse.isDown
            val pressed = use && !useDown
            useDown = use

            if (!profile.sword || profile.still) {
                mainHand.clear()
                offHand.clear()
                return@register
            }
            if (mc.gui.screen() != null) return@register

            val action = currentPlayer.currentSwing
            var hand: InteractionHand? = null
            if (profile.trigger != 1 && swing && action != null && currentPlayer.getItemInHand(action.hand()).`is`(ItemTags.SWORDS)) {
                hand = action.hand()
            }
            if (hand == null && profile.trigger != 0 && pressed) {
                if (currentPlayer.mainHandItem.`is`(ItemTags.SWORDS)) hand = InteractionHand.MAIN_HAND
                else if (currentPlayer.offhandItem.`is`(ItemTags.SWORDS)) hand = InteractionHand.OFF_HAND
            }
            if (hand != null) {
                timeline(hand).trigger(System.nanoTime(), profile)
            }
        }

        register<SwordTransformEvent> {
            if (!profile.sword || !event.stack.`is`(ItemTags.SWORDS)) return@register
            val frame = timeline(event.hand).sample(System.nanoTime(), profile)
            val amount = frame.amount
            val sign = event.armSign
            val pose = event.pose

            // Restore the camera-relative pose saved by submitArmWithItem before vanilla swing.
            pose.popPose()
            pose.pushPose()
            val travel = when (profile.motion) {
                0 -> 0.12f
                1 -> -0.13f
                else -> -0.04f
            }
            pose.translate(
                sign * (0.55f - (travel + profile.offset * 0.01f) * amount),
                -0.01f - 0.082f * amount,
                -0.74f - 0.06f * amount
            )

            // Roll about the long axis after aligning the handheld model's 45 + 25 degree diagonal.
            val scale = profile.bladeSize / 100f
            pose.scale(scale, scale, scale)
            pose.rotateDegrees(Axis.ZP, sign * (70f + frame.turn))
            pose.rotateDegrees(Axis.XP, frame.roll)
            pose.rotateDegrees(Axis.ZP, -sign * 70f)
            pose.rotateDegrees(Axis.YP, sign * 90f)
            pose.translate(-sign * 1.13f / 16f, -0.2f, -1.13f / 16f)
        }
    }
}
