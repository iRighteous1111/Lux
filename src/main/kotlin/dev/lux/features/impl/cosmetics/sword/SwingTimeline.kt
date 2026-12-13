package dev.lux.features.impl.cosmetics.sword

import dev.lux.config.Profile
import dev.lux.utils.MathUtils
import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.math.sin

data class SwordPose(val amount: Float, val turn: Float, val roll: Float)

// One independent timeline per hand. Times are monotonic nanoseconds.
class SwingTimeline {
    private var start = 0L
    private var duration = 0L
    private var end = 0L
    private var previousEnd = 0L
    private var style = 0
    private var repeat = false

    fun clear() {
        duration = 0L
        repeat = false
    }

    private fun advance(nowNanos: Long) {
        if (duration == 0L || nowNanos < end) return
        if (repeat) {
            repeat = false
            start = end
            end += duration
        }
        if (nowNanos >= end) clear()
    }

    fun trigger(nowNanos: Long, profile: Profile) {
        if (!profile.sword || profile.still) {
            clear()
            return
        }
        advance(nowNanos)
        if (duration == 0L || style != profile.motion) {
            style = profile.motion
            duration = (1_100_000_000.0 * 100.0 / profile.speed).roundToLong()
            start = nowNanos
            previousEnd = nowNanos
            end = nowNanos + duration
            repeat = false
        } else if (style == 1) {
            // Finish the rotation before continuing. Multiple clicks coalesce.
            repeat = true
        } else {
            if (end - nowNanos < FALL * duration) {
                // Carry the outgoing curve through the new rise, including its velocity.
                previousEnd = end
                start = nowNanos
            }
            end = nowNanos + duration
        }
    }

    fun sample(nowNanos: Long, profile: Profile): SwordPose {
        if (!profile.sword || profile.still || style != profile.motion) clear()
        advance(nowNanos)
        if (duration == 0L) return REST
        val phase = (nowNanos - start) / duration.toDouble()
        if (style == 1) {
            val rotation = MathUtils.smoothSpin(phase)
            return SwordPose(
                poseEnvelope(phase).toFloat(),
                (sin(rotation * PI * 2.0) * profile.angle * 0.65).toFloat(),
                (360.0 * rotation).toFloat()
            )
        }
        val tail = MathUtils.quinticEase((previousEnd - nowNanos) / (FALL * duration))
        val rise = MathUtils.quinticEase(phase / RISE)
        val amount = ((tail + (1.0 - tail) * rise) * MathUtils.quinticEase((end - nowNanos) / (FALL * duration))).toFloat()
        return SwordPose(
            amount,
            (if (style == 2) -1 else 1) * (profile.angle + 6) * amount,
            (if (style == 2) 38 else 81) * amount
        )
    }

    companion object {
        private const val RISE = 0.32
        private const val FALL = 0.36
        val REST = SwordPose(0f, 0f, 0f)

        fun poseEnvelope(phase: Double): Double =
            MathUtils.quinticEase(phase / RISE) * MathUtils.quinticEase((1.0 - phase) / FALL)
    }
}
