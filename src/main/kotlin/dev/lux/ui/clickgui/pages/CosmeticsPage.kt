package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.utils.ColorUtils

object CosmeticsPage {
    private val colorSlotLabels = listOf("Primary", "Background", "Outline")
    private val rgbChannels = listOf("Red", "Green", "Blue")

    fun render(
        canvas: GuiCanvas,
        config: LuxConfig,
        showChams: Boolean,
        colorSlot: Int,
        onSelectColorSlot: (Int) -> Unit,
        onOpenShaderMenu: (Int) -> Unit,
        onOpenJumpShapeMenu: (Int) -> Unit,
        onSwitchSubTab: (Boolean) -> Unit
    ) {
        if (showChams) renderChams(canvas, config, colorSlot, onSelectColorSlot, onOpenShaderMenu)
        else renderJumpCircle(canvas, config, onOpenJumpShapeMenu)

        val style = canvas.style
        for (i in 0 until 2) {
            val bx = 148 + 215 * i
            val selected = showChams == (i == 0)
            canvas.roundedBox(bx, 314, 211, 28, 9, if (selected) style.accent else style.field, if (selected) 48 else 210)
            canvas.drawText(
                if (i == 0) "Held Item Chams" else "Jump Circle",
                bx + if (i == 0) 52 else 68,
                332,
                13,
                if (selected) style.accent else style.heading,
                bold = true
            )
            canvas.addHit(bx, 314, 211, 28) { onSwitchSubTab(i == 0) }
        }
    }

    private fun renderChams(
        canvas: GuiCanvas,
        config: LuxConfig,
        colorSlot: Int,
        onSelectColorSlot: (Int) -> Unit,
        onOpenShaderMenu: (Int) -> Unit
    ) {
        val style = canvas.style

        canvas.beginCard(148, "HELD ITEM CHAMS", 240)
        canvas.toggle("Held Item Chams", config.chams) { config.chams = !config.chams }

        val shaderName = ChamsShader.entries[config.chamsShader].displayName
        if (canvas.matchesSearch("Shader $shaderName")) {
            canvas.drawSettingRow("Shader", "$shaderName  ›")
            val shaderTop = canvas.cursorY + 17
            canvas.addHit(canvas.cursorX, canvas.cursorY - 2, 196, 19) { onOpenShaderMenu(shaderTop) }
            canvas.cursorY += 20
        }

        canvas.slider("Opacity", "${config.chamsOpacity}%", config.chamsOpacity, 0, 100) {
            config.chamsOpacity = it
        }
        canvas.slider("Texture Blend", "${config.chamsTextureBlend}%", config.chamsTextureBlend, 0, 100) {
            config.chamsTextureBlend = it
        }
        canvas.slider("Effect Strength", "${config.chamsEffectStrength}%", config.chamsEffectStrength, 0, 100) {
            config.chamsEffectStrength = it
        }
        canvas.slider("Anim Speed", canvas.formatRatio(config.chamsSpeed), config.chamsSpeed, 0, 300) {
            config.chamsSpeed = it
        }
        canvas.slider("Motion Amount", "${config.chamsMotion}%", config.chamsMotion, 0, 300) {
            config.chamsMotion = it
        }
        canvas.toggle("Outline", config.chamsOutline) { config.chamsOutline = !config.chamsOutline }
        canvas.toggle("Animate Shader", config.chamsAnimate) { config.chamsAnimate = !config.chamsAnimate }

        canvas.beginCard(363, "COLORS", 240)
        for (i in colorSlotLabels.indices) {
            val sx = canvas.cursorX + i * 66
            val active = colorSlot == i
            canvas.roundedBox(sx, canvas.cursorY, 62, 20, 6, if (active) style.accent else style.base, if (active) 48 else 210)
            if (active) canvas.border(sx, canvas.cursorY, 62, 20, style.accent)
            val label = colorSlotLabels[i]
            val textOffset = when (i) {
                0 -> 12
                1 -> 3
                else -> 13
            }
            canvas.drawText(label, sx + textOffset, canvas.cursorY + 14, 10, if (active) style.accent else style.heading, bold = active)
            canvas.addHit(sx, canvas.cursorY, 62, 20) { onSelectColorSlot(i) }
        }
        canvas.cursorY += 26

        val selectedColor = when (colorSlot) {
            1 -> config.chamsBackgroundColor
            2 -> config.chamsOutlineColor
            else -> config.chamsPrimaryColor
        }
        val setSelectedColor: (Int) -> Unit = { rgb ->
            when (colorSlot) {
                1 -> config.chamsBackgroundColor = rgb
                2 -> config.chamsOutlineColor = rgb
                else -> config.chamsPrimaryColor = rgb
            }
        }

        renderColorPicker(canvas, selectedColor, previewHeight = 30, previewGap = 36, setSelectedColor)
    }

    private fun renderJumpCircle(
        canvas: GuiCanvas,
        config: LuxConfig,
        onOpenJumpShapeMenu: (Int) -> Unit
    ) {
        canvas.beginCard(148, "JUMP CIRCLE", 240)
        canvas.toggle("Jump Circle", config.jumpCircle) { config.jumpCircle = !config.jumpCircle }

        val shapeName = JumpShape.byIndex(config.jumpShape).displayName
        if (canvas.matchesSearch("Shape $shapeName")) {
            canvas.drawSettingRow("Shape", "$shapeName  ›")
            val shapeTop = canvas.cursorY + 17
            canvas.addHit(canvas.cursorX, canvas.cursorY - 2, 196, 19) { onOpenJumpShapeMenu(shapeTop) }
            canvas.cursorY += 20
        }
        canvas.slider("Radius", "${config.jumpRadius / 10f} m", config.jumpRadius, 5, 35) {
            config.jumpRadius = it
        }
        canvas.slider("Duration", "${config.jumpDurationTicks * 50} ms", config.jumpDurationTicks, 8, 40) {
            config.jumpDurationTicks = it
        }
        canvas.slider("Glow", "${config.jumpGlow}%", config.jumpGlow, 0, 100) {
            config.jumpGlow = it
        }
        canvas.toggle("Match Chams", config.jumpMatchChams) {
            config.jumpMatchChams = !config.jumpMatchChams
        }

        canvas.beginCard(363, "JUMP COLOR", 240)
        renderColorPicker(canvas, config.effectiveJumpColor(), previewHeight = 35, previewGap = 51) { rgb ->
            config.jumpColor = rgb
            config.jumpMatchChams = false
        }
    }

    private fun renderColorPicker(
        canvas: GuiCanvas,
        currentColor: Int,
        previewHeight: Int,
        previewGap: Int,
        onChange: (Int) -> Unit
    ) {
        val style = canvas.style
        canvas.roundedBox(canvas.cursorX, canvas.cursorY, 194, previewHeight, 7, currentColor, 255)
        val innerHeight = previewHeight - 10
        canvas.roundedBox(canvas.cursorX + 5, canvas.cursorY + 5, 95, innerHeight, 6, style.base, 220)
        canvas.drawText(
            ColorUtils.toHex(currentColor),
            canvas.cursorX + 14,
            canvas.cursorY + 5 + innerHeight / 2 + 4,
            13,
            style.heading,
            bold = true
        )
        canvas.cursorY += previewGap

        for (i in 0 until 3) {
            val shift = 16 - i * 8
            val value = (currentColor ushr shift) and 255
            canvas.slider(rgbChannels[i], "$value", value, 0, 255) { next ->
                onChange((currentColor and (255 shl shift).inv()) or (next shl shift))
            }
        }

        for (palette in ThemePalette.entries) {
            val index = palette.ordinal
            val col = canvas.cursorX + index % 7 * 28
            val row = canvas.cursorY + 5 + index / 7 * 23
            canvas.roundedBox(col, row, 24, 18, 6, palette.itemTint, 255)
            if (currentColor == palette.itemTint) canvas.border(col, row, 24, 18, style.heading)
            canvas.addHit(col, row, 24, 18) { onChange(palette.itemTint) }
        }
    }
}
