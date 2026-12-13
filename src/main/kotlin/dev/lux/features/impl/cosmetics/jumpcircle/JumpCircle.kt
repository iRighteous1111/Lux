package dev.lux.features.impl.cosmetics.jumpcircle

import dev.lux.event.impl.PlayerJumpEvent
import dev.lux.features.Feature

object JumpCircle : Feature("Spawns an expanding ring beneath the player on jump.") {
    override fun init() {
        register<PlayerJumpEvent> {
            val currentPlayer = mc.player ?: return@register
            if (event.entity !== currentPlayer || !profile.ring || currentPlayer.deltaMovement.y <= 0.0) {
                return@register
            }

            val x = currentPlayer.x
            val y = currentPlayer.y + 0.055
            val z = currentPlayer.z
            mc.particleEngine.add(
                JumpHaloParticle(mc, x, y, z, profile.ringColor(), profile, profile.density / 80f, false)
            )
            mc.particleEngine.add(
                JumpHaloParticle(mc, x, y + 0.008, z, 0xffffff, profile, 1f, true)
            )
        }
    }
}
