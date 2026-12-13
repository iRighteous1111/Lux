package dev.lux.ui.clickgui

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.utils.ColorUtils

data class GuiStyle(
    val accent: Int,
    val base: Int,
    val field: Int,
    val muted: Int,
    val heading: Int
) {
    companion object {
        const val PANEL_WIDTH = 586
        const val PANEL_HEIGHT = 358
        const val CORNER_RADIUS = 12.0
        const val FONT_NAME = "Segoe UI"

        val MENU_KEYS = intArrayOf(
            InputConstants.KEY_RSHIFT,
            InputConstants.KEY_INSERT,
            InputConstants.KEY_F6,
            InputConstants.KEY_F7,
            InputConstants.KEY_F8
        )
        val MENU_KEY_NAMES = listOf("Right Shift", "Insert", "F6", "F7", "F8")

        fun fromConfig(config: LuxConfig): GuiStyle {
            val accent = ThemePalette.byIndex(config.guiTheme).uiTone
            val base = ColorUtils.mix(0x0b0913, accent, 0.065)
            val field = ColorUtils.mix(base, accent, 0.09)
            val muted = ColorUtils.mix(base, accent, 0.68)
            return GuiStyle(
                accent = accent,
                base = base,
                field = field,
                muted = muted,
                heading = 0xf5f2fb
            )
        }
    }
}
