package dev.lux.ui.clickgui.popups

import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.ui.clickgui.HitRegion
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawHorizontalGradient
import dev.lux.utils.render.Render2D.drawRect
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import dev.lux.utils.render.Render2D.drawVerticalGradient
import java.awt.Color
import kotlin.math.roundToInt

object ColorPickerPopup {
    private const val WIDTH = 172f
    private const val HEIGHT = 162f
    private const val SV_W = 128f
    private const val SV_H = 90f
    private const val HUE_W = 14f
    private const val HUE_H = 90f
    private val hueStops = intArrayOf(0xff0000, 0xffff00, 0x00ff00, 0x00ffff, 0x0000ff, 0xff00ff, 0xff0000)

    private var hue = 0f
    private var sat = 1f
    private var bri = 1f

    fun syncColor(rgb: Int) {
        val hsb = Color.RGBtoHSB((rgb ushr 16) and 0xff, (rgb ushr 8) and 0xff, rgb and 0xff, null)
        hue = hsb[0]
        sat = hsb[1]
        bri = hsb[2]
    }

    fun render(
        canvas: GuiCanvas,
        anchorX: Float,
        anchorY: Float,
        currentColor: Int,
        popupProgress: Double,
        onChange: (Int) -> Unit
    ) {
        canvas.hits.clear()
        val ctx = canvas.ctx
        val style = canvas.style
        val popupX = anchorX.coerceIn(GuiStyle.SIDEBAR_WIDTH + 10f, GuiStyle.PANEL_WIDTH - WIDTH - 8f)
        val slideY = ((1.0 - popupProgress) * 5.0).toFloat()
        val popupY = anchorY.coerceIn(GuiStyle.HEADER_HEIGHT + 8f, GuiStyle.PANEL_HEIGHT - HEIGHT - 8f) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        ctx.drawRoundedRect(popupX + 2f, popupY + 3f, WIDTH, HEIGHT, 6f, canvas.argb(0x000000, (alpha * 0.45).roundToInt()))
        ctx.drawRoundedRect(popupX, popupY, WIDTH, HEIGHT, 6f, canvas.argb(style.card, (alpha * 0.98).roundToInt()))
        ctx.drawBorder(popupX, popupY, WIDTH, HEIGHT, canvas.argb(style.borderBright, alpha))
        ctx.drawText("Pick color", popupX + 10f, popupY + 8f, canvas.argb(style.heading, alpha), 0.78f)

        val svX = popupX + 10f
        val svY = popupY + 22f
        val pureHue = Color.HSBtoRGB(hue, 1f, 1f) and 0xffffff
        ctx.drawRect(svX, svY, SV_W, SV_H, canvas.argb(pureHue, alpha))
        ctx.drawHorizontalGradient(svX, svY, SV_W, SV_H, canvas.argb(0xffffff, alpha), canvas.argb(0xffffff, 0))
        ctx.drawVerticalGradient(svX, svY, SV_W, SV_H, canvas.argb(0x000000, 0), canvas.argb(0x000000, alpha))
        ctx.drawBorder(svX, svY, SV_W, SV_H, canvas.argb(style.border, alpha))

        val cursorX = svX + sat * SV_W
        val cursorY = svY + (1f - bri) * SV_H
        ctx.drawRect(cursorX - 2.5f, cursorY - 2.5f, 5f, 5f, canvas.argb(0x000000, alpha))
        ctx.drawRect(cursorX - 1.5f, cursorY - 1.5f, 3f, 3f, canvas.argb(0xffffff, alpha))

        canvas.hits.add(
            HitRegion(svX, svY, SV_W, SV_H, { lx, ly ->
                sat = (lx / SV_W).coerceIn(0f, 1f)
                bri = (1f - ly / SV_H).coerceIn(0f, 1f)
                onChange(Color.HSBtoRGB(hue, sat, bri) and 0xffffff)
            }, isDraggable = true)
        )

        val hueX = svX + SV_W + 10f
        val segH = HUE_H / 6f
        for (i in 0 until 6) {
            ctx.drawVerticalGradient(
                hueX,
                svY + i * segH,
                HUE_W,
                segH + 0.4f,
                canvas.argb(hueStops[i], alpha),
                canvas.argb(hueStops[i + 1], alpha)
            )
        }
        ctx.drawBorder(hueX, svY, HUE_W, HUE_H, canvas.argb(style.border, alpha))
        val markerY = svY + hue * HUE_H
        ctx.drawRect(hueX - 1.5f, markerY - 1.5f, HUE_W + 3f, 3f, canvas.argb(0x000000, alpha))
        ctx.drawRect(hueX - 1f, markerY - 1f, HUE_W + 2f, 2f, canvas.argb(0xffffff, alpha))

        canvas.hits.add(
            HitRegion(hueX, svY, HUE_W, HUE_H, { _, ly ->
                hue = (ly / HUE_H).coerceIn(0f, 1f)
                onChange(Color.HSBtoRGB(hue, sat, bri) and 0xffffff)
            }, isDraggable = true)
        )

        val swatchY = svY + SV_H + 8f
        for (palette in ThemePalette.entries) {
            val idx = palette.ordinal
            val sx = svX + idx * 11f
            ctx.drawRoundedRect(sx, swatchY, 8f, 8f, 2f, canvas.argb(palette.itemTint, alpha))
            if (currentColor == palette.itemTint) {
                ctx.drawBorder(sx - 1f, swatchY - 1f, 10f, 10f, canvas.argb(style.heading, alpha))
            }
            canvas.addHit(sx - 1f, swatchY - 1f, 10f, 10f) { _, _ ->
                syncColor(palette.itemTint)
                onChange(palette.itemTint)
            }
        }

        val hexY = swatchY + 14f
        ctx.drawRoundedRect(svX, hexY, 16f, 16f, 3f, canvas.argb(currentColor, alpha))
        ctx.drawBorder(svX, hexY, 16f, 16f, canvas.argb(style.border, alpha))
        ctx.drawRoundedRect(svX + 22f, hexY, WIDTH - 42f, 16f, 3f, canvas.argb(style.control, alpha))
        ctx.drawBorder(svX + 22f, hexY, WIDTH - 42f, 16f, canvas.argb(style.border, alpha))
        ctx.drawText(ColorUtils.toHex(currentColor), svX + 28f, hexY + 5f, canvas.argb(style.heading, alpha), 0.76f)

        canvas.addHit(popupX, popupY, WIDTH, HEIGHT) { _, _ -> }
    }
}
