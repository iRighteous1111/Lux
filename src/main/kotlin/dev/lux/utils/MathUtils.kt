package dev.lux.utils

object MathUtils {
    fun jumpRingRadius(progress: Double, radiusTenths: Int): Double {
        val remaining = 1.0 - progress
        return radiusTenths * 0.1 * (1.0 - 0.8 * remaining * remaining)
    }
}
