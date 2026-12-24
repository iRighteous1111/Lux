package dev.lux.ui.clickgui

data class HitRegion(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val onInteract: (Float, Float) -> Unit,
    val isDraggable: Boolean = false
) {
    fun contains(px: Float, py: Float): Boolean =
        px >= x && py >= y && px < x + width && py < y + height
}
