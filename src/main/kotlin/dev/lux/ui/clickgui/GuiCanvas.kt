package dev.lux.ui.clickgui

import dev.lux.ui.utils.UiAnimator
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawLine
import dev.lux.utils.render.Render2D.drawRect
import dev.lux.utils.render.Render2D.drawRoundedRect
import dev.lux.utils.render.Render2D.drawText
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.util.Locale
import kotlin.math.roundToInt

class GuiCanvas(
    val ctx: GuiGraphicsExtractor,
    val style: GuiStyle,
    val animator: UiAnimator,
    val query: String,
    val mouseX: Float,
    val mouseY: Float,
    val hits: MutableList<HitRegion>
) {
    var cursorX = 0f
    var cursorY = 0f
    var contentWidth = 0f

    fun isHovered(x: Float, y: Float, width: Float, height: Float): Boolean =
        mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height

    fun argb(rgb: Int, alpha: Int = 255): Int = ColorUtils.withAlpha(rgb, alpha.coerceIn(0, 255))

    fun addHit(x: Float, y: Float, width: Float, height: Float, action: (Float, Float) -> Unit) {
        hits.add(HitRegion(x, y, width, height, action, isDraggable = false))
    }

    fun drawNavIcon(index: Int, x: Float, y: Float, rgb: Int) {
        val color = argb(rgb)
        when (index) {
            0 -> {
                ctx.drawLine(x + 5f, y + 1f, x + 5f, y + 9f, color, 1f)
                ctx.drawLine(x + 1f, y + 5f, x + 9f, y + 5f, color, 1f)
                ctx.drawLine(x + 2.5f, y + 2.5f, x + 7.5f, y + 7.5f, color, 0.9f)
                ctx.drawLine(x + 7.5f, y + 2.5f, x + 2.5f, y + 7.5f, color, 0.9f)
            }
            1 -> {
                ctx.drawBorder(x + 1f, y + 1f, 8f, 8f, color, 1f)
                ctx.drawRect(x + 4f, y + 4f, 2f, 2f, color)
            }
            2 -> {
                ctx.drawRect(x + 1f, y + 2.5f, 8f, 1f, color)
                ctx.drawRect(x + 1f, y + 6.5f, 8f, 1f, color)
                ctx.drawRect(x + 6f, y + 1.5f, 2f, 3f, color)
                ctx.drawRect(x + 2f, y + 5.5f, 2f, 3f, color)
            }
            else -> {
                ctx.drawBorder(x + 1f, y + 1f, 6f, 6f, color, 1f)
                ctx.drawLine(x + 6.5f, y + 6.5f, x + 9.5f, y + 9.5f, color, 1f)
            }
        }
    }

    fun beginSection(x: Float, y: Float, width: Float, height: Float, title: String) {
        ctx.drawRoundedRect(x, y, width, height, 6f, argb(style.card, 238))
        ctx.drawBorder(x, y, width, height, argb(style.border))
        ctx.drawText(title, x + 10f, y + 7f, argb(style.text), 0.78f)
        ctx.drawRect(x + 1f, y + 20f, width - 2f, 1f, argb(style.border))
        cursorX = x + 10f
        cursorY = y + 26f
        contentWidth = width - 20f
    }

    fun toggle(id: String, name: String, value: Boolean, onToggle: () -> Unit) {
        if (!matchesSearch(name)) return
        val hover = animator.track("hover:toggle:$id", if (isHovered(cursorX, cursorY, contentWidth, 20f)) 1.0 else 0.0, 22.0)
        val progress = animator.track("toggle:$id", if (value) 1.0 else 0.0, 20.0)

        val textRgb = ColorUtils.mix(style.text, style.heading, hover * 0.5 + progress * 0.3)
        ctx.drawText(name, cursorX, cursorY + 6f, argb(textRgb), 0.80f)

        val pillX = cursorX + contentWidth - 26f
        val pillY = cursorY + 3.5f
        val pillBg = ColorUtils.mix(ColorUtils.mix(0x272a34, 0x323644, hover), style.accent, progress)
        ctx.drawRoundedRect(pillX, pillY, 26f, 13f, 6.5f, argb(pillBg))
        ctx.drawBorder(pillX, pillY, 26f, 13f, argb(ColorUtils.mix(style.border, style.accent, progress * 0.65 + hover * 0.25)))

        val thumbX = pillX + 2f + (progress * 13.0).toFloat()
        ctx.drawRoundedRect(thumbX, pillY + 2f, 9f, 9f, 4.5f, argb(0xf6f7fb))

        addHit(cursorX, cursorY, contentWidth, 20f) { _, _ -> onToggle() }
        cursorY += 20f
    }

    fun dropdown(id: String, name: String, valueText: String, onOpen: (Float, Float) -> Unit) {
        if (!matchesSearch("$name $valueText")) return
        val boxW = 128f
        val boxX = cursorX + contentWidth - boxW
        val boxY = cursorY + 2f
        val hover = animator.track("hover:drop:$id", if (isHovered(boxX, boxY, boxW, 17f)) 1.0 else 0.0, 22.0)

        ctx.drawText(name, cursorX, cursorY + 6.5f, argb(style.text), 0.80f)
        ctx.drawRoundedRect(boxX, boxY, boxW, 17f, 3f, argb(ColorUtils.mix(style.control, style.card, hover * 0.45)))
        ctx.drawBorder(boxX, boxY, boxW, 17f, argb(ColorUtils.mix(style.border, style.borderBright, hover)))
        ctx.drawText(valueText, boxX + 6f, boxY + 5f, argb(style.heading), 0.76f)

        val cx = boxX + boxW - 11f
        val cy = boxY + 7f
        ctx.drawLine(cx, cy, cx + 2.5f, cy + 2.5f, argb(style.muted), 1f)
        ctx.drawLine(cx + 2.5f, cy + 2.5f, cx + 5f, cy, argb(style.muted), 1f)

        addHit(boxX, boxY, boxW, 17f) { _, _ -> onOpen(boxX, cursorY + 20f) }
        cursorY += 21f
    }

    fun slider(id: String, name: String, label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
        if (!matchesSearch("$name $label")) return
        val pillW = 42f
        val pillX = cursorX + contentWidth - pillW
        val pillY = cursorY + 2f
        val trackW = 108f
        val trackX = pillX - trackW - 8f
        val trackY = cursorY + 9.5f

        val hover = animator.track("hover:slider:$id", if (isHovered(trackX - 4f, cursorY, trackW + 8f, 20f)) 1.0 else 0.0, 22.0)
        val targetFrac = ((value - min).toDouble() / (max - min)).coerceIn(0.0, 1.0)
        val visualFrac = animator.track("slider:$id", targetFrac, 24.0).toFloat()

        ctx.drawText(name, cursorX, cursorY + 6.5f, argb(style.text), 0.80f)
        ctx.drawRect(trackX, trackY, trackW, 2f, argb(0x343846))
        val fillW = trackW * visualFrac
        ctx.drawRect(trackX, trackY, fillW, 2f, argb(ColorUtils.mix(style.heading, style.accent, 0.75)))

        val knobSize = 6.5f + hover.toFloat() * 1.5f
        ctx.drawRoundedRect(trackX + fillW - knobSize * 0.5f, trackY + 1f - knobSize * 0.5f, knobSize, knobSize, knobSize * 0.5f, argb(0xf6f7fb))

        ctx.drawRoundedRect(pillX, pillY, pillW, 16f, 3f, argb(style.control))
        ctx.drawBorder(pillX, pillY, pillW, 16f, argb(ColorUtils.mix(style.border, style.borderBright, hover)))
        val labelW = Render2D.textWidth(label, 0.74f)
        ctx.drawText(label, pillX + (pillW - labelW) * 0.5f, pillY + 5f, argb(style.text), 0.74f)

        hits.add(
            HitRegion(trackX - 4f, cursorY, trackW + 8f, 20f, { localX, _ ->
                val clamped = (localX - 4f).coerceIn(0f, trackW)
                onChange(min + (clamped * (max - min) / trackW).roundToInt())
            }, isDraggable = true)
        )
        cursorY += 21f
    }

    fun colorRow(id: String, name: String, color: Int, onOpen: (Float, Float) -> Unit) {
        if (!matchesSearch(name)) return
        val boxW = 80f
        val boxX = cursorX + contentWidth - boxW
        val boxY = cursorY + 2f
        val hover = animator.track("hover:color:$id", if (isHovered(boxX, boxY, boxW, 17f)) 1.0 else 0.0, 22.0)

        ctx.drawText(name, cursorX, cursorY + 6.5f, argb(style.text), 0.80f)
        ctx.drawRoundedRect(boxX, boxY, boxW, 17f, 3f, argb(style.control))
        ctx.drawBorder(boxX, boxY, boxW, 17f, argb(ColorUtils.mix(style.border, style.borderBright, hover)))
        ctx.drawRoundedRect(boxX + 4f, boxY + 3.5f, 10f, 10f, 2f, argb(color))
        ctx.drawBorder(boxX + 4f, boxY + 3.5f, 10f, 10f, argb(0x000000, 100))
        ctx.drawText(ColorUtils.toHex(color), boxX + 18f, boxY + 5f, argb(style.heading), 0.74f)

        addHit(boxX, boxY, boxW, 17f) { _, _ -> onOpen(boxX, cursorY + 20f) }
        cursorY += 22f
    }

    fun colorPill(id: String, label: String, color: Int, x: Float, y: Float, width: Float, onOpen: (Float, Float) -> Unit) {
        val hover = animator.track("hover:pill:$id", if (isHovered(x, y, width, 20f)) 1.0 else 0.0, 22.0)
        ctx.drawRoundedRect(x, y, width, 20f, 3f, argb(ColorUtils.mix(style.control, style.card, hover * 0.5)))
        ctx.drawBorder(x, y, width, 20f, argb(ColorUtils.mix(style.border, style.borderBright, hover)))
        ctx.drawText(label, x + 6f, y + 6.5f, argb(style.text), 0.74f)
        ctx.drawRoundedRect(x + width - 58f, y + 5f, 10f, 10f, 2f, argb(color))
        ctx.drawBorder(x + width - 58f, y + 5f, 10f, 10f, argb(0x000000, 100))
        ctx.drawText(ColorUtils.toHex(color), x + width - 44f, y + 6.5f, argb(style.heading), 0.70f)
        addHit(x, y, width, 20f) { _, _ -> onOpen(x, y + 22f) }
    }

    fun formatRatio(percent: Int): String = String.format(Locale.ROOT, "%.2fx", percent / 100.0)

    fun matchesSearch(value: String): Boolean =
        value.lowercase(Locale.ROOT).contains(query.lowercase(Locale.ROOT))
}
