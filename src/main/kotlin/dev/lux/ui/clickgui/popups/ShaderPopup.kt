package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.utils.ColorUtils
import kotlin.math.roundToInt

object ShaderPopup {
    fun render(
        canvas: GuiCanvas,
        config: LuxConfig,
        anchorX: Int,
        anchorY: Int,
        popupProgress: Double,
        onSelect: (Int) -> Unit
    ) {
        canvas.hits.clear()
        val style = canvas.style
        val rows = (ChamsShader.entries.size + 1) / 2
        val width = 264
        val height = rows * 21 + 8
        val popupX = anchorX.coerceIn(156, GuiStyle.PANEL_WIDTH - width - 10)
        val slideY = ((1.0 - popupProgress) * 6.0).roundToInt()
        val popupY = anchorY.coerceAtMost(GuiStyle.PANEL_HEIGHT - height - 10) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        canvas.roundedBox(popupX + 2, popupY + 4, width, height, 7, 0x000000, (alpha * 0.45).roundToInt())
        canvas.roundedBox(popupX, popupY, width, height, 7, style.card, (alpha * 0.98).roundToInt())
        canvas.border(popupX, popupY, width, height, 7, style.borderBright, alpha)

        for (shader in ChamsShader.entries) {
            val i = shader.ordinal
            val col = i % 2
            val row = i / 2
            val itemX = popupX + 4 + col * 130
            val itemY = popupY + 4 + row * 21
            val selected = config.chamsShader == i
            val hover = canvas.animator.track(
                "hover:shader:$i",
                if (canvas.isHovered(itemX, itemY, 126, 20)) 1.0 else 0.0,
                20.0
            )
            if (selected || hover > 0.02) {
                val bg = if (selected) style.accent else style.border
                val bgAlpha = if (selected) (alpha * 0.22).roundToInt() else (alpha * 0.35 * hover).roundToInt()
                canvas.roundedBox(itemX, itemY, 126, 20, 5, bg, bgAlpha)
            }
            val textColor = when {
                selected -> style.accent
                else -> ColorUtils.mix(style.text, style.heading, hover)
            }
            canvas.drawText(shader.displayName, itemX + 8, itemY + 13, 9.5f, textColor, semibold = selected, alpha = alpha)
            canvas.addHit(itemX, itemY, 126, 20) { _, _ -> onSelect(i) }
        }
    }
}
