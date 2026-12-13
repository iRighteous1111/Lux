package dev.lux.config

import com.mojang.blaze3d.platform.InputConstants

class LuxConfig {
    @JvmField var schema = 3
    @JvmField var active = 0
    @JvmField var menuKey = InputConstants.KEY_RSHIFT
    @JvmField var profiles = Array(4) { Profile() }

    init {
        profiles[0].applyTheme(0)
        profiles[1].applyTheme(1)
        profiles[2].applyTheme(8)
        profiles[3].applyTheme(13)
    }

    fun current(): Profile = profiles[active]
}
