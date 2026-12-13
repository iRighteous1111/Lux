package dev.lux.utils

object MathUtils {
    // Quintic easing has zero velocity and acceleration at both endpoints.
    fun quinticEase(x: Double): Double {
        val t = x.coerceIn(0.0, 1.0)
        return t * t * t * (10.0 + t * (-15.0 + 6.0 * t))
    }

    // Integral of a smoothstep velocity ramp, with a constant-speed middle.
    fun smoothSpin(phase: Double): Double {
        val ramp = 0.26
        if (phase <= 0.0) return 0.0
        if (phase >= 1.0) return 1.0
        if (phase > 0.5) return 1.0 - smoothSpin(1.0 - phase)
        if (phase >= ramp) return (phase - ramp * 0.5) / (1.0 - ramp)
        val x = phase / ramp
        return ramp * x * x * x * (1.0 - 0.5 * x) / (1.0 - ramp)
    }

    fun jumpRingRadius(progress: Double, radiusTenths: Int): Double {
        val remaining = 1.0 - progress
        return radiusTenths * 0.1 * (1.0 - 0.8 * remaining * remaining)
    }
}
