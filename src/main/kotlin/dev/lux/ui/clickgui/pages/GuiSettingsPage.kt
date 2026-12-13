package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils

object GuiSettingsPage {
    fun render(canvas: GuiCanvas, config: LuxConfig) {
        val style = canvas.style

        canvas.beginCard(148, "KEYBIND", 38)
        val idx = GuiStyle.MENU_KEYS.indexOf(config.menuKey).coerceAtLeast(0)
        canvas.selector("Open Menu", idx, GuiStyle.MENU_KEY_NAMES) { next ->
            config.menuKey = GuiStyle.MENU_KEYS[next]
        }

        canvas.beginCard(363, "POSITION", 38)
        canvas.roundedBox(canvas.cursorX, canvas.cursorY - 4, 194, 22, 6, style.accent, 28)
        canvas.drawText("Reset Position", canvas.cursorX + 57, canvas.cursorY + 11, 12, style.accent, bold = true)
        canvas.addHit(canvas.cursorX, canvas.cursorY - 4, 194, 22) {
            config.panelX = 50
            config.panelY = 50
        }

        canvas.drawText("GUI THEME", 148, 122, 9, style.muted, bold = true)
        var count = 0
        for (palette in ThemePalette.entries) {
            if (!canvas.matchesSearch(palette.displayName)) continue
            val x = 149 + 105 * (count % 4)
            val y = 132 + 54 * (count / 4)
            val tone = palette.uiTone
            val bg = ColorUtils.mix(0x100e18, tone, 0.16)
            val selected = palette.ordinal == config.guiTheme
            count++

            canvas.roundedBox(x, y, 100, 46, 8, bg, 235)
            canvas.roundedBox(x + 6, y + 7, 88, 6, 4, tone, 190)
            canvas.drawText(palette.displayName, x + 8, y + 31, 11, if (selected) tone else style.heading, bold = true)
            canvas.border(x, y, 100, 46, if (selected) style.accent else ColorUtils.mix(bg, tone, 0.25))
            if (selected) canvas.border(x + 1, y + 1, 98, 44, style.accent)
            canvas.addHit(x, y, 100, 46) { config.guiTheme = palette.ordinal }
        }

        if (count == 0) {
            canvas.drawText("No matching themes", 150, 152, 13, style.muted, bold = false)
        }
    }
}
