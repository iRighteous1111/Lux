package dev.lux.ui.clickgui

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.Lux
import dev.lux.config.ConfigManager
import dev.lux.features.impl.cosmetics.chams.ChamsCustomRegistry
import dev.lux.ui.clickgui.GuiStyle.Companion.HEADER_HEIGHT
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_HEIGHT
import dev.lux.ui.clickgui.GuiStyle.Companion.PANEL_WIDTH
import dev.lux.ui.clickgui.GuiStyle.Companion.SIDEBAR_WIDTH
import dev.lux.ui.clickgui.pages.CosmeticsPage
import dev.lux.ui.clickgui.pages.GuiPage
import dev.lux.ui.clickgui.pages.GuiSettingsPage
import dev.lux.ui.clickgui.popups.ColorPickerPopup
import dev.lux.ui.clickgui.popups.JumpShapePopup
import dev.lux.ui.clickgui.popups.ShaderPopup
import dev.lux.ui.utils.Resolution
import dev.lux.ui.utils.UiAnimator
import dev.lux.utils.ColorUtils
import dev.lux.utils.render.Render2D.drawBorder
import dev.lux.utils.render.Render2D.drawRoundedRect
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import kotlin.math.max
import kotlin.math.roundToInt

class ClickGuiScreen : Screen(Component.literal(Lux.MOD_NAME)) {
    private enum class PopupKind { NONE, SHADER, JUMP_SHAPE, COLOR }

    private val hits = mutableListOf<HitRegion>()
    private val animator = UiAnimator()

    private var panelX = 0f
    private var panelY = 0f
    private var page = GuiPage.entries[ConfigManager.config.guiPage.coerceIn(0, GuiPage.entries.lastIndex)]
    private var currentUiScale = ConfigManager.config.guiScale / 100f
    private var lockedDragScale: Float? = null
    private var searchFocused = false
    private var dragging = false
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var activePopup = PopupKind.NONE
    private var popupAnchorX = 0f
    private var popupAnchorY = 0f
    private var activeColorSlot = 0
    private var activeDrag: HitRegion? = null
    private var shaderPopupScroll = 0
    private var query = ""

    init {
        animator.trigger("screenOpen", 0.0, 1.0, speed = 18.0)
        animator.trigger("pageSlide", 0.0, 1.0, speed = 20.0)
    }

    override fun extractBackground(out: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {}

    override fun isPauseScreen(): Boolean = false

    private fun updatePanelPosition() {
        if (dragging) return
        val config = ConfigManager.config
        val maxX = max(0f, Resolution.width - PANEL_WIDTH)
        val maxY = max(0f, Resolution.height - PANEL_HEIGHT)
        panelX = maxX * config.panelX / 100f
        panelY = maxY * config.panelY / 100f
    }

    private fun openColorPopup(slot: Int, anchorX: Float, anchorY: Float) {
        activeColorSlot = slot
        ColorPickerPopup.syncColor(selectedColorForSlot(slot))
        popupAnchorX = anchorX
        popupAnchorY = anchorY
        activePopup = PopupKind.COLOR
        animator.trigger("popupOpen", 0.0, 1.0, speed = 22.0)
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

    override fun extractRenderState(out: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        animator.step(System.nanoTime())
        val targetScale = (lockedDragScale ?: (ConfigManager.config.guiScale / 100f)).toDouble()
        currentUiScale = animator.track("guiScale", targetScale, 16.0).toFloat()
        Resolution.push(out, currentUiScale)
        updatePanelPosition()

        val mouseX = Resolution.getMouseX(mx.toDouble()) - panelX
        val mouseY = Resolution.getMouseY(my.toDouble()) - panelY
        val openProgress = animator.track("screenOpen", 1.0, 18.0).toFloat()
        val openScale = 0.96f + 0.04f * openProgress

        out.pose().pushMatrix()
        out.pose().translate(panelX + PANEL_WIDTH * 0.5f, panelY + PANEL_HEIGHT * 0.5f)
        out.pose().scale(openScale, openScale)
        out.pose().translate(-PANEL_WIDTH * 0.5f, -PANEL_HEIGHT * 0.5f)

        hits.clear()
        val config = ConfigManager.config
        val style = GuiStyle.fromConfig(config)
        val canvas = GuiCanvas(out, style, animator, query, mouseX, mouseY, hits)

        out.drawRoundedRect(0f, 0f, PANEL_WIDTH, PANEL_HEIGHT, 6f, canvas.argb(style.surface, 244))
        GuiChrome.render(
            canvas = canvas,
            activePage = page,
            searchFocused = searchFocused,
            onFocusSearch = { searchFocused = true },
            onSelectPage = { next ->
                if (page != next) {
                    page = next
                    ConfigManager.config.guiPage = next.ordinal
                    ConfigManager.save()
                    query = ""
                    activePopup = PopupKind.NONE
                    animator.trigger("pageSlide", 0.0, 1.0, speed = 20.0)
                }
            }
        )

        val pageAlpha = animator.track("pageSlide", 1.0, 20.0)
        val contentX = SIDEBAR_WIDTH + 14f
        val contentY = 66f + ((1.0 - pageAlpha) * 6.0).toFloat()
        val contentW = PANEL_WIDTH - contentX - 14f
        GuiChrome.drawPageTitle(canvas, page.label, contentX, pageAlpha)

        when (page) {
            GuiPage.CHAMS -> CosmeticsPage.renderChams(
                canvas = canvas,
                config = config,
                contentX = contentX,
                contentY = contentY,
                contentW = contentW,
                onOpenShaderMenu = { ax, ay ->
                    ChamsCustomRegistry.scan()
                    shaderPopupScroll = 0
                    popupAnchorX = ax
                    popupAnchorY = ay
                    activePopup = PopupKind.SHADER
                    animator.trigger("popupOpen", 0.0, 1.0, speed = 22.0)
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
                    animator.trigger("popupOpen", 0.0, 1.0, speed = 22.0)
                },
                onOpenColorPicker = ::openColorPopup
            )
            GuiPage.GUI -> GuiSettingsPage.render(canvas, config, contentX, contentY, contentW)
        }

        if (activePopup != PopupKind.NONE) {
            val popupProgress = animator.track("popupOpen", 1.0, 22.0)
            when (activePopup) {
                PopupKind.SHADER -> ShaderPopup.render(
                    canvas = canvas,
                    config = config,
                    anchorX = popupAnchorX,
                    anchorY = popupAnchorY,
                    popupProgress = popupProgress,
                    scrollOffset = shaderPopupScroll,
                    onSelectBuiltIn = { selected ->
                        config.chamsShader = selected
                        config.chamsCustomSource = ""
                        activePopup = PopupKind.NONE
                    },
                    onSelectCustom = { sourceId ->
                        config.chamsCustomSource = sourceId
                        activePopup = PopupKind.NONE
                    },
                    onOpenFolder = { ChamsCustomRegistry.openFolder() },
                    onReload = {
                        ChamsCustomRegistry.reload()
                        shaderPopupScroll = 0
                    }
                )
                PopupKind.JUMP_SHAPE -> JumpShapePopup.render(canvas, config, popupAnchorX, popupAnchorY, popupProgress) { selected ->
                    config.jumpShape = selected
                    activePopup = PopupKind.NONE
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

        out.drawBorder(0f, 0f, PANEL_WIDTH, PANEL_HEIGHT, ColorUtils.withAlpha(style.borderBright, 170))
        out.pose().popMatrix()
        Resolution.pop(out)
    }

    override fun mouseClicked(e: MouseButtonEvent, twice: Boolean): Boolean {
        if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false
        Resolution.refresh(currentUiScale)
        updatePanelPosition()
        val localX = Resolution.getMouseX(e.x()) - panelX
        val localY = Resolution.getMouseY(e.y()) - panelY
        return clickAt(localX, localY)
    }

    fun clickAt(x: Int, y: Int): Boolean = clickAt(x.toFloat(), y.toFloat())

    private fun clickAt(x: Float, y: Float): Boolean {
        searchFocused = false
        for (region in hits) {
            if (region.contains(x, y)) {
                region.onInteract(x - region.x, y - region.y)
                if (region.isDraggable) {
                    activeDrag = region
                    lockedDragScale = currentUiScale
                } else {
                    ConfigManager.save()
                }
                return true
            }
        }
        if (activePopup != PopupKind.NONE) {
            activePopup = PopupKind.NONE
            return true
        }
        if (x in 0f..PANEL_WIDTH && y in 0f..HEADER_HEIGHT) {
            dragging = true
            dragOffsetX = x
            dragOffsetY = y
        }
        return true
    }

    override fun mouseDragged(e: MouseButtonEvent, a: Double, b: Double): Boolean {
        Resolution.refresh(currentUiScale)
        val mouseX = Resolution.getMouseX(e.x())
        val mouseY = Resolution.getMouseY(e.y())
        val dragRegion = activeDrag
        if (dragRegion != null) {
            dragRegion.onInteract(mouseX - panelX - dragRegion.x, mouseY - panelY - dragRegion.y)
            return true
        }
        if (!dragging) return false
        val maxX = max(1f, Resolution.width - PANEL_WIDTH)
        val maxY = max(1f, Resolution.height - PANEL_HEIGHT)
        panelX = (mouseX - dragOffsetX).coerceIn(0f, maxX)
        panelY = (mouseY - dragOffsetY).coerceIn(0f, maxY)
        ConfigManager.config.panelX = (100f * panelX / maxX).roundToInt().coerceIn(0, 100)
        ConfigManager.config.panelY = (100f * panelY / maxY).roundToInt().coerceIn(0, 100)
        return true
    }

    override fun mouseReleased(e: MouseButtonEvent): Boolean {
        if (dragging || activeDrag != null) {
            dragging = false
            activeDrag = null
            lockedDragScale = null
            ConfigManager.save()
            return true
        }
        return false
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (activePopup == PopupKind.SHADER) {
            val delta = if (scrollY > 0.0) -1 else if (scrollY < 0.0) 1 else 0
            if (delta != 0) {
                shaderPopupScroll = (shaderPopupScroll + delta).coerceIn(0, ShaderPopup.maxScroll())
                return true
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
    }

    override fun charTyped(e: CharacterEvent): Boolean {
        if (!searchFocused) return false
        if (query.length < 16) query += e.codepointAsString()
        return true
    }

    private fun trimLastCodePoint(s: String): String =
        if (s.isEmpty()) s else s.substring(0, s.offsetByCodePoints(s.length, -1))

    override fun keyPressed(e: KeyEvent): Boolean {
        if (e.isEscape) {
            if (activePopup != PopupKind.NONE) {
                activePopup = PopupKind.NONE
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
}
