package dev.lux.ui.clickgui.popups

import dev.lux.config.ThemePalette
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle
import dev.lux.ui.clickgui.HitRegion
import dev.lux.utils.ColorUtils
import java.awt.BasicStroke
import java.awt.Color
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

object ColorPickerPopup {
    private const val WIDTH = 186
    private const val HEIGHT = 178
    private const val SV_W = 140
    private const val SV_H = 100
    private const val HUE_W = 16
    private const val HUE_H = 100

    private var hue = 0f
    private var sat = 1f
    private var bri = 1f
    private var cachedHue = -1f

    private val svImage = BufferedImage(SV_W, SV_H, BufferedImage.TYPE_INT_RGB)
    private val hueImage = BufferedImage(HUE_W, HUE_H, BufferedImage.TYPE_INT_RGB).apply {
        for (y in 0 until HUE_H) {
            val rgb = Color.HSBtoRGB(y / (HUE_H - 1f), 1f, 1f) and 0xffffff
            for (x in 0 until HUE_W) setRGB(x, y, rgb)
        }
    }

    fun syncColor(rgb: Int) {
        val hsb = Color.RGBtoHSB((rgb ushr 16) and 0xff, (rgb ushr 8) and 0xff, rgb and 0xff, null)
        hue = hsb[0]
        sat = hsb[1]
        bri = hsb[2]
    }

    private fun ensureSvCache() {
        if (cachedHue == hue) return
        cachedHue = hue
        for (y in 0 until SV_H) {
            val v = 1f - y / (SV_H - 1f)
            for (x in 0 until SV_W) {
                val s = x / (SV_W - 1f)
                svImage.setRGB(x, y, Color.HSBtoRGB(hue, s, v) and 0xffffff)
            }
        }
    }

    fun render(
        canvas: GuiCanvas,
        anchorX: Int,
        anchorY: Int,
        currentColor: Int,
        popupProgress: Double,
        onChange: (Int) -> Unit
    ) {
        canvas.hits.clear()
        val style = canvas.style
        val popupX = anchorX.coerceIn(148, GuiStyle.PANEL_WIDTH - WIDTH - 10)
        val slideY = ((1.0 - popupProgress) * 6.0).roundToInt()
        val popupY = anchorY.coerceIn(48, GuiStyle.PANEL_HEIGHT - HEIGHT - 10) + slideY
        val alpha = (popupProgress * 255.0).roundToInt().coerceIn(0, 255)

        // Block clicks behind the popup without closing unless clicked outside.
        canvas.roundedBox(popupX + 2, popupY + 4, WIDTH, HEIGHT, 8, 0x000000, (alpha * 0.45).roundToInt())
        canvas.roundedBox(popupX, popupY, WIDTH, HEIGHT, 8, style.card, (alpha * 0.98).roundToInt())
        canvas.border(popupX, popupY, WIDTH, HEIGHT, 8, style.borderBright, alpha)

        canvas.drawText("Pick color", popupX + 10, popupY + 18, 10f, style.heading, semibold = true, alpha = alpha)

        ensureSvCache()
        val svX = popupX + 10
        val svY = popupY + 26
        val oldClip = canvas.graphics.clip
        canvas.graphics.clip = RoundRectangle2D.Double(svX.toDouble(), svY.toDouble(), SV_W.toDouble(), SV_H.toDouble(), 5.0, 5.0)
        canvas.graphics.drawImage(svImage, svX, svY, null)
        canvas.graphics.clip = oldClip
        canvas.border(svX, svY, SV_W, SV_H, 5, style.border, alpha)

        val cursorX = svX + (sat * (SV_W - 1)).roundToInt()
        val cursorY = svY + ((1f - bri) * (SV_H - 1)).roundToInt()
        canvas.graphics.color = Color(0x000000)
        canvas.graphics.stroke = BasicStroke(2.2f)
        canvas.graphics.drawOval(cursorX - 4, cursorY - 4, 8, 8)
        canvas.graphics.color = Color(0xffffff)
        canvas.graphics.stroke = BasicStroke(1.3f)
        canvas.graphics.drawOval(cursorX - 4, cursorY - 4, 8, 8)
        canvas.graphics.stroke = BasicStroke(1f)

        canvas.hits.add(
            HitRegion(svX, svY, SV_W, SV_H, { lx, ly ->
                sat = (lx / (SV_W - 1f)).coerceIn(0f, 1f)
                bri = (1f - ly / (SV_H - 1f)).coerceIn(0f, 1f)
                onChange(Color.HSBtoRGB(hue, sat, bri) and 0xffffff)
            }, isDraggable = true)
        )

        val hueX = svX + SV_W + 8
        val hueY = svY
        canvas.graphics.clip = RoundRectangle2D.Double(hueX.toDouble(), hueY.toDouble(), HUE_W.toDouble(), HUE_H.toDouble(), 5.0, 5.0)
        canvas.graphics.drawImage(hueImage, hueX, hueY, null)
        canvas.graphics.clip = oldClip
        canvas.border(hueX, hueY, HUE_W, HUE_H, 5, style.border, alpha)

        val hueMarkerY = hueY + (hue * (HUE_H - 1)).roundToInt()
        canvas.roundedBox(hueX - 1, hueMarkerY - 2, HUE_W + 2, 4, 3, 0xffffff, alpha)
        canvas.border(hueX - 1, hueMarkerY - 2, HUE_W + 2, 4, 3, 0x000000, (alpha * 0.65).roundToInt())

        canvas.hits.add(
            HitRegion(hueX, hueY, HUE_W, HUE_H, { _, ly ->
                hue = (ly / (HUE_H - 1f)).coerceIn(0f, 1f)
                onChange(Color.HSBtoRGB(hue, sat, bri) and 0xffffff)
            }, isDraggable = true)
        )

        val swatchY = svY + SV_H + 8
        for (palette in ThemePalette.entries) {
            val idx = palette.ordinal
            val sx = svX + idx * 12
            canvas.roundedBox(sx, swatchY, 9, 9, 3, palette.itemTint, alpha)
            if (currentColor == palette.itemTint) {
                canvas.border(sx - 1, swatchY - 1, 11, 11, 3, style.heading, alpha)
            }
            canvas.addHit(sx - 1, swatchY - 1, 11, 11) { _, _ ->
                syncColor(palette.itemTint)
                onChange(palette.itemTint)
            }
        }

        val hexY = swatchY + 15
        canvas.roundedBox(svX, hexY, 18, 18, 4, currentColor, alpha)
        canvas.border(svX, hexY, 18, 18, 4, style.border, alpha)
        canvas.roundedBox(svX + 24, hexY, WIDTH - 44, 18, 4, style.control, alpha)
        canvas.border(svX + 24, hexY, WIDTH - 44, 18, 4, style.border, alpha)
        canvas.drawText(ColorUtils.toHex(currentColor), svX + 32, hexY + 12, 9.5f, style.heading, mono = true, alpha = alpha)

        // Swallow clicks inside the popup background so it doesn't dismiss itself.
        canvas.addHit(popupX, popupY, WIDTH, HEIGHT) { _, _ -> }
    }
}
