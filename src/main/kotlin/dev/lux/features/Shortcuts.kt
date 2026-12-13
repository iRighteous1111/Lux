package dev.lux.features

import dev.lux.Lux
import dev.lux.config.ConfigManager
import dev.lux.config.LuxConfig
import dev.lux.config.Profile
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer

interface Shortcuts {
    val Shortcuts.mc: Minecraft get() = Lux.mc
    val Shortcuts.config: LuxConfig get() = ConfigManager.config
    val Shortcuts.profile: Profile get() = ConfigManager.currentProfile()
    val Shortcuts.player: LocalPlayer get() = requireNotNull(mc.player) { "Accessed player before it was loaded" }
    val Shortcuts.level: ClientLevel get() = requireNotNull(mc.level) { "Accessed level before world was loaded" }
}
