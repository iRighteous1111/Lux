package dev.lux.features.impl.cosmetics.jumpcircle

import java.util.concurrent.ThreadLocalRandom

enum class JumpShape(val displayName: String) {
    CIRCLE("Circle"),
    RIPPLE("Ripple"),
    STAR("Star"),
    PENTAGRAM("Pentagram"),
    HEXAGON("Hexagon"),
    OCTAGON("Octagon"),
    DIAMOND("Diamond"),
    FLOWER("Flower"),
    SPIRAL("Spiral"),
    CROSSHAIR("Crosshair"),
    PULSE_WAVE("Pulse Wave"),
    RUNE("Rune"),
    RANDOM("Random");

    companion object {
        val concreteShapes: List<JumpShape> = entries.filter { it != RANDOM }

        fun byIndex(index: Int): JumpShape = entries[index.coerceIn(0, entries.lastIndex)]

        fun resolve(index: Int, lastShape: JumpShape?): JumpShape {
            val selected = byIndex(index)
            if (selected != RANDOM) return selected
            val candidates = if (lastShape != null && concreteShapes.size > 1) {
                concreteShapes.filter { it != lastShape }
            } else {
                concreteShapes
            }
            return candidates[ThreadLocalRandom.current().nextInt(candidates.size)]
        }
    }
}
