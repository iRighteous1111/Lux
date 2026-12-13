package dev.lux.features.impl.cosmetics.sword

class SwingEdge {
    private var active = false
    private var previous = 0f

    fun update(swinging: Boolean, progress: Float): Boolean {
        val started = swinging && (!active || progress < previous)
        active = swinging
        previous = progress
        return started
    }
}
