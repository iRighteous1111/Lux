package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle

object ShaderPopup {
    fun render(canvas: GuiCanvas, config: LuxConfig, shaderTop: Int, onSelect: (Int) -> Unit) {
        canvas.hits.clear()
        val style = canvas.style
        val rows = (ChamsShader.entries.size + 1) / 2
        val width = 296
        val height = rows * 23 + 8
        val popupX = 197
        val popupY = shaderTop.coerceAtMost(GuiStyle.PANEL_HEIGHT - height - 8)

        canvas.roundedBox(popupX, popupY, width, height, 9, style.base, 255)
        canvas.border(popupX, popupY, width, height, style.muted)

        for (shader in ChamsShader.entries) {
            val i = shader.ordinal
            val col = i % 2
            val row = i / 2
            val itemX = popupX + 4 + col * 146
            val itemY = popupY + 4 + row * 23
            val selected = config.chamsShader == i
            if (selected) canvas.roundedBox(itemX, itemY, 142, 22, 6, style.accent, 48)
            canvas.drawText(
                shader.displayName,
                itemX + 7,
                itemY + 15,
                11,
                if (selected) style.accent else style.heading,
                bold = selected
            )
            canvas.addHit(itemX, itemY, 142, 22) { onSelect(i) }
        }
    }
}
