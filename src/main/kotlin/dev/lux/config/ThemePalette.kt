package dev.lux.config

enum class ThemePalette(
    val displayName: String,
    val uiTone: Int,
    val itemTint: Int,
    val defaultShader: Int
) {
    LAGOON("Lagoon", 0x8fe6dc, 0x22eed2, 2),
    ORCHID("Orchid", 0xf3abd8, 0xf054ec, 0),
    DUNE("Dune", 0xebd2a3, 0xffc478, 3),
    MIDNIGHT("Midnight", 0xa69ff7, 0x9272ff, 0),
    OXOCARBON("Oxocarbon", 0xcdbed9, 0xd7b8ea, 1),
    CARBON("Carbon", 0x92c9ff, 0x78baff, 4),
    ZENBURN("Zenburn", 0xdeddb0, 0xd8d57e, 3),
    SYNTHWAVE_84("Synthwave 84", 0xec99ff, 0xff4acc, 4),
    CYBERPUNK("Cyberpunk", 0xf4ee61, 0xffac20, 1),
    CRIMSON("Crimson", 0xff858b, 0xff385a, 1),
    LAVA("Lava", 0xff984d, 0xff6217, 3),
    MATRIX("Matrix", 0x64ed73, 0x32ff65, 4),
    GLACIER("Glacier", 0x9fe0ff, 0x65dfff, 0),
    EMERALD("Emerald", 0xa5dfac, 0x51ff96, 2);

    companion object {
        fun byIndex(index: Int): ThemePalette = entries[index.coerceIn(0, entries.lastIndex)]
    }
}
