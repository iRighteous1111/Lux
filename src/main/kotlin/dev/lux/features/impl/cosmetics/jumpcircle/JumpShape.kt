package dev.lux.features.impl.cosmetics.jumpcircle

import java.util.concurrent.ThreadLocalRandom

enum class JumpShape(val displayName: String) {
    CIRCLE("Circle"),
    DOUBLE_RING("Double Ring"),
    TRIPLE_RING("Triple Ring"),
    DIAMOND("Diamond"),
    SPARKLE("Sparkle"),
    STAR("Star"),
    STARBURST("Starburst"),
    HEXAGON("Hexagon"),
    OCTAGON("Octagon"),
    PENTAGRAM("Pentagram"),
    HEXAGRAM("Hexagram"),
    HEPTAGRAM("Heptagram"),
    HEPTAGRAM_WIDE("Heptagram Wide"),
    OCTAGRAM("Octagram"),
    NONAGRAM("Nonagram"),
    DODECAGRAM("Dodecagram"),
    FLOWER("Flower"),
    LOTUS("Lotus"),
    SPIRAL("Spiral"),
    CROSSHAIR("Crosshair"),
    WAVE_RING("Wave Ring"),
    SUN_WHEEL("Sun Wheel"),
    MAGIC_CIRCLE("Magic Circle"),
    SACRED_SEAL("Sacred Seal"),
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
