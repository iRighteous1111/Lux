package dev.lux.features.impl.cosmetics.jumpcircle

enum class JumpShape(val displayName: String) {
    CIRCLE("Circle"),
    RIPPLE("Ripple"),
    STAR("Star");

    companion object {
        fun byIndex(index: Int): JumpShape = entries[index.coerceIn(0, entries.lastIndex)]
    }
}
