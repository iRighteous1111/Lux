package dev.lux.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.Strictness
import dev.lux.Lux
import net.fabricmc.loader.api.FabricLoader
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

object ConfigManager {
    val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .setStrictness(Strictness.STRICT)
        .create()

    private val configFile: Path by lazy {
        FabricLoader.getInstance().configDir.resolve("${Lux.MOD_ID}.json")
    }

    private val schema2ChamsFields = listOf(
        "chams", "outline", "tint", "alpha", "opacity", "shader", "motion", "shape", "bladeSize"
    )

    var config = LuxConfig()
    var hasError = false
        private set
    private var readOnly = false

    fun currentProfile(): Profile = config.current()

    fun load() {
        try {
            config = loadFrom(configFile)
            save()
        } catch (e: IOException) {
            hasError = true
            readOnly = true
            Lux.logger.error("Cannot read settings", e)
        }
    }

    fun save() {
        if (readOnly) return
        try {
            saveTo(config, configFile)
            hasError = false
        } catch (e: IOException) {
            hasError = true
            Lux.logger.error("Cannot save settings", e)
        }
    }

    private fun applyMotionDefaults(item: JsonElement?) {
        if (item == null || !item.isJsonObject) return
        val obj = item.asJsonObject
        if (!obj.has("still")) obj.addProperty("still", false)
        if (!obj.has("animateShader")) obj.addProperty("animateShader", true)
    }

    fun importProfile(data: String?): Profile? {
        if (data == null || data.length > 4096) return null
        try {
            val tree = gson.fromJson(data, JsonElement::class.java)
            applyMotionDefaults(tree)
            val candidate = gson.fromJson(tree, Profile::class.java)
            if (candidate != null && candidate.isValid() && tree == gson.toJsonTree(candidate)) {
                return candidate
            }
        } catch (_: JsonParseException) {
        } catch (_: IllegalStateException) {
        } catch (_: NumberFormatException) {
        }
        return null
    }

    fun loadFrom(path: Path): LuxConfig {
        if (Files.notExists(path)) return LuxConfig()
        if (Files.size(path) <= 65536) {
            val input = Files.readString(path)
            try {
                val tree = gson.fromJson(input, JsonElement::class.java)
                if (tree != null && tree.isJsonObject) {
                    val root = tree.asJsonObject
                    if (root.has("profiles") && root.get("profiles").isJsonArray) {
                        root.getAsJsonArray("profiles").forEach(::applyMotionDefaults)
                    }
                    if (root.has("schema")
                        && "2" == root.get("schema").toString()
                        && root.has("profiles")
                        && root.get("profiles").isJsonArray
                    ) {
                        for (item in root.getAsJsonArray("profiles")) {
                            val obj = item.asJsonObject
                            obj.add("backdropOpacity", obj.remove("opacity"))
                            val defaults = Profile()
                            val themeKey = if (obj.has("theme") && obj.get("theme").isJsonPrimitive) {
                                obj.get("theme").asInt
                            } else {
                                -1
                            }
                            if (themeKey in 0 until ThemePalette.entries.size) defaults.applyTheme(themeKey)
                            val values = gson.toJsonTree(defaults).asJsonObject
                            for (name in schema2ChamsFields) {
                                obj.add(name, values.get(name))
                            }
                        }
                        root.addProperty("schema", 3)
                    }
                }

                val loaded = gson.fromJson(tree, LuxConfig::class.java)
                val validLength = loaded != null && if (loaded.schema == 1) {
                    loaded.profiles.size == 2
                } else {
                    loaded.profiles.size in 4..6
                }

                if (loaded != null
                    && (loaded.schema == 1 || loaded.schema == 3)
                    && loaded.active >= 0
                    && validLength
                    && loaded.active < loaded.profiles.size
                    && loaded.profiles.all {
                        @Suppress("SENSELESS_COMPARISON")
                        (it != null && it.isValid())
                    }
                ) {
                    if (loaded.schema == 3 && tree == gson.toJsonTree(loaded)) return loaded
                    if (loaded.schema == 1 && tree.asJsonObject.has("active")) {
                        val upgraded = LuxConfig()
                        upgraded.active = loaded.active
                        System.arraycopy(loaded.profiles, 0, upgraded.profiles, 0, 2)
                        return upgraded
                    }
                }
            } catch (_: JsonParseException) {
            } catch (_: IllegalStateException) {
            } catch (_: NumberFormatException) {
            }
        }

        Files.copy(path, path.resolveSibling("${path.fileName}.invalid-${UUID.randomUUID()}"))
        return LuxConfig()
    }

    fun saveTo(target: LuxConfig, path: Path) {
        Files.createDirectories(path.parent)
        val temp = Files.createTempFile(path.parent, "${Lux.MOD_ID}-", ".tmp")
        try {
            Files.writeString(temp, gson.toJson(target))
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}
