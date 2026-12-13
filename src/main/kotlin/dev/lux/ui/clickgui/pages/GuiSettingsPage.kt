package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils

object GuiSettingsPage {
    fun render(canvas: GuiCanvas, config: LuxConfig, contentX: Int, contentY: Int, contentW: Int) {
        val style = canvas.style

        canvas.beginSection(contentX, contentY, contentW, 74, "Controls")
        val idx = GuiStyle.MENU_KEYS.indexOf(config.menuKey).coerceAtLeast(0)
        canvas.dropdown("menu_key", "Open Menu Keybind", GuiStyle.MENU_KEY_NAMES[idx]) { _, _ ->
            config.menuKey = GuiStyle.MENU_KEYS[(idx + 1) % GuiStyle.MENU_KEYS.size]
        }

        val btnW = 132
        val btnX = canvas.cursorX + canvas.contentWidth - btnW
        val btnY = canvas.cursorY + 1
        val resetHover = canvas.animator.track("hover:reset_pos", if (canvas.isHovered(btnX, btnY, btnW, 18)) 1.0 else 0.0, 18.0)
        canvas.drawText("Window Position", canvas.cursorX, canvas.cursorY + 13, 10f, style.text)
        canvas.roundedBox(btnX, btnY, btnW, 18, 5, ColorUtils.mix(style.control, style.card, resetHover * 0.5))
        canvas.border(btnX, btnY, btnW, 18, 5, ColorUtils.mix(style.border, style.borderBright, resetHover))
        val labelW = canvas.stringWidth("Reset Position", 9.5f)
        canvas.drawText("Reset Position", btnX + (btnW - labelW) / 2, btnY + 12, 9.5f, ColorUtils.mix(style.text, style.heading, resetHover))
        canvas.addHit(btnX, btnY, btnW, 18) { _, _ ->
            config.panelX = 50
            config.panelY = 50
        }

        canvas.beginSection(contentX, contentY + 82, contentW, 196, "Theme")
        var count = 0
        for (palette in ThemePalette.entries) {
            if (!canvas.matchesSearch(palette.displayName)) continue
            val col = count % 4
            val row = count / 4
            val tileX = canvas.cursorX + col * 100
            val tileY = canvas.cursorY + row * 40
            val tileW = 94
            val tileH = 34
            val tone = palette.uiTone
            val selected = palette.ordinal == config.guiTheme
            val hover = canvas.animator.track(
                "hover:theme:${palette.ordinal}",
                if (canvas.isHovered(tileX, tileY, tileW, tileH)) 1.0 else 0.0,
                18.0
            )
            val active = canvas.animator.track("active:theme:${palette.ordinal}", if (selected) 1.0 else 0.0, 16.0)
            count++

            val tileBg = ColorUtils.mix(style.control, ColorUtils.mix(style.card, tone, 0.12), active * 0.65 + hover * 0.35)
            val tileBorder = ColorUtils.mix(style.border, tone, active * 0.85 + hover * 0.4)
            canvas.roundedBox(tileX, tileY, tileW, tileH, 6, tileBg)
            canvas.border(tileX, tileY, tileW, tileH, 6, tileBorder)
            canvas.roundedBox(tileX + 6, tileY + 6, 22, 4, 3, tone)
            canvas.drawText(
                palette.displayName,
                tileX + 6,
                tileY + 25,
                9.5f,
                ColorUtils.mix(style.text, style.heading, active * 0.8 + hover * 0.5),
                semibold = selected
            )
            canvas.addHit(tileX, tileY, tileW, tileH) { _, _ -> config.guiTheme = palette.ordinal }
        }

        if (count == 0) {
            canvas.drawText("No matching themes", canvas.cursorX, canvas.cursorY + 14, 10f, style.muted)
        }
    }
}
