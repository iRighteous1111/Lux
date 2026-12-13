package dev.lux.ui.clickgui.popups

import dev.lux.config.ConfigManager
import dev.lux.config.LuxConfig
import dev.lux.config.Profile
import dev.lux.ui.clickgui.GuiCanvas
import net.minecraft.client.Minecraft
import java.awt.Color
import java.util.Locale

object ConfigPopup {
    fun render(
        canvas: GuiCanvas,
        config: LuxConfig,
        filter: String,
        filterFocused: Boolean,
        notice: String,
        onFocusFilter: () -> Unit,
        onNotice: (String) -> Unit,
        onSelectProfile: (Int) -> Unit,
        onAddProfile: (Profile) -> Unit
    ) {
        canvas.hits.clear()
        val style = canvas.style
        val p = canvas.profile

        canvas.roundedBox(78, 36, 195, 238, 15, style.base, 254)
        canvas.border(78, 36, 195, 238, style.field)
        canvas.drawText("Configs", 89, 55, 13, style.accent, bold = true)

        for (i in 0 until 2) {
            val cx = 207 + i * 22
            val sign = if (i == 0) -1 else 1
            canvas.graphics.color = Color(style.accent)
            canvas.graphics.drawLine(cx, 45, cx, 55)
            canvas.graphics.drawLine(cx, 50 + sign * 5, cx - 4, 50 + sign)
            canvas.graphics.drawLine(cx, 50 + sign * 5, cx + 4, 50 + sign)
            canvas.graphics.drawLine(cx - 6, 58, cx + 6, 58)
        }

        canvas.addHit(196, 38, 22, 23) {
            Minecraft.getInstance().keyboardHandler.clipboard = ConfigManager.gson.toJson(p)
            onNotice("Config copied")
        }
        canvas.addHit(218, 38, 22, 23) {
            val imported = ConfigManager.importProfile(Minecraft.getInstance().keyboardHandler.clipboard)
            if (imported == null) onNotice("Invalid config in clipboard")
            else onAddProfile(imported)
        }

        if (config.profiles.size < 6) {
            canvas.drawText("+", 250, 56, 17, style.accent, bold = true)
        }
        canvas.addHit(240, 38, 30, 22) {
            val fresh = Profile()
            fresh.applyTheme(p.theme)
            onAddProfile(fresh)
        }

        canvas.drawText(
            notice.ifEmpty { "Copy / paste via clipboard" },
            90,
            262,
            10,
            style.muted,
            bold = false
        )

        canvas.roundedBox(87, 66, 177, 22, 6, style.field, 255)
        canvas.drawIcon(4, 94, 72, style.muted)
        val filterLabel = when {
            filterFocused -> "$filter|"
            filter.isEmpty() -> "Search"
            else -> filter
        }
        canvas.drawText(filterLabel, 111, 81, 12, style.muted, bold = false)
        canvas.addHit(87, 66, 177, 22) { onFocusFilter() }

        var y = 93
        for (i in config.profiles.indices) {
            val name = "Config ${i + 1}"
            if (!name.lowercase(Locale.ROOT).contains(filter.lowercase(Locale.ROOT))) continue
            if (config.active == i) canvas.roundedBox(87, y, 177, 24, 6, style.accent, 30)
            canvas.drawText(name, 92, y + 16, 12, if (config.active == i) style.accent else style.heading, bold = false)
            canvas.addHit(87, y, 177, 24) { onSelectProfile(i) }
            y += 25
        }
    }
}
