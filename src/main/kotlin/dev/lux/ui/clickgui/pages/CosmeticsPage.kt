package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.features.impl.cosmetics.chams.ChamsCustomRegistry
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.clickgui.GuiCanvas

object CosmeticsPage {
    fun renderChams(
        canvas: GuiCanvas,
        config: LuxConfig,
        contentX: Float,
        contentY: Float,
        contentW: Float,
        onOpenShaderMenu: (Float, Float) -> Unit,
        onOpenColorPicker: (Int, Float, Float) -> Unit
    ) {
        canvas.beginSection(contentX, contentY, contentW, 218f, "Held Item Chams")
        canvas.toggle("chams_enabled", "Enabled", config.chams) { config.chams = !config.chams }

        val rawName = ChamsCustomRegistry.displayNameFor(config)
        val shaderName = if (rawName.length > 17) rawName.take(16) + "…" else rawName
        canvas.dropdown("chams_shader", "Held Item Shader", shaderName) { ax, ay ->
            onOpenShaderMenu(ax, ay)
        }

        canvas.slider("chams_opacity", "Opacity", "${config.chamsOpacity}%", config.chamsOpacity, 0, 100) {
            config.chamsOpacity = it
        }
        canvas.slider("chams_blend", "Texture Blend", "${config.chamsTextureBlend}%", config.chamsTextureBlend, 0, 100) {
            config.chamsTextureBlend = it
        }
        canvas.slider("chams_strength", "Effect Strength", "${config.chamsEffectStrength}%", config.chamsEffectStrength, 0, 100) {
            config.chamsEffectStrength = it
        }
        canvas.slider("chams_speed", "Animation Speed", canvas.formatRatio(config.chamsSpeed), config.chamsSpeed, 0, 300) {
            config.chamsSpeed = it
        }
        canvas.slider("chams_motion", "Motion Amount", "${config.chamsMotion}%", config.chamsMotion, 0, 300) {
            config.chamsMotion = it
        }
        canvas.toggle("chams_outline", "Outline", config.chamsOutline) { config.chamsOutline = !config.chamsOutline }
        canvas.toggle("chams_animate", "Animate Shader", config.chamsAnimate) { config.chamsAnimate = !config.chamsAnimate }

        canvas.beginSection(contentX, contentY + 224f, contentW, 48f, "Colors")
        val pillW = 120f
        val gap = 7f
        val baseY = contentY + 247f
        canvas.colorPill("chams_primary", "Primary", config.chamsPrimaryColor, canvas.cursorX, baseY, pillW) { ax, ay ->
            onOpenColorPicker(0, ax, ay)
        }
        canvas.colorPill("chams_bg", "BG", config.chamsBackgroundColor, canvas.cursorX + pillW + gap, baseY, pillW) { ax, ay ->
            onOpenColorPicker(1, ax, ay)
        }
        canvas.colorPill("chams_outline_col", "Outline", config.chamsOutlineColor, canvas.cursorX + (pillW + gap) * 2f, baseY, pillW) { ax, ay ->
            onOpenColorPicker(2, ax, ay)
        }
    }

    fun renderJumpCircle(
        canvas: GuiCanvas,
        config: LuxConfig,
        contentX: Float,
        contentY: Float,
        contentW: Float,
        onOpenShapeMenu: (Float, Float) -> Unit,
        onOpenColorPicker: (Int, Float, Float) -> Unit
    ) {
        canvas.beginSection(contentX, contentY, contentW, 180f, "Jump Circle")
        canvas.toggle("jump_enabled", "Enabled", config.jumpCircle) { config.jumpCircle = !config.jumpCircle }

        val shapeName = JumpShape.byIndex(config.jumpShape).displayName
        canvas.dropdown("jump_shape", "Shape", shapeName) { ax, ay ->
            onOpenShapeMenu(ax, ay)
        }

        canvas.slider("jump_radius", "Radius", "${config.jumpRadius / 10f}m", config.jumpRadius, 5, 35) {
            config.jumpRadius = it
        }
        canvas.slider("jump_duration", "Duration", "${config.jumpDurationTicks * 50}ms", config.jumpDurationTicks, 8, 40) {
            config.jumpDurationTicks = it
        }
        canvas.slider("jump_glow", "Glow", "${config.jumpGlow}%", config.jumpGlow, 0, 100) {
            config.jumpGlow = it
        }
        canvas.toggle("jump_match", "Match Chams Color", config.jumpMatchChams) {
            config.jumpMatchChams = !config.jumpMatchChams
        }
        canvas.colorRow("jump_color", "Jump Color", config.effectiveJumpColor()) { ax, ay ->
            onOpenColorPicker(3, ax, ay)
        }
    }
}
