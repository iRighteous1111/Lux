package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import kotlin.math.roundToInt

object JumpShapePopup {
    fun render(
        canvas: GuiCanvas,
        config: LuxConfig,
        anchorX: Float,
        anchorY: Float,
        popupProgress: Double,
        onSelect: (Int) -> Unit
    ) {
        canvas.hits.clear()
        val ctx = canvas.ctx
        val style = canvas.style
        val columns = 3
        val cellW = 108f
        val cellGap = 4f
        val rows = (JumpShape.entries.size + columns - 1) / columns
        val width = columns * cellW + (columns - 1) * cellGap + 8f
        val height = rows * 18f + 8f
        val popupX = anchorX.coerceIn(GuiStyle.SIDEBAR_WIDTH + 10f, GuiStyle.PANEL_WIDTH - width - 8f)
        val slideY = ((1.0 - popupProgress) * 5.0).toFloat()
        val popupY = anchorY.coerceAtMost(GuiStyle.PANEL_HEIGHT - height - 8f) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        ctx.drawRoundedRect(popupX + 2f, popupY + 3f, width, height, 6f, canvas.argb(0x000000, (alpha * 0.45).roundToInt()))
        ctx.drawRoundedRect(popupX, popupY, width, height, 6f, canvas.argb(style.card, (alpha * 0.98).roundToInt()))
        ctx.drawBorder(popupX, popupY, width, height, canvas.argb(style.borderBright, alpha))

        for (shape in JumpShape.entries) {
            val i = shape.ordinal
            val itemX = popupX + 4f + (i % columns) * (cellW + cellGap)
            val itemY = popupY + 4f + (i / columns) * 18f
            val selected = config.jumpShape == i
            val hover = canvas.animator.track(
                "hover:shape:$i",
                if (canvas.isHovered(itemX, itemY, cellW, 17f)) 1.0 else 0.0,
                22.0
            )
            if (selected || hover > 0.02) {
                val bg = if (selected) style.accent else style.border
                val bgAlpha = if (selected) (alpha * 0.22).roundToInt() else (alpha * 0.35 * hover).roundToInt()
                ctx.drawRoundedRect(itemX, itemY, cellW, 17f, 3f, canvas.argb(bg, bgAlpha))
            }
            val textRgb = if (selected) style.accent else ColorUtils.mix(style.text, style.heading, hover)
            ctx.drawText(shape.displayName, itemX + 6f, itemY + 5f, canvas.argb(textRgb, alpha), 0.70f)
            canvas.addHit(itemX, itemY, cellW, 17f) { _, _ -> onSelect(i) }
        }
    }
}
