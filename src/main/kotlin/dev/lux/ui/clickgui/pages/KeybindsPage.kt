package dev.lux.ui.clickgui.pages

import dev.lux.config.LuxConfig
import dev.lux.ui.clickgui.GuiCanvas
import dev.lux.ui.clickgui.GuiStyle

object KeybindsPage {
    fun render(canvas: GuiCanvas, config: LuxConfig) {
        canvas.beginCard(148, "KEYBINDS", 54)
        val idx = GuiStyle.MENU_KEYS.indexOf(config.menuKey).coerceAtLeast(0)
        canvas.selector("Open Menu", idx, GuiStyle.MENU_KEY_NAMES) { next ->
            config.menuKey = GuiStyle.MENU_KEYS[next]
        }
    }
}
