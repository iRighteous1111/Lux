package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import kotlin.math.roundToInt

object ShaderPopup {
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
        val rows = (ChamsShader.entries.size + 1) / 2
        val width = 248f
        val height = rows * 19f + 8f
        val popupX = anchorX.coerceIn(GuiStyle.SIDEBAR_WIDTH + 10f, GuiStyle.PANEL_WIDTH - width - 8f)
        val slideY = ((1.0 - popupProgress) * 5.0).toFloat()
        val popupY = anchorY.coerceAtMost(GuiStyle.PANEL_HEIGHT - height - 8f) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        ctx.drawRoundedRect(popupX + 2f, popupY + 3f, width, height, 6f, canvas.argb(0x000000, (alpha * 0.45).roundToInt()))
        ctx.drawRoundedRect(popupX, popupY, width, height, 6f, canvas.argb(style.card, (alpha * 0.98).roundToInt()))
        ctx.drawBorder(popupX, popupY, width, height, canvas.argb(style.borderBright, alpha))

        for (shader in ChamsShader.entries) {
            val i = shader.ordinal
            val itemX = popupX + 4f + (i % 2) * 122f
            val itemY = popupY + 4f + (i / 2) * 19f
            val selected = config.chamsShader == i
            val hover = canvas.animator.track(
                "hover:shader:$i",
                if (canvas.isHovered(itemX, itemY, 118f, 18f)) 1.0 else 0.0,
                22.0
            )
            if (selected || hover > 0.02) {
                val bg = if (selected) style.accent else style.border
                val bgAlpha = if (selected) (alpha * 0.22).roundToInt() else (alpha * 0.35 * hover).roundToInt()
                ctx.drawRoundedRect(itemX, itemY, 118f, 18f, 3f, canvas.argb(bg, bgAlpha))
            }
            val textRgb = if (selected) style.accent else ColorUtils.mix(style.text, style.heading, hover)
            ctx.drawText(shader.displayName, itemX + 6f, itemY + 5.5f, canvas.argb(textRgb, alpha), 0.74f)
            canvas.addHit(itemX, itemY, 118f, 18f) { _, _ -> onSelect(i) }
        }
    }
}
