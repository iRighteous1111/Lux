package dev.lux.ui.clickgui

import dev.lux.utils.ColorUtils
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.util.Locale
import kotlin.math.roundToInt

class GuiCanvas(
    val graphics: Graphics2D,
    val style: GuiStyle,
    val animator: UiAnimator,
    val query: String,
    val hoverX: Int,
    val hoverY: Int,
    val hits: MutableList<HitRegion>
) {
    var cursorX = 0
    var cursorY = 0
    var contentWidth = 0

    init {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
    }

    fun isHovered(x: Int, y: Int, width: Int, height: Int): Boolean =
        hoverX in x until (x + width) && hoverY in y until (y + height)

    fun roundedBox(x: Int, y: Int, width: Int, height: Int, radius: Int, rgb: Int, alpha: Int = 255) {
        graphics.color = Color(ColorUtils.withAlpha(rgb, alpha), true)
        graphics.fillRoundRect(x, y, width, height, radius, radius)
    }

    fun border(x: Int, y: Int, width: Int, height: Int, radius: Int, rgb: Int, alpha: Int = 255) {
        graphics.color = Color(ColorUtils.withAlpha(rgb, alpha), true)
        graphics.stroke = BasicStroke(1f)
        graphics.drawRoundRect(x, y, width - 1, height - 1, radius, radius)
    }

    fun drawText(
        text: String,
        x: Int,
        y: Int,
        size: Float,
        rgb: Int,
        semibold: Boolean = false,
        mono: Boolean = false,
        alpha: Int = 255
    ) {
        val family = when {
            mono -> GuiStyle.MONO_FONT
            semibold -> GuiStyle.UI_SEMIBOLD_FONT
            else -> GuiStyle.UI_FONT
        }
        graphics.font = Font(family, Font.PLAIN, 12).deriveFont(size)
        graphics.color = Color(ColorUtils.withAlpha(rgb, alpha), true)
        graphics.drawString(text, x, y)
    }

    fun stringWidth(text: String, size: Float, semibold: Boolean = false, mono: Boolean = false): Int {
        val family = when {
            mono -> GuiStyle.MONO_FONT
            semibold -> GuiStyle.UI_SEMIBOLD_FONT
            else -> GuiStyle.UI_FONT
        }
        return graphics.getFontMetrics(Font(family, Font.PLAIN, 12).deriveFont(size)).stringWidth(text)
    }

    fun drawNavIcon(index: Int, x: Int, y: Int, rgb: Int) {
        graphics.color = Color(rgb)
        graphics.stroke = BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        when (index) {
            0 -> {
                // Sparkle icon for Held Item Chams
                graphics.drawLine(x + 6, y + 1, x + 6, y + 11)
                graphics.drawLine(x + 1, y + 6, x + 11, y + 6)
                graphics.drawLine(x + 3, y + 3, x + 9, y + 9)
                graphics.drawLine(x + 9, y + 3, x + 3, y + 9)
            }
            1 -> {
                // Concentric rings icon for Jump Circle
                graphics.drawOval(x + 1, y + 1, 10, 10)
                graphics.drawOval(x + 4, y + 4, 4, 4)
            }
            2 -> {
                // Sliders icon for GUI preferences
                graphics.drawLine(x + 1, y + 3, x + 11, y + 3)
                graphics.drawLine(x + 1, y + 9, x + 11, y + 9)
                graphics.fillOval(x + 7, y + 1, 4, 4)
                graphics.fillOval(x + 2, y + 7, 4, 4)
            }
            else -> {
                // Search icon
                graphics.drawOval(x + 1, y + 1, 7, 7)
                graphics.drawLine(x + 7, y + 7, x + 11, y + 11)
            }
        }
        graphics.stroke = BasicStroke(1f)
    }

    fun addHit(x: Int, y: Int, width: Int, height: Int, action: (Int, Int) -> Unit) {
        hits.add(HitRegion(x, y, width, height, action, isDraggable = false))
    }

    fun beginSection(x: Int, y: Int, width: Int, height: Int, title: String) {
        roundedBox(x, y, width, height, 7, style.card, 240)
        border(x, y, width, height, 7, style.border)
        drawText(title, x + 12, y + 16, 9.5f, style.text, semibold = true)
        roundedBox(x + 1, y + 23, width - 2, 1, 0, style.border)
        cursorX = x + 12
        cursorY = y + 30
        contentWidth = width - 24
    }

    fun toggle(id: String, name: String, value: Boolean, onToggle: () -> Unit) {
        if (!matchesSearch(name)) return
        val hover = animator.track("hover:toggle:$id", if (isHovered(cursorX, cursorY, contentWidth, 20)) 1.0 else 0.0, 18.0)
        val progress = animator.track("toggle:$id", if (value) 1.0 else 0.0, 18.0)

        drawText(name, cursorX, cursorY + 13, 10f, ColorUtils.mix(style.text, style.heading, hover * 0.5 + progress * 0.3))

        val pillX = cursorX + contentWidth - 28
        val pillY = cursorY + 3
        val pillBg = ColorUtils.mix(ColorUtils.mix(0x272a34, 0x323644, hover), style.accent, progress)
        val pillBorder = ColorUtils.mix(style.border, style.accent, progress * 0.65 + hover * 0.25)
        roundedBox(pillX, pillY, 28, 14, 14, pillBg)
        border(pillX, pillY, 28, 14, 14, pillBorder)

        val thumbX = pillX + 2 + (progress * 14.0).roundToInt()
        roundedBox(thumbX, pillY + 2, 10, 10, 10, 0xf6f7fb)

        addHit(cursorX, cursorY, contentWidth, 20) { _, _ -> onToggle() }
        cursorY += 20
    }

    fun dropdown(id: String, name: String, valueText: String, onOpen: (Int, Int) -> Unit) {
        if (!matchesSearch("$name $valueText")) return
        val boxW = 132
        val boxX = cursorX + contentWidth - boxW
        val boxY = cursorY + 1
        val hover = animator.track("hover:drop:$id", if (isHovered(boxX, boxY, boxW, 18)) 1.0 else 0.0, 18.0)

        drawText(name, cursorX, cursorY + 13, 10f, style.text)
        roundedBox(boxX, boxY, boxW, 18, 5, ColorUtils.mix(style.control, style.card, hover * 0.45))
        border(boxX, boxY, boxW, 18, 5, ColorUtils.mix(style.border, style.borderBright, hover))
        drawText(valueText, boxX + 8, boxY + 12, 9.5f, style.heading)

        graphics.color = Color(style.muted)
        graphics.stroke = BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val cx = boxX + boxW - 12
        val cy = boxY + 8
        graphics.drawLine(cx, cy, cx + 3, cy + 3)
        graphics.drawLine(cx + 3, cy + 3, cx + 6, cy)
        graphics.stroke = BasicStroke(1f)

        addHit(boxX, boxY, boxW, 18) { _, _ -> onOpen(boxX, cursorY + 21) }
        cursorY += 21
    }

    fun slider(id: String, name: String, label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
        if (!matchesSearch("$name $label")) return
        val pillW = 44
        val pillX = cursorX + contentWidth - pillW
        val pillY = cursorY + 2
        val trackW = 114
        val trackX = pillX - trackW - 10
        val trackY = cursorY + 10

        val hover = animator.track("hover:slider:$id", if (isHovered(trackX - 4, cursorY, trackW + 8, 20)) 1.0 else 0.0, 18.0)
        val targetFrac = ((value - min).toDouble() / (max - min)).coerceIn(0.0, 1.0)
        val visualFrac = animator.track("slider:$id", targetFrac, 20.0)

        drawText(name, cursorX, cursorY + 13, 10f, style.text)

        roundedBox(trackX, trackY, trackW, 2, 2, 0x343846)
        val fillW = (trackW * visualFrac).roundToInt()
        roundedBox(trackX, trackY, fillW, 2, 2, ColorUtils.mix(style.heading, style.accent, 0.75))

        val thumbCenterX = trackX + fillW
        val thumbSize = (7.0 + hover * 1.5).roundToInt()
        val thumbHalf = thumbSize / 2
        roundedBox(thumbCenterX - thumbHalf, trackY + 1 - thumbHalf, thumbSize, thumbSize, thumbSize, 0xf6f7fb)

        roundedBox(pillX, pillY, pillW, 17, 5, style.control)
        border(pillX, pillY, pillW, 17, 5, ColorUtils.mix(style.border, style.borderBright, hover))
        val labelWidth = stringWidth(label, 9f, mono = true)
        drawText(label, pillX + (pillW - labelWidth) / 2, pillY + 12, 9f, style.text, mono = true)

        hits.add(
            HitRegion(trackX - 4, cursorY, trackW + 8, 20, { localX, _ ->
                val clamped = (localX - 4).coerceIn(0, trackW)
                onChange(min + (clamped * (max - min) / trackW.toFloat()).roundToInt())
            }, isDraggable = true)
        )
        cursorY += 21
    }

    fun colorRow(id: String, name: String, color: Int, onOpen: (Int, Int) -> Unit) {
        if (!matchesSearch(name)) return
        val boxW = 88
        val boxX = cursorX + contentWidth - boxW
        val boxY = cursorY + 2
        val hover = animator.track("hover:color:$id", if (isHovered(boxX, boxY, boxW, 18)) 1.0 else 0.0, 18.0)

        drawText(name, cursorX, cursorY + 13, 10f, style.text)
        roundedBox(boxX, boxY, boxW, 18, 5, style.control)
        border(boxX, boxY, boxW, 18, 5, ColorUtils.mix(style.border, style.borderBright, hover))
        roundedBox(boxX + 4, boxY + 4, 10, 10, 3, color)
        border(boxX + 4, boxY + 4, 10, 10, 3, 0x000000, 90)
        drawText(ColorUtils.toHex(color), boxX + 19, boxY + 12, 9f, style.heading, mono = true)

        addHit(boxX, boxY, boxW, 18) { _, _ -> onOpen(boxX, cursorY + 22) }
        cursorY += 22
    }

    fun colorPill(id: String, label: String, color: Int, x: Int, y: Int, width: Int, onOpen: (Int, Int) -> Unit) {
        val hover = animator.track("hover:pill:$id", if (isHovered(x, y, width, 24)) 1.0 else 0.0, 18.0)
        roundedBox(x, y, width, 24, 5, ColorUtils.mix(style.control, style.card, hover * 0.5))
        border(x, y, width, 24, 5, ColorUtils.mix(style.border, style.borderBright, hover))
        drawText(label, x + 8, y + 15, 9.5f, style.text)
        roundedBox(x + width - 64, y + 6, 12, 12, 3, color)
        border(x + width - 64, y + 6, 12, 12, 3, 0x000000, 90)
        drawText(ColorUtils.toHex(color), x + width - 48, y + 15, 9f, style.heading, mono = true)
        addHit(x, y, width, 24) { _, _ -> onOpen(x, y + 26) }
    }

    fun formatRatio(percent: Int): String = String.format(Locale.ROOT, "%.2fx", percent / 100.0)

    fun matchesSearch(value: String): Boolean =
        value.lowercase(Locale.ROOT).contains(query.lowercase(Locale.ROOT))
}
