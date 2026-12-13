package dev.lux.ui.clickgui

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.utils.ColorUtils
import java.awt.GraphicsEnvironment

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
        const val PANEL_WIDTH = 600
        const val PANEL_HEIGHT = 364
        const val CORNER_RADIUS = 10.0

        val MENU_KEYS = intArrayOf(
            InputConstants.KEY_RSHIFT,
            InputConstants.KEY_INSERT,
            InputConstants.KEY_F6,
            InputConstants.KEY_F7,
            InputConstants.KEY_F8
        )
        val MENU_KEY_NAMES = listOf("Right Shift", "Insert", "F6", "F7", "F8")

        private val availableFonts: Set<String> by lazy {
            runCatching {
                GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
            }.getOrDefault(emptySet())
        }

        val UI_FONT: String by lazy {
            pickFont(listOf("Inter", "Segoe UI Variable Text", "Segoe UI"), "SansSerif")
        }

        val UI_SEMIBOLD_FONT: String by lazy {
            pickFont(listOf("Inter Medium", "Segoe UI Variable Text Semibold", "Segoe UI Semibold"), UI_FONT)
        }

        val MONO_FONT: String by lazy {
            pickFont(listOf("JetBrains Mono", "Cascadia Mono", "Consolas"), "Monospaced")
        }

        private fun pickFont(candidates: List<String>, fallback: String): String =
            candidates.firstOrNull { it in availableFonts } ?: fallback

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
