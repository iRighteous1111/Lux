package dev.lux.ui.clickgui

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

class UiAnimator {
    private val values = HashMap<String, Double>()
    private val targets = HashMap<String, Double>()
    private val speeds = HashMap<String, Double>()
    private var lastNanos = 0L

    fun track(key: String, target: Double, speed: Double = 16.0): Double {
        targets[key] = target
        speeds[key] = speed
        return values.getOrPut(key) { target }
    }

    fun trigger(key: String, from: Double, to: Double, speed: Double = 14.0) {
        values[key] = from
        targets[key] = to
        speeds[key] = speed
    }

    fun step(nowNanos: Long): Boolean {
        val dt = if (lastNanos == 0L) 0.0 else min(0.05, (nowNanos - lastNanos) * 1e-9)
        lastNanos = nowNanos
        if (dt <= 0.0) return hasActiveAnimations()

        var active = false
        for ((key, target) in targets) {
            val current = values[key] ?: target
            val delta = target - current
            if (abs(delta) <= 0.001) {
                values[key] = target
            } else {
                val speed = speeds[key] ?: 16.0
                val next = current + delta * (1.0 - exp(-dt * speed))
                if (abs(target - next) <= 0.001) {
                    values[key] = target
                } else {
                    values[key] = next
                    active = true
                }
            }
        }
        return active
    }

    private fun hasActiveAnimations(): Boolean {
        for ((key, target) in targets) {
            val current = values[key] ?: target
            if (abs(target - current) > 0.001) return true
        }
        return false
    }
}
