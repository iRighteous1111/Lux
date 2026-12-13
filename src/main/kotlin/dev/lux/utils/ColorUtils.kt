package dev.lux.utils

import java.util.Locale

object ColorUtils {
    fun mix(a: Int, b: Int, t: Double): Int {
        var value = 0
        for (shift in 0 until 24 step 8) {
            val ca = (a ushr shift) and 0xff
            val cb = (b ushr shift) and 0xff
            value = value or ((ca * (1.0 - t) + cb * t).toInt() shl shift)
        }
        return value
    }

    fun withAlpha(rgb: Int, alpha: Int): Int = (rgb and 0xffffff) or ((alpha and 0xff) shl 24)

    fun redFloat(rgb: Int): Float = ((rgb ushr 16) and 0xff) / 255f

    fun greenFloat(rgb: Int): Float = ((rgb ushr 8) and 0xff) / 255f

    fun blueFloat(rgb: Int): Float = (rgb and 0xff) / 255f

    fun toHex(rgb: Int): String = String.format(Locale.ROOT, "#%06X", rgb and 0xffffff)
}
