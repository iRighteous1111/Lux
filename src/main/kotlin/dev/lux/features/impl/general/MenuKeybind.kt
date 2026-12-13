package dev.lux.features.impl.general

import com.mojang.blaze3d.platform.InputConstants
import dev.lux.event.impl.ClientTickEvent
import dev.lux.features.Feature
import dev.lux.ui.clickgui.ClickGuiScreen

object MenuKeybind : Feature("Opens the Lux ClickGUI menu.") {
    private var menuDown = false
    private var pendingOpen = false

    fun openNextTick() {
        pendingOpen = true
    }

    override fun init() {
        register<ClientTickEvent> {
            if (pendingOpen && mc.player != null) {
                pendingOpen = false
                mc.gui.setScreen(ClickGuiScreen())
            }

            val down = InputConstants.isKeyDown(config.menuKey)
            if (down && !menuDown && mc.player != null && mc.gui.screen() == null) {
                mc.gui.setScreen(ClickGuiScreen())
            }
            menuDown = down
        }
    }
}
