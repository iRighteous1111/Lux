package dev.lux.ui.clickgui

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.textures.FilterMode
import dev.lux.Lux
import dev.lux.config.ConfigManager
import dev.lux.ui.clickgui.GuiStyle.Companion.CORNER_RADIUS
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_HEIGHT
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_WIDTH
import dev.lux.ui.clickgui.pages.CosmeticsPage
import dev.lux.ui.clickgui.pages.GuiPage
import dev.lux.ui.clickgui.pages.GuiSettingsPage
import dev.lux.ui.clickgui.popups.JumpShapePopup
import dev.lux.ui.clickgui.popups.ShaderPopup
import dev.lux.utils.ColorUtils
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import org.lwjgl.system.MemoryUtil
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ClickGuiScreen : Screen(Component.literal(Lux.MOD_NAME)) {
    private val surface = BufferedImage(PANEL_WIDTH * 2, PANEL_HEIGHT * 2, BufferedImage.TYPE_INT_ARGB)
    private val hits = mutableListOf<HitRegion>()

    private var texture: DynamicTexture? = null
    private var left = 0
    private var top = 0
    private var panelWidth = PANEL_WIDTH
    private var panelHeight = PANEL_HEIGHT

    private var page = GuiPage.COSMETICS
    private var showChams = true
    private var colorSlot = 0
    private var searchFocused = false
    private var dragX = 0.0
    private var dragY = 0.0
    private var dragging = false
    private var shaderMenu = false
    private var shapeMenu = false
    private var popupTop = 0
    private var dirty = true
    private var activeSlider: HitRegion? = null
    private var query = ""

    override fun extractBackground(out: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {}

    override fun isPauseScreen(): Boolean = false

    private fun updateLayout() {
        val config = ConfigManager.config
        val scale = min(
            min((width - 2.0) / PANEL_WIDTH, (height - 2.0) / PANEL_HEIGHT),
            min(width / 1024.0, height / 640.0)
        )
        panelWidth = max(1, (PANEL_WIDTH * scale).roundToInt())
        panelHeight = max(1, (PANEL_HEIGHT * scale).roundToInt())
        left = (width - panelWidth) * config.panelX / 100
        top = (height - panelHeight) * config.panelY / 100
    }

    private fun paintSurface() {
        hits.clear()
        val config = ConfigManager.config
        val style = GuiStyle.fromConfig(config)
        val graphics = surface.createGraphics()
        graphics.scale(2.0, 2.0)
        graphics.composite = AlphaComposite.Clear
        graphics.fillRect(0, 0, PANEL_WIDTH, PANEL_HEIGHT)
        graphics.composite = AlphaComposite.SrcOver
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        graphics.clip = RoundRectangle2D.Double(
            0.0,
            0.0,
            PANEL_WIDTH.toDouble(),
            PANEL_HEIGHT.toDouble(),
            CORNER_RADIUS,
            CORNER_RADIUS
        )
        graphics.paint = GradientPaint(
            0f,
            0f,
            Color(ColorUtils.mix(style.base, style.accent, 0.12) or (0xe2 shl 24), true),
            0f,
            PANEL_HEIGHT.toFloat(),
            Color(style.base or (0xf5 shl 24), true)
        )
        graphics.fillRect(0, 0, PANEL_WIDTH, PANEL_HEIGHT)

        val canvas = GuiCanvas(graphics, style, query, hits)
        renderChrome(canvas)

        when (page) {
            GuiPage.COSMETICS -> CosmeticsPage.render(
                canvas = canvas,
                config = config,
                showChams = showChams,
                colorSlot = colorSlot,
                onSelectColorSlot = { colorSlot = it },
                onOpenShaderMenu = { topY ->
                    popupTop = topY
                    shaderMenu = true
                    shapeMenu = false
                },
                onOpenJumpShapeMenu = { topY ->
                    popupTop = topY
                    shapeMenu = true
                    shaderMenu = false
                },
                onSwitchSubTab = { chamsTab ->
                    showChams = chamsTab
                    query = ""
                }
            )
            GuiPage.GUI -> GuiSettingsPage.render(canvas, config)
        }

        if (shaderMenu) {
            ShaderPopup.render(canvas, config, popupTop) { selectedShader ->
                config.chamsShader = selectedShader
                shaderMenu = false
            }
        } else if (shapeMenu) {
            JumpShapePopup.render(canvas, config, popupTop) { selectedShape ->
                config.jumpShape = selectedShape
                shapeMenu = false
            }
        }

        graphics.dispose()
    }

    private fun renderChrome(canvas: GuiCanvas) {
        val style = canvas.style

        canvas.roundedBox(0, 0, 135, PANEL_HEIGHT, 0, 0x040411, 100)
        canvas.roundedBox(134, 0, 1, PANEL_HEIGHT, 0, 0xffffff, 20)
        canvas.drawText(Lux.MOD_NAME, 11, 31, 21, style.accent, bold = true)
        canvas.roundedBox(10, 45, 115, 1, 0, style.accent, 40)
        canvas.drawText("COMMON", 10, 69, 9, style.muted, bold = true)

        for (entry in GuiPage.entries) {
            val i = entry.ordinal
            val y = 79 + i * 29
            val active = page == entry
            if (active) {
                canvas.roundedBox(9, y, 118, 25, 6, style.accent, 21)
                canvas.border(9, y, 118, 25, ColorUtils.mix(style.base, style.accent, 0.28))
            }
            canvas.drawIcon(i, 17, y + 6, if (active) style.accent else style.muted)
            canvas.drawText(entry.label, 37, y + 17, 13, if (active) style.heading else style.muted, bold = true)
            canvas.addHit(9, y, 118, 25) {
                page = entry
                query = ""
            }
        }

        canvas.roundedBox(10, 324, 115, 1, 0, style.accent, 40)
        canvas.roundedBox(10, 331, 21, 21, 5, style.accent, 255)
        canvas.roundedBox(12, 338, 17, 8, 2, style.base, 255)
        canvas.roundedBox(15, 340, 3, 3, 0, style.accent, 255)
        canvas.roundedBox(23, 340, 3, 3, 0, style.accent, 255)
        canvas.drawText(Minecraft.getInstance().user.name, 36, 340, 10, style.heading, bold = true)
        canvas.drawText(
            if (ConfigManager.hasError) "Save failed" else "v${Lux.MOD_VERSION}",
            36,
            351,
            9,
            if (ConfigManager.hasError) 0xff7070 else style.muted,
            bold = false
        )

        canvas.roundedBox(426, 12, 148, 22, 6, style.base, 195)
        canvas.drawIcon(2, 434, 18, style.muted)
        val searchLabel = when {
            searchFocused -> "$query|"
            query.isEmpty() -> "Search..."
            else -> query
        }
        canvas.drawText(searchLabel, 449, 27, 12, style.muted, bold = true)
        canvas.addHit(426, 12, 148, 22) { searchFocused = true }
    }

    override fun extractRenderState(out: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        updateLayout()
        var currentTexture = texture
        if (currentTexture == null) {
            currentTexture = object : DynamicTexture(Lux.MOD_NAME, PANEL_WIDTH * 2, PANEL_HEIGHT * 2, true) {
                init {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
                }
            }
            texture = currentTexture
            Minecraft.getInstance().textureManager.register(PANEL_TEXTURE_ID, currentTexture)
            dirty = true
        }

        if (dirty) {
            paintSurface()
            val pixels = (surface.raster.dataBuffer as DataBufferInt).data
            val target = MemoryUtil.memIntBuffer(currentTexture.pixels.pointer, pixels.size)
            for (i in pixels.indices) {
                val c = pixels[i]
                target.put(i, (c and 0xff00ff00.toInt()) or ((c and 0xff) shl 16) or ((c ushr 16) and 0xff))
            }
            currentTexture.upload()
            dirty = false
        }

        out.blit(
            RenderPipelines.GUI_TEXTURED,
            PANEL_TEXTURE_ID,
            left,
            top,
            0f,
            0f,
            panelWidth,
            panelHeight,
            PANEL_WIDTH * 2,
            PANEL_HEIGHT * 2,
            PANEL_WIDTH * 2,
            PANEL_HEIGHT * 2
        )
    }

    override fun removed() {
        if (texture != null) {
            Minecraft.getInstance().textureManager.release(PANEL_TEXTURE_ID)
            texture = null
        }
        super.removed()
    }

    override fun mouseClicked(e: MouseButtonEvent, twice: Boolean): Boolean {
        if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false
        return clickAt(
            ((e.x() - left) * PANEL_WIDTH / panelWidth).toInt(),
            ((e.y() - top) * PANEL_HEIGHT / panelHeight).toInt()
        )
    }

    fun clickAt(x: Int, y: Int): Boolean {
        dirty = true
        searchFocused = false
        for (region in hits) {
            if (x >= region.x && y >= region.y && x < region.x + region.width && y < region.y + region.height) {
                region.onInteract(x - region.x)
                if (region.isSlider) activeSlider = region else ConfigManager.save()
                return true
            }
        }
        if (shaderMenu || shapeMenu) {
            shaderMenu = false
            shapeMenu = false
            return true
        }
        if (x in 0 until PANEL_WIDTH && y in 0 until 45) {
            dragging = true
            dragX = x * panelWidth / PANEL_WIDTH.toDouble()
            dragY = y * panelHeight / PANEL_HEIGHT.toDouble()
        }
        return true
    }

    override fun mouseDragged(e: MouseButtonEvent, a: Double, b: Double): Boolean {
        val slider = activeSlider
        if (slider != null) {
            slider.onInteract(((e.x() - left) * PANEL_WIDTH / panelWidth).toInt() - slider.x)
            dirty = true
            return true
        }
        if (!dragging) return false
        val config = ConfigManager.config
        config.panelX = Math.round(100.0 * (e.x() - dragX) / max(1, width - panelWidth)).toInt().coerceIn(0, 100)
        config.panelY = Math.round(100.0 * (e.y() - dragY) / max(1, height - panelHeight)).toInt().coerceIn(0, 100)
        return true
    }

    override fun mouseReleased(e: MouseButtonEvent): Boolean {
        if (dragging || activeSlider != null) {
            dragging = false
            activeSlider = null
            ConfigManager.save()
            return true
        }
        return false
    }

    override fun charTyped(e: CharacterEvent): Boolean {
        if (!searchFocused) return false
        if (query.length < 12) query += e.codepointAsString()
        dirty = true
        return true
    }

    private fun trimLastCodePoint(s: String): String =
        if (s.isEmpty()) s else s.substring(0, s.offsetByCodePoints(s.length, -1))

    override fun keyPressed(e: KeyEvent): Boolean {
        dirty = true
        if (e.isEscape) {
            if (shaderMenu || shapeMenu) {
                shaderMenu = false
                shapeMenu = false
                searchFocused = false
            } else {
                onClose()
            }
            return true
        }
        if (e.key() == InputConstants.KEY_BACKSPACE && searchFocused) {
            query = trimLastCodePoint(query)
        }
        return searchFocused || super.keyPressed(e)
    }

    override fun onClose() {
        ConfigManager.save()
        super.onClose()
    }

    companion object {
        private val PANEL_TEXTURE_ID = Identifier.fromNamespaceAndPath(Lux.MOD_ID, "panel")
    }
}
