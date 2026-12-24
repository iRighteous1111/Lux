package dev.lux.ui.clickgui

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.utils.ColorUtils

data class GuiStyle(
    val accent: Int,
    val surface: Int,
    val header: Int,
    val card: Int,
    val control: Int,
    val border: Int,
    val borderBright: Int,
    val heading: Int,
    val text: Int,
    val muted: Int
) {
    companion object {
        const val PANEL_WIDTH = 560f
        const val PANEL_HEIGHT = 344f
        const val SIDEBAR_WIDTH = 138f
        const val HEADER_HEIGHT = 32f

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
            return GuiStyle(
                accent = accent,
                surface = ColorUtils.mix(0x131418, accent, 0.03),
                header = ColorUtils.mix(0x181a20, accent, 0.04),
                card = ColorUtils.mix(0x191b21, accent, 0.035),
                control = ColorUtils.mix(0x121318, accent, 0.03),
                border = ColorUtils.mix(0x2d303a, accent, 0.08),
                borderBright = ColorUtils.mix(0x4c5162, accent, 0.28),
                heading = 0xf0f2f7,
                text = 0xd2d6e0,
                muted = 0x7c8190
            )
        }
    }
}
