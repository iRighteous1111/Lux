package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsCustomRegistry
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRect
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ShaderPopup {
    private const val MAX_VISIBLE_CUSTOM = 5

    fun maxScroll(): Int = max(0, ChamsCustomRegistry.entries.size - MAX_VISIBLE_CUSTOM)

    fun render(
        canvas: GuiCanvas,
        config: LuxConfig,
        anchorX: Float,
        anchorY: Float,
        popupProgress: Double,
        scrollOffset: Int,
        onSelectBuiltIn: (Int) -> Unit,
        onSelectCustom: (String) -> Unit,
        onOpenFolder: () -> Unit,
        onReload: () -> Unit
    ) {
        canvas.hits.clear()
        val ctx = canvas.ctx
        val style = canvas.style
        val builtInRows = (ChamsShader.entries.size + 1) / 2
        val customEntries = ChamsCustomRegistry.entries
        val visibleCustomCount = if (customEntries.isEmpty()) 1 else min(customEntries.size, MAX_VISIBLE_CUSTOM)
        val hasError = ChamsCustomRegistry.lastError != null

        val width = 252f
        val topBarH = 22f
        val builtInH = builtInRows * 18f
        val customHeaderH = 16f
        val customH = visibleCustomCount * 17f
        val errorH = if (hasError) 13f else 0f
        val height = 4f + topBarH + 4f + builtInH + 4f + customHeaderH + customH + errorH + 4f

        val popupX = anchorX.coerceIn(GuiStyle.SIDEBAR_WIDTH + 10f, GuiStyle.PANEL_WIDTH - width - 8f)
        val slideY = ((1.0 - popupProgress) * 5.0).toFloat()
        val popupY = anchorY.coerceAtMost(GuiStyle.PANEL_HEIGHT - height - 8f) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        ctx.drawRoundedRect(popupX + 2f, popupY + 3f, width, height, 6f, canvas.argb(0x000000, (alpha * 0.45).roundToInt()))
        ctx.drawRoundedRect(popupX, popupY, width, height, 6f, canvas.argb(style.card, (alpha * 0.98).roundToInt()))
        ctx.drawBorder(popupX, popupY, width, height, canvas.argb(style.borderBright, alpha))

        val btnY = popupY + 4f
        val btnH = 18f
        val folderW = 120f
        val reloadW = width - 12f - folderW
        drawActionButton(canvas, "shader_open_folder", "Open Folder", popupX + 4f, btnY, folderW, btnH, alpha, onOpenFolder)
        drawActionButton(canvas, "shader_reload", "Reload", popupX + 8f + folderW, btnY, reloadW, btnH, alpha, onReload)

        var y = btnY + topBarH
        ctx.drawRect(popupX + 6f, y - 2f, width - 12f, 1f, canvas.argb(style.border, (alpha * 0.85).roundToInt()))
        y += 2f

        for (shader in ChamsShader.entries) {
            val i = shader.ordinal
            val itemX = popupX + 4f + (i % 2) * 124f
            val itemY = y + (i / 2) * 18f
            val selected = config.chamsCustomSource.isEmpty() && config.chamsShader == i
            val hover = canvas.animator.track(
                "hover:shader:$i",
                if (canvas.isHovered(itemX, itemY, 120f, 17f)) 1.0 else 0.0,
                22.0
            )
            if (selected || hover > 0.02) {
                val bg = if (selected) style.accent else style.border
                val bgAlpha = if (selected) (alpha * 0.22).roundToInt() else (alpha * 0.35 * hover).roundToInt()
                ctx.drawRoundedRect(itemX, itemY, 120f, 17f, 3f, canvas.argb(bg, bgAlpha))
            }
            val textRgb = if (selected) style.accent else ColorUtils.mix(style.text, style.heading, hover)
            ctx.drawText(shader.displayName, itemX + 6f, itemY + 5f, canvas.argb(textRgb, alpha), 0.72f)
            canvas.addHit(itemX, itemY, 120f, 17f) { _, _ -> onSelectBuiltIn(i) }
        }

        y += builtInH + 3f
        ctx.drawRect(popupX + 6f, y, width - 12f, 1f, canvas.argb(style.border, (alpha * 0.85).roundToInt()))
        y += 4f

        val maxS = maxScroll()
        val clampedScroll = scrollOffset.coerceIn(0, maxS)
        val scrollHint = when {
            maxS == 0 -> ""
            clampedScroll == 0 -> "↓"
            clampedScroll == maxS -> "↑"
            else -> "↑↓"
        }
        ctx.drawText("Custom (config/lux/)", popupX + 6f, y + 1f, canvas.argb(style.muted, alpha), 0.66f)
        if (scrollHint.isNotEmpty()) {
            ctx.drawText(scrollHint, popupX + width - 18f, y + 1f, canvas.argb(style.muted, alpha), 0.66f)
        }
        y += customHeaderH - 3f

        if (customEntries.isEmpty()) {
            ctx.drawText("Drop .glsl / .png / .jpg / .gif", popupX + 8f, y + 4f, canvas.argb(style.muted, (alpha * 0.8).roundToInt()), 0.68f)
            y += 17f
        } else {
            val end = min(customEntries.size, clampedScroll + MAX_VISIBLE_CUSTOM)
            for (idx in clampedScroll until end) {
                val entry = customEntries[idx]
                val rowY = y + (idx - clampedScroll) * 17f
                val selected = config.chamsCustomSource == entry.id
                val hover = canvas.animator.track(
                    "hover:custom:${entry.id}",
                    if (canvas.isHovered(popupX + 4f, rowY, width - 8f, 16f)) 1.0 else 0.0,
                    22.0
                )
                if (selected || hover > 0.02) {
                    val bg = if (selected) style.accent else style.border
                    val bgAlpha = if (selected) (alpha * 0.22).roundToInt() else (alpha * 0.35 * hover).roundToInt()
                    ctx.drawRoundedRect(popupX + 4f, rowY, width - 8f, 16f, 3f, canvas.argb(bg, bgAlpha))
                }
                val badgeColor = when (entry.kind) {
                    ChamsCustomRegistry.CustomKind.GLSL -> style.accent
                    ChamsCustomRegistry.CustomKind.GIF -> 0xf2a65a
                    ChamsCustomRegistry.CustomKind.IMAGE -> 0x70c1ff
                }
                ctx.drawText("[${entry.kind.badge}]", popupX + 8f, rowY + 4.5f, canvas.argb(badgeColor, alpha), 0.66f)
                val name = if (entry.displayName.length > 24) entry.displayName.take(23) + "…" else entry.displayName
                val textRgb = if (selected) style.accent else ColorUtils.mix(style.text, style.heading, hover)
                ctx.drawText(name, popupX + 40f, rowY + 4.5f, canvas.argb(textRgb, alpha), 0.70f)
                canvas.addHit(popupX + 4f, rowY, width - 8f, 16f) { _, _ -> onSelectCustom(entry.id) }
            }
            y += visibleCustomCount * 17f
        }

        val err = ChamsCustomRegistry.lastError
        if (err != null) {
            val shortErr = if (err.length > 36) err.take(35) + "…" else err
            ctx.drawText(shortErr, popupX + 6f, y + 2f, canvas.argb(0xff6b6b, alpha), 0.64f)
        }
    }

    private fun drawActionButton(
        canvas: GuiCanvas,
        id: String,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        alpha: Int,
        action: () -> Unit
    ) {
        val ctx = canvas.ctx
        val style = canvas.style
        val hover = canvas.animator.track("hover:btn:$id", if (canvas.isHovered(x, y, w, h)) 1.0 else 0.0, 22.0)
        ctx.drawRoundedRect(x, y, w, h, 3f, canvas.argb(ColorUtils.mix(style.control, style.border, hover * 0.65), alpha))
        ctx.drawBorder(x, y, w, h, canvas.argb(ColorUtils.mix(style.border, style.borderBright, hover), alpha))
        val textX = x + (w - Render2D.textWidth(label, 0.70f)) * 0.5f
        ctx.drawText(label, textX, y + 5.5f, canvas.argb(ColorUtils.mix(style.text, style.heading, hover), alpha), 0.70f)
        canvas.addHit(x, y, w, h) { _, _ -> action() }
    }
}
