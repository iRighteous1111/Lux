package dev.lux.features.impl.cosmetics.jumpcircle

import dev.lux.Lux
import net.minecraft.resources.Identifier

enum class JumpShape(val displayName: String, haloPath: String, corePath: String) {
    CIRCLE("Circle", "halo", "ring_core"),
    RIPPLE("Ripple", "ripple", "ripple_core"),
    STAR("Star", "star", "star_core");

    val haloSprite: Identifier = Identifier.fromNamespaceAndPath(Lux.MOD_ID, haloPath)
    val coreSprite: Identifier = Identifier.fromNamespaceAndPath(Lux.MOD_ID, corePath)

    fun sprite(core: Boolean): Identifier = if (core) coreSprite else haloSprite

    companion object {
        fun byIndex(index: Int): JumpShape = entries[index.coerceIn(0, entries.lastIndex)]
    }
}
