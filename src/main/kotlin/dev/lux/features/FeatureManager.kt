package dev.lux.features

import dev.lux.features.impl.cosmetics.chams.HeldChams
import dev.lux.features.impl.cosmetics.jumpcircle.JumpCircle
import dev.lux.features.impl.cosmetics.sword.SwordAnimation
import dev.lux.features.impl.general.MenuKeybind

object FeatureManager {
    val features: List<Feature> = listOf(
        MenuKeybind,
        HeldChams,
        JumpCircle,
        SwordAnimation
    )

    fun initAll() {
        features.forEach(Feature::initialize)
    }

    fun getByCategory(category: FeatureCategory): List<Feature> =
        features.filter { it.category == category }
}
