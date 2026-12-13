package dev.lux.event.impl

import com.mojang.blaze3d.vertex.PoseStack
import dev.lux.event.Event
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack

class SwordTransformEvent(
    val stack: ItemStack,
    val hand: InteractionHand,
    val pose: PoseStack,
    val armSign: Int
) : Event()
