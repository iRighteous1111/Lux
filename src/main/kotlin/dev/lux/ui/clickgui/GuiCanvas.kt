package dev.lux.ui.clickgui

import dev.lux.config.Profile
import dev.lux.utils.ColorUtils
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class GuiCanvas(
    val graphics: Graphics2D,
    val style: GuiStyle,
    val profile: Profile,
    val query: String,
    val hits: MutableList<HitRegion>
) {
    var cursorX = 0
    var cursorY = 0

    fun roundedBox(x: Int, y: Int, width: Int, height: Int, radius: Int, rgb: Int, alpha: Int) {
        graphics.color = Color(ColorUtils.withAlpha(rgb, alpha), true)
        graphics.fillRoundRect(x, y, width, height, radius, radius)
    }

    fun border(x: Int, y: Int, width: Int, height: Int, rgb: Int) {
        graphics.color = Color(rgb)
        graphics.drawRoundRect(x, y, width - 1, height - 1, 7, 7)
    }

    fun drawText(text: String, x: Int, y: Int, size: Int, rgb: Int, bold: Boolean) {
        val fontName = GuiStyle.FONT_FACES[profile.face]
        graphics.font = Font(fontName, if (bold) Font.BOLD else Font.PLAIN, size)
        if (profile.shadow) {
            graphics.color = Color(0x60000000, true)
            graphics.drawString(text, x + 1, y + 1)
        }
        graphics.color = Color(rgb)
        graphics.drawString(text, x, y)
    }

    fun drawIcon(index: Int, x: Int, y: Int, rgb: Int) {
        graphics.color = Color(rgb)
        when (index) {
            0 -> {
                graphics.drawOval(x + 2, y + 2, 9, 9)
                graphics.drawOval(x + 5, y + 5, 3, 3)
                for (j in 0 until 8) {
                    val ox = x + 5 + (6.0 * cos(j * Math.PI / 4.0)).roundToInt()
                    val oy = y + 5 + (6.0 * sin(j * Math.PI / 4.0)).roundToInt()
                    graphics.fillOval(ox, oy, 3, 3)
                }
            }
            1 -> {
                graphics.drawPolygon(intArrayOf(x, x + 3, x + 10, x + 13, x + 6), intArrayOf(y + 4, y + 1, y + 1, y + 4, y + 12), 5)
                graphics.drawLine(x, y + 4, x + 13, y + 4)
            }
            2 -> {
                graphics.drawRoundRect(x, y + 2, 14, 9, 3, 3)
                for (j in 0 until 4) graphics.fillRect(x + 2 + j * 3, y + 4, 2, 2)
                graphics.fillRect(x + 3, y + 8, 8, 1)
            }
            3 -> {
                graphics.drawOval(x, y, 13, 12)
                for (j in 0 until 3) graphics.fillOval(x + 2 + j * 3, y + 5 - j % 2 * 3, 2, 2)
            }
            else -> {
                graphics.drawOval(x, y, 7, 7)
                graphics.drawLine(x + 6, y + 6, x + 10, y + 10)
            }
        }
    }

    fun addHit(x: Int, y: Int, width: Int, height: Int, action: (Int) -> Unit) {
        hits.add(HitRegion(x, y, width, height, action, isSlider = false))
    }

    fun beginCard(cardX: Int, title: String, height: Int) {
        cursorX = cardX + 8
        cursorY = 79
        drawText(title, cardX, 61, 9, style.muted, bold = true)
        roundedBox(cardX, 67, 211, height, 9, style.field, 165)
        border(cardX, 67, 211, height, ColorUtils.mix(style.base, style.accent, 0.19))
    }

    fun drawSettingRow(name: String, value: String) {
        val fontName = GuiStyle.FONT_FACES[profile.face]
        var size = (profile.size * 0.75f).roundToInt()
        while (size > 9) {
            val nameWidth = graphics.getFontMetrics(Font(fontName, if (profile.bold) Font.BOLD else Font.PLAIN, size)).stringWidth(name)
            val valueWidth = graphics.getFontMetrics(Font(fontName, Font.PLAIN, size)).stringWidth(value)
            if (nameWidth + valueWidth <= 187) break
            size--
        }
        drawText(name, cursorX, cursorY + 11, size, style.heading, profile.bold)
        graphics.font = Font(fontName, Font.PLAIN, size)
        drawText(value, cursorX + 195 - graphics.fontMetrics.stringWidth(value), cursorY + 11, size, style.accent, bold = false)
    }

    fun selector(name: String, index: Int, values: List<String>, onChange: (Int) -> Unit) {
        if (!matchesSearch("$name ${values[index]}")) return
        drawSettingRow(name, "${values[index]}  ›")
        addHit(cursorX, cursorY - 3, 196, 21) { onChange((index + 1) % values.size) }
        cursorY += 23
    }

    fun toggle(name: String, value: Boolean, onToggle: () -> Unit) {
        if (!matchesSearch(name)) return
        drawSettingRow(name, "")
        roundedBox(cursorX + 176, cursorY + 2, 19, 10, 10, if (value) style.accent else style.muted, 210)
        roundedBox(cursorX + if (value) 185 else 177, cursorY + 3, 8, 8, 8, 0xffffff, 255)
        addHit(cursorX, cursorY - 3, 196, 21) { onToggle() }
        cursorY += 23
    }

    fun slider(name: String, label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
        if (!matchesSearch("$name $label")) return
        drawSettingRow(name, label)
        val pos = (194f * (value - min) / (max - min)).roundToInt()
        roundedBox(cursorX, cursorY + 16, 194, 4, 4, 0xffffff, 52)
        roundedBox(cursorX, cursorY + 16, pos, 4, 4, style.accent, 235)
        roundedBox(cursorX + pos - 4, cursorY + 14, 8, 8, 8, style.accent, 255)
        hits.add(
            HitRegion(cursorX, cursorY + 10, 194, 15, { offset ->
                val clamped = offset.coerceIn(0, 194)
                onChange(min + (clamped * (max - min) / 194f).roundToInt())
            }, isSlider = true)
        )
        cursorY += 30
    }

    fun matchesSearch(value: String): Boolean =
        value.lowercase(Locale.ROOT).contains(query.lowercase(Locale.ROOT))

    fun formatRatio(percent: Int): String = String.format(Locale.ROOT, "%.2fx", percent / 100.0)
}
