package dev.lux.ui.clickgui.pages

import dev.lux.config.ThemePalette
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.features.impl.cosmetics.sword.SwordMotion
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.utils.ColorUtils
import kotlin.math.roundToInt

object CosmeticsPage {
    private val ringColors = listOf("Mint", "Ice", "Lilac", "Gold", "Rose", "Match Item")
    private val swordModes = listOf("On", "Off", "Vanilla")
    private val swordTriggers = listOf("Swing", "Use", "Both")
    private val rgbChannels = listOf("Red", "Green", "Blue")

    fun render(
        canvas: GuiCanvas,
        showChams: Boolean,
        onOpenShaderMenu: (Int) -> Unit,
        onSwitchSubTab: (Boolean) -> Unit
    ) {
        if (showChams) renderChams(canvas, onOpenShaderMenu)
        else renderJumpAndSword(canvas)

        val style = canvas.style
        for (i in 0 until 2) {
            val bx = 148 + 215 * i
            val selected = showChams == (i == 0)
            canvas.roundedBox(bx, 312, 211, 30, 9, if (selected) style.accent else style.field, if (selected) 48 else 210)
            canvas.drawText(
                if (i == 0) "Held Item Chams" else "Jump & Sword",
                bx + 52,
                331,
                13,
                if (selected) style.accent else style.heading,
                bold = true
            )
            canvas.addHit(bx, 312, 211, 30) { onSwitchSubTab(i == 0) }
        }
    }

    private fun renderChams(canvas: GuiCanvas, onOpenShaderMenu: (Int) -> Unit) {
        val p = canvas.profile
        val style = canvas.style

        canvas.beginCard(148, "HELD ITEM CHAMS", 222)
        canvas.toggle("Held Item Chams", p.chams) { p.chams = !p.chams }

        val shaderName = ChamsShader.entries[p.shader].displayName
        if (canvas.matchesSearch("Shader $shaderName")) {
            canvas.drawSettingRow("Shader", "$shaderName  ›")
            val shaderTop = canvas.cursorY + 17
            canvas.addHit(canvas.cursorX, canvas.cursorY - 3, 196, 21) { onOpenShaderMenu(shaderTop) }
            canvas.cursorY += 23
        }

        canvas.slider("Item Opacity", "${p.opacity}%", p.opacity, 0, 100) { p.opacity = it }
        canvas.slider("Effect Alpha", "${p.alpha}%", p.alpha, 0, 100) { p.alpha = it }
        canvas.toggle("Outline", p.outline) { p.outline = !p.outline }
        canvas.toggle("Animate Shader", p.animateShader) { p.animateShader = !p.animateShader }

        canvas.roundedBox(canvas.cursorX, canvas.cursorY + 6, 194, 30, 7, style.base, 220)
        canvas.drawText("Match Theme", canvas.cursorX + 55, canvas.cursorY + 25, 12, style.accent, bold = true)
        canvas.addHit(canvas.cursorX, canvas.cursorY + 6, 194, 30) { p.applyTheme(p.theme) }

        canvas.beginCard(363, "HELD ITEM COLOR", 222)
        canvas.roundedBox(canvas.cursorX, canvas.cursorY, 194, 35, 7, p.tint, 255)
        canvas.roundedBox(canvas.cursorX + 5, canvas.cursorY + 5, 95, 25, 6, style.base, 220)
        canvas.drawText(ColorUtils.toHex(p.tint), canvas.cursorX + 14, canvas.cursorY + 22, 13, style.heading, bold = true)
        canvas.cursorY += 51

        for (i in 0 until 3) {
            val shift = 16 - i * 8
            val value = (p.tint ushr shift) and 255
            canvas.slider(rgbChannels[i], "$value", value, 0, 255) { next ->
                p.tint = (p.tint and (255 shl shift).inv()) or (next shl shift)
            }
        }

        for (palette in ThemePalette.entries) {
            val index = palette.ordinal
            val col = canvas.cursorX + index % 7 * 28
            val row = canvas.cursorY + 5 + index / 7 * 23
            canvas.roundedBox(col, row, 24, 18, 6, palette.itemTint, 255)
            if (p.tint == palette.itemTint) canvas.border(col, row, 24, 18, style.heading)
            canvas.addHit(col, row, 24, 18) { p.tint = palette.itemTint }
        }
    }

    private fun renderJumpAndSword(canvas: GuiCanvas) {
        val p = canvas.profile

        canvas.beginCard(148, "JUMP CIRCLE", 206)
        canvas.toggle("Jump Circle", p.ring) { p.ring = !p.ring }
        canvas.selector("Color", p.color, ringColors) { p.color = it }
        canvas.slider("Radius", "${p.radius / 10f} m", p.radius, 5, 35) { p.radius = it }
        canvas.slider("Duration", "${p.ticks * 50} ms", p.ticks, 8, 40) { p.ticks = it }
        canvas.slider("Glow", "${(p.density * 1.25).roundToInt()}%", p.density, 16, 80) { p.density = it }
        canvas.selector("Shape", p.shape, JumpShape.entries.map { it.displayName }) { p.shape = it }

        canvas.beginCard(363, "SWORD", 228)
        val swordMode = if (!p.sword) 2 else if (p.still) 1 else 0
        canvas.selector("Animation", swordMode, swordModes) { next ->
            p.sword = next != 2
            p.still = next == 1
        }
        canvas.selector("Trigger", p.trigger, swordTriggers) { p.trigger = it }
        canvas.slider("Angle", "${p.angle}°", p.angle, 30, 120) { p.angle = it }
        canvas.slider("Offset", "${p.offset}", p.offset, 0, 50) { p.offset = it }
        canvas.slider("Speed", canvas.formatRatio(p.speed), p.speed, 50, 200) { p.speed = it }
        canvas.selector("Motion", p.motion, SwordMotion.entries.map { it.displayName }) { p.motion = it }
        canvas.slider("Size", "${p.bladeSize}%", p.bladeSize, 50, 125) { p.bladeSize = it }
    }
}
