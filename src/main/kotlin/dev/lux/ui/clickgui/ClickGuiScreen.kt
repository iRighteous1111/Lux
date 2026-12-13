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
import dev.lux.ui.clickgui.popups.ColorPickerPopup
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
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ClickGuiScreen : Screen(Component.literal(Lux.MOD_NAME)) {
    private enum class PopupKind { NONE, SHADER, JUMP_SHAPE, COLOR }

    private val surface = BufferedImage(PANEL_WIDTH * 2, PANEL_HEIGHT * 2, BufferedImage.TYPE_INT_ARGB)
    private val hits = mutableListOf<HitRegion>()
    private val animator = UiAnimator()

    private var texture: DynamicTexture? = null
    private var left = 0
    private var top = 0
    private var panelWidth = PANEL_WIDTH
    private var panelHeight = PANEL_HEIGHT

    private var page = GuiPage.CHAMS
    private var searchFocused = false
    private var dragX = 0.0
    private var dragY = 0.0
    private var dragging = false
    private var activePopup = PopupKind.NONE
    private var popupAnchorX = 0
    private var popupAnchorY = 0
    private var activeColorSlot = 0
    private var dirty = true
    private var activeDrag: HitRegion? = null
    private var query = ""
    private var hoverX = -1
    private var hoverY = -1
    private var lastHoverX = -1
    private var lastHoverY = -1

    init {
        animator.trigger("screenOpen", 0.0, 1.0, speed = 15.0)
        animator.trigger("pageSlide", 0.0, 1.0, speed = 16.0)
    }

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

    private fun closePopups() {
        activePopup = PopupKind.NONE
    }

    private fun openColorPopup(slot: Int, anchorX: Int, anchorY: Int) {
        activeColorSlot = slot
        ColorPickerPopup.syncColor(selectedColorForSlot(slot))
        popupAnchorX = anchorX
        popupAnchorY = anchorY
        activePopup = PopupKind.COLOR
        animator.trigger("popupOpen", 0.0, 1.0, speed = 18.0)
    }

    private fun selectedColorForSlot(slot: Int): Int {
        val config = ConfigManager.config
        return when (slot) {
            1 -> config.chamsBackgroundColor
            2 -> config.chamsOutlineColor
            3 -> config.effectiveJumpColor()
            else -> config.chamsPrimaryColor
        }
    }

    private fun applyColorForSlot(slot: Int, rgb: Int) {
        val config = ConfigManager.config
        when (slot) {
            1 -> config.chamsBackgroundColor = rgb
            2 -> config.chamsOutlineColor = rgb
            3 -> {
                config.jumpColor = rgb
                config.jumpMatchChams = false
            }
            else -> config.chamsPrimaryColor = rgb
        }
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
        graphics.clip = RoundRectangle2D.Double(
            0.0,
            0.0,
            PANEL_WIDTH.toDouble(),
            PANEL_HEIGHT.toDouble(),
            CORNER_RADIUS,
            CORNER_RADIUS
        )

        val canvas = GuiCanvas(graphics, style, animator, query, hoverX, hoverY, hits)
        canvas.roundedBox(0, 0, PANEL_WIDTH, PANEL_HEIGHT, CORNER_RADIUS.toInt(), style.surface, 245)
        renderChrome(canvas)

        val pageAlpha = animator.track("pageSlide", 1.0, 16.0)
        val contentX = 164
        val contentY = 78 + ((1.0 - pageAlpha) * 8.0).roundToInt()
        val contentW = 420
        canvas.drawText(
            page.label,
            contentX,
            64 + ((1.0 - pageAlpha) * 6.0).roundToInt(),
            13f,
            style.heading,
            semibold = true,
            alpha = (pageAlpha * 255).roundToInt().coerceIn(0, 255)
        )

        when (page) {
            GuiPage.CHAMS -> CosmeticsPage.renderChams(
                canvas = canvas,
                config = config,
                contentX = contentX,
                contentY = contentY,
                contentW = contentW,
                onOpenShaderMenu = { ax, ay ->
                    popupAnchorX = ax
                    popupAnchorY = ay
                    activePopup = PopupKind.SHADER
                    animator.trigger("popupOpen", 0.0, 1.0, speed = 18.0)
                },
                onOpenColorPicker = ::openColorPopup
            )
            GuiPage.JUMP_CIRCLE -> CosmeticsPage.renderJumpCircle(
                canvas = canvas,
                config = config,
                contentX = contentX,
                contentY = contentY,
                contentW = contentW,
                onOpenShapeMenu = { ax, ay ->
                    popupAnchorX = ax
                    popupAnchorY = ay
                    activePopup = PopupKind.JUMP_SHAPE
                    animator.trigger("popupOpen", 0.0, 1.0, speed = 18.0)
                },
                onOpenColorPicker = ::openColorPopup
            )
            GuiPage.GUI -> GuiSettingsPage.render(canvas, config, contentX, contentY, contentW)
        }

        if (activePopup != PopupKind.NONE) {
            val popupProgress = animator.track("popupOpen", 1.0, 18.0)
            when (activePopup) {
                PopupKind.SHADER -> ShaderPopup.render(canvas, config, popupAnchorX, popupAnchorY, popupProgress) { selected ->
                    config.chamsShader = selected
                    closePopups()
                }
                PopupKind.JUMP_SHAPE -> JumpShapePopup.render(canvas, config, popupAnchorX, popupAnchorY, popupProgress) { selected ->
                    config.jumpShape = selected
                    closePopups()
                }
                PopupKind.COLOR -> ColorPickerPopup.render(
                    canvas = canvas,
                    anchorX = popupAnchorX,
                    anchorY = popupAnchorY,
                    currentColor = selectedColorForSlot(activeColorSlot),
                    popupProgress = popupProgress
                ) { rgb ->
                    applyColorForSlot(activeColorSlot, rgb)
                }
                PopupKind.NONE -> Unit
            }
        }

        canvas.border(0, 0, PANEL_WIDTH, PANEL_HEIGHT, CORNER_RADIUS.toInt(), style.borderBright, 160)
        graphics.dispose()
    }

    private fun renderChrome(canvas: GuiCanvas) {
        val style = canvas.style

        // Top header bar
        canvas.roundedBox(0, 0, PANEL_WIDTH, 38, 0, style.header, 250)
        canvas.roundedBox(0, 38, PANEL_WIDTH, 1, 0, style.border)
        canvas.roundedBox(14, 0, 26, 2, 1, style.accent)
        canvas.drawText(Lux.MOD_NAME, 14, 24, 15f, style.heading, semibold = true)

        // Search box in top-right
        val searchX = 434
        val searchY = 9
        val searchW = 152
        val searchH = 20
        val searchHover = canvas.animator.track(
            "hover:search",
            if (searchFocused || canvas.isHovered(searchX, searchY, searchW, searchH)) 1.0 else 0.0,
            18.0
        )
        canvas.roundedBox(searchX, searchY, searchW, searchH, 5, style.control)
        canvas.border(searchX, searchY, searchW, searchH, 5, ColorUtils.mix(style.border, style.borderBright, searchHover))
        canvas.drawNavIcon(3, searchX + 7, searchY + 4, style.muted)
        val searchLabel = when {
            searchFocused -> "$query|"
            query.isEmpty() -> "Search..."
            else -> query
        }
        canvas.drawText(searchLabel, searchX + 23, searchY + 13, 9.5f, if (query.isEmpty() && !searchFocused) style.muted else style.heading)
        canvas.addHit(searchX, searchY, searchW, searchH) { _, _ -> searchFocused = true }

        // Sidebar
        canvas.roundedBox(0, 39, 148, PANEL_HEIGHT - 39, 0, style.header, 160)
        canvas.roundedBox(148, 39, 1, PANEL_HEIGHT - 39, 0, style.border)

        val navPositions = intArrayOf(66, 94, 144)
        val activeTargetY = navPositions[page.ordinal].toDouble()
        val indicatorY = canvas.animator.track("sidebarY", activeTargetY, 20.0).roundToInt()
        canvas.roundedBox(8, indicatorY, 132, 24, 5, ColorUtils.mix(style.card, style.accent, 0.14), 235)
        canvas.border(8, indicatorY, 132, 24, 5, ColorUtils.mix(style.border, style.accent, 0.45))

        var lastGroup = ""
        for (entry in GuiPage.entries) {
            val i = entry.ordinal
            val y = navPositions[i]
            if (entry.group != lastGroup) {
                lastGroup = entry.group
                canvas.drawText(entry.group, 14, y - 8, 8f, style.muted, semibold = true)
            }
            val selected = page == entry
            val hover = canvas.animator.track(
                "hover:nav:$i",
                if (canvas.isHovered(8, y, 132, 24)) 1.0 else 0.0,
                18.0
            )
            val fg = if (selected) style.heading else ColorUtils.mix(style.muted, style.text, hover)
            val iconColor = if (selected) style.accent else ColorUtils.mix(style.muted, style.heading, hover * 0.7)
            canvas.drawNavIcon(i, 16, y + 6, iconColor)
            canvas.drawText(entry.label, 35, y + 15, 10f, fg, semibold = selected)
            canvas.addHit(8, y, 132, 24) { _, _ ->
                if (page != entry) {
                    page = entry
                    query = ""
                    closePopups()
                    animator.trigger("pageSlide", 0.0, 1.0, speed = 16.0)
                }
            }
        }

        // Minimal footer
        canvas.roundedBox(12, PANEL_HEIGHT - 36, 124, 1, 0, style.border)
        canvas.drawText(Minecraft.getInstance().user.name, 14, PANEL_HEIGHT - 20, 9.5f, style.text, semibold = true)
        canvas.drawText(
            if (ConfigManager.hasError) "Save failed" else "Lux v${Lux.MOD_VERSION}",
            14,
            PANEL_HEIGHT - 9,
            8.5f,
            if (ConfigManager.hasError) 0xff7070 else style.muted
        )
    }

    override fun extractRenderState(out: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        updateLayout()
        hoverX = ((mx - left) * PANEL_WIDTH / panelWidth)
        hoverY = ((my - top) * PANEL_HEIGHT / panelHeight)

        val animating = animator.step(System.nanoTime())
        val hoverMoved = hoverX != lastHoverX || hoverY != lastHoverY
        lastHoverX = hoverX
        lastHoverY = hoverY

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

        if (dirty || animating || hoverMoved) {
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

        val openProgress = animator.track("screenOpen", 1.0, 15.0)
        val openScale = 0.96 + 0.04 * openProgress
        val drawW = max(1, (panelWidth * openScale).roundToInt())
        val drawH = max(1, (panelHeight * openScale).roundToInt())
        val drawX = left + (panelWidth - drawW) / 2
        val drawY = top + (panelHeight - drawH) / 2

        out.blit(
            RenderPipelines.GUI_TEXTURED,
            PANEL_TEXTURE_ID,
            drawX,
            drawY,
            0f,
            0f,
            drawW,
            drawH,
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
                region.onInteract(x - region.x, y - region.y)
                if (region.isDraggable) activeDrag = region else ConfigManager.save()
                return true
            }
        }
        if (activePopup != PopupKind.NONE) {
            closePopups()
            return true
        }
        if (x in 0 until PANEL_WIDTH && y in 0 until 39) {
            dragging = true
            dragX = x * panelWidth / PANEL_WIDTH.toDouble()
            dragY = y * panelHeight / PANEL_HEIGHT.toDouble()
        }
        return true
    }

    override fun mouseDragged(e: MouseButtonEvent, a: Double, b: Double): Boolean {
        val dragRegion = activeDrag
        if (dragRegion != null) {
            val localX = ((e.x() - left) * PANEL_WIDTH / panelWidth).toInt() - dragRegion.x
            val localY = ((e.y() - top) * PANEL_HEIGHT / panelHeight).toInt() - dragRegion.y
            dragRegion.onInteract(localX, localY)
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
        if (dragging || activeDrag != null) {
            dragging = false
            activeDrag = null
            ConfigManager.save()
            return true
        }
        return false
    }

    override fun charTyped(e: CharacterEvent): Boolean {
        if (!searchFocused) return false
        if (query.length < 16) query += e.codepointAsString()
        dirty = true
        return true
    }

    private fun trimLastCodePoint(s: String): String =
        if (s.isEmpty()) s else s.substring(0, s.offsetByCodePoints(s.length, -1))

    override fun keyPressed(e: KeyEvent): Boolean {
        dirty = true
        if (e.isEscape) {
            if (activePopup != PopupKind.NONE) {
                closePopups()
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
