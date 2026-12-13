package dev.lux.config

class Profile {
    @JvmField var ring = true
    @JvmField var sword = true
    @JvmField var still = false
    @JvmField var animateShader = true
    @JvmField var corners = 12
    @JvmField var backdrop = 1
    @JvmField var backdropOpacity = 10
    @JvmField var rate = 75
    @JvmField var face = 0
    @JvmField var size = 16
    @JvmField var animate = true
    @JvmField var bold = true
    @JvmField var shadow = true
    @JvmField var theme = 0
    @JvmField var color = 0
    @JvmField var trigger = 0
    @JvmField var scale = 100
    @JvmField var x = 50
    @JvmField var y = 50
    @JvmField var radius = 7
    @JvmField var ticks = 19
    @JvmField var density = 64
    @JvmField var angle = 80
    @JvmField var offset = 25
    @JvmField var speed = 100

    @JvmField var chams = true
    @JvmField var outline = true
    @JvmField var shader = 2
    @JvmField var tint = 0x22eed2
    @JvmField var opacity = 30
    @JvmField var alpha = 78
    @JvmField var shape = 0
    @JvmField var motion = 0
    @JvmField var bladeSize = 100

    fun applyTheme(themeIndex: Int) {
        val palette = ThemePalette.byIndex(themeIndex)
        theme = palette.ordinal
        shader = palette.defaultShader
        tint = palette.itemTint
        shape = palette.defaultForm
        motion = palette.defaultForm
        color = ThemePalette.ringPresets.size
        bladeSize = when (motion) {
            1 -> 72
            2 -> 88
            else -> 100
        }
        speed = when (motion) {
            1 -> 135
            2 -> 115
            else -> 100
        }
        angle = 80
        offset = 25
        opacity = when (motion) {
            2 -> 48
            1 -> 18
            else -> 30
        }
        alpha = if (motion == 1) 65 else 82
        backdrop = when (motion) {
            1 -> 1
            2 -> 2
            else -> 3
        }
    }

    fun ringColor(): Int = if (color == ThemePalette.ringPresets.size) tint else ThemePalette.ringPresets[color]

    fun isValid(): Boolean =
        theme in 0 until ThemePalette.entries.size
            && corners in 0..32
            && backdrop in 0..3
            && shader in 0..4
            && tint in 0..0xffffff
            && alpha in 0..100
            && shape in 0..2
            && motion in 0..2
            && bladeSize in 50..125
            && backdropOpacity in 0..100
            && opacity in 0..100
            && rate in 25..200
            && face in 0..2
            && size in 12..19
            && color in 0..ThemePalette.ringPresets.size
            && trigger in 0..2
            && scale in 75..200
            && x in 0..100
            && y in 0..100
            && radius in 5..35
            && ticks in 8..40
            && density in 16..80
            && angle in 30..120
            && offset in 0..50
            && speed in 50..200
}
