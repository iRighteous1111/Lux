package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRect
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText

object GuiSettingsPage {
    fun render(canvas: GuiCanvas, config: LuxConfig, contentX: Float, contentY: Float, contentW: Float) {
        val ctx = canvas.ctx
        val style = canvas.style

        canvas.beginSection(contentX, contentY, contentW, 92f, "Controls")
        val idx = GuiStyle.MENU_KEYS.indexOf(config.menuKey).coerceAtLeast(0)
        canvas.dropdown("menu_key", "Open Menu Keybind", GuiStyle.MENU_KEY_NAMES[idx]) { _, _ ->
            config.menuKey = GuiStyle.MENU_KEYS[(idx + 1) % GuiStyle.MENU_KEYS.size]
        }

        canvas.slider("gui_scale", "Menu Scale", "${config.guiScale}%", config.guiScale, 75, 150) {
            config.guiScale = it
        }

        val btnW = 128f
        val btnX = canvas.cursorX + canvas.contentWidth - btnW
        val btnY = canvas.cursorY + 2f
        val hover = canvas.animator.track("hover:reset_pos", if (canvas.isHovered(btnX, btnY, btnW, 17f)) 1.0 else 0.0, 22.0)
        ctx.drawText("Window Position", canvas.cursorX, canvas.cursorY + 6.5f, canvas.argb(style.text), 0.80f)
        ctx.drawRoundedRect(btnX, btnY, btnW, 17f, 3f, canvas.argb(ColorUtils.mix(style.control, style.card, hover * 0.5)))
        ctx.drawBorder(btnX, btnY, btnW, 17f, canvas.argb(ColorUtils.mix(style.border, style.borderBright, hover)))
        val labelW = Render2D.textWidth("Reset Position", 0.76f)
        ctx.drawText("Reset Position", btnX + (btnW - labelW) * 0.5f, btnY + 5f, canvas.argb(ColorUtils.mix(style.text, style.heading, hover)), 0.76f)
        canvas.addHit(btnX, btnY, btnW, 17f) { _, _ ->
            config.panelX = 50
            config.panelY = 50
        }

        canvas.beginSection(contentX, contentY + 98f, contentW, 172f, "Theme")
        var count = 0
        for (palette in ThemePalette.entries) {
            if (!canvas.matchesSearch(palette.displayName)) continue
            val tileX = canvas.cursorX + (count % 4) * 95f
            val tileY = canvas.cursorY + (count / 4) * 36f
            val tileW = 89f
            val tileH = 30f
            val tone = palette.uiTone
            val selected = palette.ordinal == config.guiTheme
            val tileHover = canvas.animator.track(
                "hover:theme:${palette.ordinal}",
                if (canvas.isHovered(tileX, tileY, tileW, tileH)) 1.0 else 0.0,
                22.0
            )
            val active = canvas.animator.track("active:theme:${palette.ordinal}", if (selected) 1.0 else 0.0, 18.0)
            count++

            val tileBg = ColorUtils.mix(style.control, ColorUtils.mix(style.card, tone, 0.12), active * 0.65 + tileHover * 0.35)
            val tileBorder = ColorUtils.mix(style.border, tone, active * 0.85 + tileHover * 0.4)
            ctx.drawRoundedRect(tileX, tileY, tileW, tileH, 4f, canvas.argb(tileBg))
            ctx.drawBorder(tileX, tileY, tileW, tileH, canvas.argb(tileBorder))
            ctx.drawRect(tileX + 6f, tileY + 5f, 20f, 3f, canvas.argb(tone))
            ctx.drawText(
                palette.displayName,
                tileX + 6f,
                tileY + 15f,
                canvas.argb(ColorUtils.mix(style.text, style.heading, active * 0.8 + tileHover * 0.5)),
                0.74f
            )
            canvas.addHit(tileX, tileY, tileW, tileH) { _, _ -> config.guiTheme = palette.ordinal }
        }

        if (count == 0) {
            ctx.drawText("No matching themes", canvas.cursorX, canvas.cursorY + 6f, canvas.argb(style.muted), 0.78f)
        }
    }
}
