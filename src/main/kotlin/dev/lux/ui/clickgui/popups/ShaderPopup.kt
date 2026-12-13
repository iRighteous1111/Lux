package dev.lux.ui.clickgui.popups

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.ui.clickgui.GuiCanvas

object ShaderPopup {
    fun render(canvas: GuiCanvas, config: LuxConfig, shaderTop: Int, onSelect: (Int) -> Unit) {
        canvas.hits.clear()
        val style = canvas.style

        canvas.roundedBox(197, shaderTop, 156, 125, 9, style.base, 255)
        canvas.border(197, shaderTop, 156, 125, style.muted)

        for (shader in ChamsShader.entries) {
            val i = shader.ordinal
            val top = shaderTop + 4 + i * 23
            if (config.chamsShader == i) canvas.roundedBox(201, top, 148, 22, 6, style.accent, 48)
            canvas.drawText(
                shader.displayName,
                208,
                top + 15,
                12,
                if (config.chamsShader == i) style.accent else style.heading,
                bold = config.chamsShader == i
            )
            canvas.addHit(201, top, 148, 22) { onSelect(i) }
        }
    }
}
