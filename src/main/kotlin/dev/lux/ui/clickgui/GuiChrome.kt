package dev.lux.ui.clickgui

import dev.lux.Lux
import dev.lux.config.ConfigManager
import dev.lux.ui.clickgui.GuiStyle.Companion.HEADER_HEIGHT
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_HEIGHT
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_WIDTH
import dev.lux.ui.clickgui.GuiStyle.Companion.SIDEBAR_WIDTH
import dev.lux.ui.clickgui.pages.GuiPage
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRect
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import kotlin.math.roundToInt

object GuiChrome {
    private val navPositions = floatArrayOf(58f, 84f, 128f)

    fun render(
        canvas: GuiCanvas,
        activePage: GuiPage,
        searchFocused: Boolean,
        onFocusSearch: () -> Unit,
        onSelectPage: (GuiPage) -> Unit
    ) {
        val ctx = canvas.ctx
        val style = canvas.style

        // Top header bar
        ctx.drawRoundedRect(0f, 0f, PANEL_WIDTH, HEADER_HEIGHT, 6f, canvas.argb(style.header, 248))
        ctx.drawRect(0f, HEADER_HEIGHT - 6f, PANEL_WIDTH, 6f, canvas.argb(style.header, 248))
        ctx.drawRect(0f, HEADER_HEIGHT, PANEL_WIDTH, 1f, canvas.argb(style.border))
        ctx.drawRect(12f, 0f, 24f, 2f, canvas.argb(style.accent))
        ctx.drawText(Lux.MOD_NAME, 12f, 11f, canvas.argb(style.heading), 1.15f)

        // Search input
        val searchX = PANEL_WIDTH - 150f
        val searchY = 7f
        val searchW = 138f
        val searchH = 18f
        val searchHover = canvas.animator.track(
            "hover:search",
            if (searchFocused || canvas.isHovered(searchX, searchY, searchW, searchH)) 1.0 else 0.0,
            22.0
        )
        ctx.drawRoundedRect(searchX, searchY, searchW, searchH, 3f, canvas.argb(style.control))
        ctx.drawBorder(searchX, searchY, searchW, searchH, canvas.argb(ColorUtils.mix(style.border, style.borderBright, searchHover)))
        canvas.drawNavIcon(3, searchX + 5f, searchY + 4f, style.muted)
        val searchText = when {
            searchFocused -> "${canvas.query}|"
            canvas.query.isEmpty() -> "Search..."
            else -> canvas.query
        }
        val searchColor = if (canvas.query.isEmpty() && !searchFocused) style.muted else style.heading
        ctx.drawText(searchText, searchX + 20f, searchY + 5.5f, canvas.argb(searchColor), 0.76f)
        canvas.addHit(searchX, searchY, searchW, searchH) { _, _ -> onFocusSearch() }

        // Sidebar
        ctx.drawRect(0f, HEADER_HEIGHT + 1f, SIDEBAR_WIDTH, PANEL_HEIGHT - HEADER_HEIGHT - 1f, canvas.argb(style.header, 165))
        ctx.drawRect(SIDEBAR_WIDTH, HEADER_HEIGHT + 1f, 1f, PANEL_HEIGHT - HEADER_HEIGHT - 1f, canvas.argb(style.border))

        val indicatorY = canvas.animator.track("sidebarY", navPositions[activePage.ordinal].toDouble(), 24.0).toFloat()
        ctx.drawRoundedRect(8f, indicatorY, SIDEBAR_WIDTH - 16f, 22f, 4f, canvas.argb(ColorUtils.mix(style.card, style.accent, 0.14), 235))
        ctx.drawBorder(8f, indicatorY, SIDEBAR_WIDTH - 16f, 22f, canvas.argb(ColorUtils.mix(style.border, style.accent, 0.45)))

        var lastGroup = ""
        for (entry in GuiPage.entries) {
            val i = entry.ordinal
            val y = navPositions[i]
            if (entry.group != lastGroup) {
                lastGroup = entry.group
                ctx.drawText(entry.group, 12f, y - 10f, canvas.argb(style.muted), 0.64f)
            }
            val selected = activePage == entry
            val hover = canvas.animator.track(
                "hover:nav:$i",
                if (canvas.isHovered(8f, y, SIDEBAR_WIDTH - 16f, 22f)) 1.0 else 0.0,
                22.0
            )
            val fg = if (selected) style.heading else ColorUtils.mix(style.muted, style.text, hover)
            val iconColor = if (selected) style.accent else ColorUtils.mix(style.muted, style.heading, hover * 0.7)
            canvas.drawNavIcon(i, 15f, y + 6f, iconColor)
            ctx.drawText(entry.label, 30f, y + 7.5f, canvas.argb(fg), 0.78f)
            canvas.addHit(8f, y, SIDEBAR_WIDTH - 16f, 22f) { _, _ -> onSelectPage(entry) }
        }

        // Compact footer
        ctx.drawRect(10f, PANEL_HEIGHT - 30f, SIDEBAR_WIDTH - 20f, 1f, canvas.argb(style.border))
        ctx.drawText(Lux.mc.user.name, 12f, PANEL_HEIGHT - 23f, canvas.argb(style.text), 0.76f)
        val statusText = if (ConfigManager.hasError) "Save failed" else "Lux v${Lux.MOD_VERSION}"
        val statusColor = if (ConfigManager.hasError) 0xff7070 else style.muted
        ctx.drawText(statusText, 12f, PANEL_HEIGHT - 12f, canvas.argb(statusColor), 0.66f)
    }

    fun drawPageTitle(canvas: GuiCanvas, title: String, contentX: Float, pageAlpha: Double) {
        val slideOffset = ((1.0 - pageAlpha) * 5.0).roundToInt().toFloat()
        canvas.ctx.drawText(
            title,
            contentX,
            45f + slideOffset,
            canvas.argb(canvas.style.heading, (pageAlpha * 255.0).roundToInt()),
            1.02f
        )
    }
}
