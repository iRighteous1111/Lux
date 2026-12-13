package dev.lux.ui.clickgui.pages

import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import java.util.Locale

object ClickGuiPage {
    private val backdrops = listOf("None", "Raindrops", "Orbit", "Cellular Glass")
    private val styles = listOf("regular", "bold")

    fun render(canvas: GuiCanvas) {
        val p = canvas.profile
        val style = canvas.style

        canvas.beginCard(148, "GENERAL", 215)
        canvas.slider("UI Scale", canvas.formatRatio(p.scale), p.scale, 75, 200) { p.scale = it }
        canvas.slider(
            "Corner Radius",
            String.format(Locale.ROOT, "%.2f", p.corners * 0.5),
            p.corners,
            0,
            32
        ) { p.corners = it }
        canvas.selector("Backdrop", p.backdrop, backdrops) { p.backdrop = it }
        canvas.slider("Backdrop Opacity", "${p.backdropOpacity}%", p.backdropOpacity, 0, 100) {
            p.backdropOpacity = it
        }
        canvas.toggle("Animate Backdrop", p.animate) { p.animate = !p.animate }
        canvas.slider("Animation Speed", canvas.formatRatio(p.rate), p.rate, 25, 200) { p.rate = it }

        canvas.roundedBox(canvas.cursorX, canvas.cursorY + 3, 194, 21, 6, style.accent, 28)
        canvas.drawText("Reset Position", canvas.cursorX + 57, canvas.cursorY + 18, 12, style.accent, bold = true)
        canvas.addHit(canvas.cursorX, canvas.cursorY + 3, 194, 21) {
            p.x = 50
            p.y = 50
        }

        canvas.beginCard(363, "TEXT", 135)
        canvas.drawText("Typography", canvas.cursorX, canvas.cursorY + 11, 13, style.accent, bold = true)
        canvas.cursorY += 21
        canvas.selector("Font", p.face, GuiStyle.FONT_FACES) { p.face = it }
        canvas.selector("Style", if (p.bold) 1 else 0, styles) { p.bold = it == 1 }
        canvas.slider("Font Size", "${p.size}", p.size, 12, 19) { p.size = it }
        canvas.toggle("Text Shadow", p.shadow) { p.shadow = !p.shadow }
    }
}
