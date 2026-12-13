package dev.lux.ui.clickgui

data class HitRegion(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val onInteract: (Int) -> Unit,
    val isSlider: Boolean = false
)
