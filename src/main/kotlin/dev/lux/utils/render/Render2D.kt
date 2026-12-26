package dev.lux.utils.render

import dev.lux.Lux
import dev.lux.Lux.mc
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.Style
import net.minecraft.resources.Identifier
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Render2D {
    private val UI_FONT_STYLE: Style = Style.EMPTY.withFont(
        FontDescription.Resource(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "ui"))
    )

    private fun uiText(str: String): Component = Component.literal(str).withStyle(UI_FONT_STYLE)

    fun textWidth(str: String, scale: Float = 1f): Float = mc.font.width(uiText(str)) * scale

    fun GuiGraphicsExtractor.drawRect(x: Float, y: Float, width: Float, height: Float, argb: Int) {
        if (width <= 0f || height <= 0f || (argb ushr 24) == 0) return
        pose().pushMatrix()
        pose().translate(x, y)
        pose().scale(width, height)
        fill(0, 0, 1, 1, argb)
        pose().popMatrix()
    }

    fun GuiGraphicsExtractor.drawRoundedRect(x: Float, y: Float, width: Float, height: Float, radius: Float, argb: Int) {
        if (width <= 0f || height <= 0f || (argb ushr 24) == 0) return
        val r = radius.coerceIn(0f, min(width, height) * 0.5f)
        if (r < 0.5f) {
            drawRect(x, y, width, height, argb)
            return
        }

        val steps = r.roundToInt().coerceIn(1, 10)
        val band = r / steps
        drawRect(x, y + r, width, height - r * 2f, argb)
        for (i in 0 until steps) {
            val dy = r - (i + 0.5f) * band
            val inset = r - sqrt(max(0f, r * r - dy * dy))
            val rowW = width - inset * 2f
            drawRect(x + inset, y + i * band, rowW, band + 0.1f, argb)
            drawRect(x + inset, y + height - (i + 1) * band - 0.1f, rowW, band + 0.1f, argb)
        }
    }

    fun GuiGraphicsExtractor.drawBorder(x: Float, y: Float, width: Float, height: Float, argb: Int, thickness: Float = 1f) {
        if (width <= 0f || height <= 0f || (argb ushr 24) == 0) return
        val m = pose()
        if (m.m01 != 0f || m.m10 != 0f) {
            drawRect(x, y, width, thickness, argb)
            drawRect(x, y + height - thickness, width, thickness, argb)
            drawRect(x, y + thickness, thickness, height - thickness * 2f, argb)
            drawRect(x + width - thickness, y + thickness, thickness, height - thickness * 2f, argb)
            return
        }

        val guiScale = mc.window.guiScale.toFloat()
        val x1 = ((m.m00 * x + m.m20) * guiScale).roundToInt()
        val y1 = ((m.m11 * y + m.m21) * guiScale).roundToInt()
        val x2 = ((m.m00 * (x + width) + m.m20) * guiScale).roundToInt()
        val y2 = ((m.m11 * (y + height) + m.m21) * guiScale).roundToInt()
        val left = min(x1, x2)
        val top = min(y1, y2)
        val right = max(x1, x2)
        val bottom = max(y1, y2)
        val t = max(1, (thickness * min(abs(m.m00), abs(m.m11)) * guiScale).roundToInt())

        pose().pushMatrix()
        pose().identity()
        pose().scale(1f / guiScale)
        fill(left, top, right, top + t, argb)
        fill(left, bottom - t, right, bottom, argb)
        fill(left, top + t, left + t, bottom - t, argb)
        fill(right - t, top + t, right, bottom - t, argb)
        pose().popMatrix()
    }

    fun GuiGraphicsExtractor.drawLine(x1: Float, y1: Float, x2: Float, y2: Float, argb: Int, thickness: Float = 1f) {
        if ((argb ushr 24) == 0) return
        val dx = x2 - x1
        val dy = y2 - y1
        val length = sqrt(dx * dx + dy * dy)
        if (length < 0.01f) return
        pose().pushMatrix()
        pose().translate(x1, y1)
        pose().rotate(atan2(dy, dx))
        pose().translate(0f, -thickness * 0.5f)
        pose().scale(length, thickness)
        fill(0, 0, 1, 1, argb)
        pose().popMatrix()
    }

    fun GuiGraphicsExtractor.drawText(
        str: String,
        x: Float,
        y: Float,
        argb: Int,
        scale: Float = 1f,
        shadow: Boolean = false
    ) {
        if (str.isEmpty() || (argb ushr 24) == 0) return
        pose().pushMatrix()
        pose().translate(x, y)
        if (scale != 1f) pose().scale(scale, scale)
        text(mc.font, uiText(str), 0, 0, argb, shadow)
        pose().popMatrix()
    }

    fun GuiGraphicsExtractor.drawHorizontalGradient(x: Float, y: Float, width: Float, height: Float, leftArgb: Int, rightArgb: Int) {
        if (width <= 0f || height <= 0f) return
        pose().pushMatrix()
        pose().translate(x, y + height)
        pose().rotate((-Math.PI / 2.0).toFloat())
        pose().scale(height, width)
        fillGradient(0, 0, 1, 1, leftArgb, rightArgb)
        pose().popMatrix()
    }

    fun GuiGraphicsExtractor.drawVerticalGradient(x: Float, y: Float, width: Float, height: Float, topArgb: Int, bottomArgb: Int) {
        if (width <= 0f || height <= 0f) return
        pose().pushMatrix()
        pose().translate(x, y)
        pose().scale(width, height)
        fillGradient(0, 0, 1, 1, topArgb, bottomArgb)
        pose().popMatrix()
    }
}
