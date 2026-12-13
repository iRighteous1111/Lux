package dev.lux.ui.clickgui

import dev.lux.config.Profile
import dev.lux.utils.ColorUtils
import java.awt.Color
import java.awt.Graphics2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import kotlin.math.sin

object BackdropRenderer {
    fun render(graphics: Graphics2D, profile: Profile, style: GuiStyle, frame: Long) {
        if (profile.backdrop == 0) return

        val t = if (profile.animate) frame * profile.rate * 0.002 else 0.0
        graphics.color = Color(ColorUtils.withAlpha(style.accent, profile.backdropOpacity * 2), true)

        when (profile.backdrop) {
            1 -> {
                for (j in 0 until 92) {
                    val x = (j * 173 % GuiStyle.PANEL_WIDTH).toDouble()
                    val y = (j * 77 + t * 4.0) % (GuiStyle.PANEL_HEIGHT + 20) - 10.0
                    graphics.draw(Line2D.Double(x, y, x - 1.0, y + 5.0 + j % 6))
                }
            }
            2 -> {
                for (i in 0 until 6) {
                    graphics.draw(Ellipse2D.Double(220.0 + 70.0 * sin(t * 0.05 + i), 15.0 + i * 10.0, 320.0, 260.0))
                }
            }
            else -> {
                for (i in 0 until 10) {
                    graphics.fill(Ellipse2D.Double(305.0 + 215.0 * sin(t * 0.018 + i * 4.0), i * 38.0 - 70.0, 150.0, 150.0))
                }
            }
        }
    }
}
