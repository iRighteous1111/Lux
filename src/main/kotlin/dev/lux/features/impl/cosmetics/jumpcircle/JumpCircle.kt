package dev.lux.features.impl.cosmetics.jumpcircle

import dev.lux.event.impl.ClientTickEvent
import dev.lux.event.impl.PlayerJumpEvent
import dev.lux.event.impl.WorldRenderEvent
import dev.lux.features.Feature

object JumpCircle : Feature("Spawns an expanding vector SDF ring beneath the player on jump.") {
    data class ActiveRing(
        val x: Double,
        val y: Double,
        val z: Double,
        val startNanos: Long,
        val durationNanos: Long,
        val radiusTenths: Int,
        val color: Int,
        val glow: Float,
        val shape: JumpShape
    )

    private val activeRings = ArrayList<ActiveRing>()
    private var lastRandomShape: JumpShape? = null

    override fun init() {
        register<PlayerJumpEvent> {
            val currentPlayer = mc.player ?: return@register
            if (event.entity !== currentPlayer || !config.jumpCircle || currentPlayer.deltaMovement.y <= 0.0) {
                return@register
            }

            val resolvedShape = JumpShape.resolve(config.jumpShape, lastRandomShape)
            if (JumpShape.byIndex(config.jumpShape) == JumpShape.RANDOM) {
                lastRandomShape = resolvedShape
            }

            activeRings.add(
                ActiveRing(
                    x = currentPlayer.x,
                    y = currentPlayer.y + 0.03,
                    z = currentPlayer.z,
                    startNanos = System.nanoTime(),
                    durationNanos = config.jumpDurationTicks * 50_000_000L,
                    radiusTenths = config.jumpRadius,
                    color = config.effectiveJumpColor(),
                    glow = config.jumpGlow / 100f,
                    shape = resolvedShape
                )
            )
        }

        register<ClientTickEvent> {
            if (mc.level == null || !config.jumpCircle) {
                activeRings.clear()
            }
        }

        register<WorldRenderEvent> {
            if (!config.jumpCircle || activeRings.isEmpty()) return@register
            val now = System.nanoTime()
            activeRings.removeIf { now - it.startNanos >= it.durationNanos }
            JumpCircleRenderer.render(event.camera, event.collector, activeRings, now)
        }
    }
}
