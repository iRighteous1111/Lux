package dev.lux.ui.clickgui

data class HitRegion(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val onInteract: (Int, Int) -> Unit,
    val isDraggable: Boolean = false
)
