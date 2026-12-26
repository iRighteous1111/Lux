package dev.lux.ui.utils

import dev.lux.Lux.mc
import dev.lux.ui.clickgui.GuiStyle
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.min

object Resolution {
    private const val REFERENCE_WIDTH = 960f
    private const val REFERENCE_HEIGHT = 540f

    var scale = 1f
        private set

    var width = REFERENCE_WIDTH
        private set

    var height = REFERENCE_HEIGHT
        private set

    fun refresh(userScale: Float = 1f) {
        val guiWidth = mc.window.guiScaledWidth.toFloat()
        val guiHeight = mc.window.guiScaledHeight.toFloat()
        val baseScale = min(guiWidth / REFERENCE_WIDTH, guiHeight / REFERENCE_HEIGHT)
        val maxFit = min(guiWidth / (GuiStyle.PANEL_WIDTH + 16f), guiHeight / (GuiStyle.PANEL_HEIGHT + 16f))
        scale = min(baseScale * userScale, maxFit).coerceAtLeast(0.25f)
        width = guiWidth / scale
        height = guiHeight / scale
    }

    fun push(ctx: GuiGraphicsExtractor, userScale: Float = 1f) {
        refresh(userScale)
        ctx.pose().pushMatrix()
        ctx.pose().scale(scale, scale)
    }

    fun pop(ctx: GuiGraphicsExtractor) {
        ctx.pose().popMatrix()
    }

    fun getMouseX(vanillaX: Double): Float = (vanillaX / scale).toFloat()

    fun getMouseY(vanillaY: Double): Float = (vanillaY / scale).toFloat()
}
