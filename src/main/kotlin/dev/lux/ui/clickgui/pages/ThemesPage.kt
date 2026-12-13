package dev.lux.ui.clickgui.pages

import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.utils.ColorUtils

object ThemesPage {
    private val previewLineWidths = intArrayOf(52, 39, 48)

    fun render(canvas: GuiCanvas) {
        val style = canvas.style
        val profile = canvas.profile
        var count = 0

        for (palette in ThemePalette.entries) {
            if (!canvas.matchesSearch(palette.displayName)) continue
            val x = 149 + 105 * (count % 4)
            val y = 55 + 74 * (count / 4)
            val tone = palette.uiTone
            count++

            val bg = ColorUtils.mix(0x100e18, tone, 0.16)
            canvas.roundedBox(x, y, 100, 68, 8, bg, 235)
            canvas.roundedBox(x, y, 100, 17, 6, tone, 35)
            canvas.roundedBox(x + 1, y + 17, 24, 49, 4, 0, 45)
            canvas.drawText(palette.displayName, x + 8, y + 12, 9, style.heading, bold = true)
            canvas.roundedBox(x + 5, y + 22, 16, 5, 4, tone, 170)
            canvas.drawText("Aa", x + 31, y + 29, 9, style.heading, bold = true)
            canvas.drawText("Bb", x + 49, y + 29, 9, tone, bold = false)

            for (j in 0 until 3) {
                canvas.roundedBox(x + 31, y + 33 + j * 7, previewLineWidths[j], 3, 3, tone, 145 - j * 31)
            }
            canvas.roundedBox(x + 51, y + 57, 17, 5, 4, tone, 175)
            val swatchColors = intArrayOf(tone, 0x68edd9, 0xf35d9a)
            for (j in 0 until 3) {
                canvas.roundedBox(x + 71 + j * 8, y + 57, 5, 5, 5, swatchColors[j], 200)
            }

            canvas.border(x, y, 100, 68, if (palette.ordinal == profile.theme) style.accent else ColorUtils.mix(bg, tone, 0.25))
            if (palette.ordinal == profile.theme) {
                canvas.border(x + 1, y + 1, 98, 66, style.accent)
            }
            canvas.addHit(x, y, 100, 68) { profile.applyTheme(palette.ordinal) }
        }

        if (count == 0) {
            canvas.drawText("No matching themes", 150, 80, 13, style.muted, bold = false)
        }
    }
}
