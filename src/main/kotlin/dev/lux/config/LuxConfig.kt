package dev.lux.config

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.clickgui.pages.GuiPage

class LuxConfig {
    @JvmField var schema = 7
    @JvmField var menuKey = InputConstants.KEY_RSHIFT
    @JvmField var guiTheme = 0
    @JvmField var guiScale = 100
    @JvmField var guiPage = 0
    @JvmField var panelX = 50
    @JvmField var panelY = 50

    @JvmField var chams = true
    @JvmField var chamsShader = 0
    @JvmField var chamsCustomSource = ""
    @JvmField var chamsOpacity = 100
    @JvmField var chamsTextureBlend = 0
    @JvmField var chamsEffectStrength = 100
    @JvmField var chamsSpeed = 100
    @JvmField var chamsMotion = 100
    @JvmField var chamsOutline = true
    @JvmField var chamsAnimate = true
    @JvmField var chamsPrimaryColor = 0x22eed2
    @JvmField var chamsBackgroundColor = 0x070914
    @JvmField var chamsOutlineColor = 0x7efce8

    @JvmField var jumpCircle = true
    @JvmField var jumpShape = 0
    @JvmField var jumpRadius = 15
    @JvmField var jumpDurationTicks = 20
    @JvmField var jumpGlow = 65
    @JvmField var jumpMatchChams = false
    @JvmField var jumpColor = 0x51ff96

    fun effectiveJumpColor(): Int = if (jumpMatchChams) chamsPrimaryColor else jumpColor

    fun isValid(): Boolean =
        schema == 7
            && guiTheme in 0 until ThemePalette.entries.size
            && guiScale in 75..150
            && guiPage in 0 until GuiPage.entries.size
            && panelX in 0..100
            && panelY in 0..100
            && chamsShader in 0 until ChamsShader.entries.size
            && isValidCustomSource(chamsCustomSource)
            && chamsOpacity in 0..100
            && chamsTextureBlend in 0..100
            && chamsEffectStrength in 0..100
            && chamsSpeed in 0..300
            && chamsMotion in 0..300
            && chamsPrimaryColor in 0..0xffffff
            && chamsBackgroundColor in 0..0xffffff
            && chamsOutlineColor in 0..0xffffff
            && jumpShape in 0 until JumpShape.entries.size
            && jumpRadius in 5..35
            && jumpDurationTicks in 8..40
            && jumpGlow in 0..100
            && jumpColor in 0..0xffffff

    private fun isValidCustomSource(value: String): Boolean =
        value.length <= 256
            && !value.contains("..")
            && !value.contains('/')
            && !value.contains('\\')
            && (value.isEmpty() || value.startsWith("glsl:") || value.startsWith("media:"))
}
