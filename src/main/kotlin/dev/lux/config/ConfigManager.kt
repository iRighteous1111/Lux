package dev.lux.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.Strictness
import dev.lux.Lux
import net.fabricmc.loader.api.FabricLoader
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.AtomicMoveNotSupportedException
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

    var config = LuxConfig()
    var hasError = false
        private set
    private var readOnly = false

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

    fun loadFrom(path: Path): LuxConfig {
        if (Files.notExists(path)) return LuxConfig()
        if (Files.size(path) <= 65536) {
            val input = Files.readString(path)
            try {
                val tree = gson.fromJson(input, JsonElement::class.java)
                if (tree != null && tree.isJsonObject) {
                    val obj = tree.asJsonObject
                    if (obj.has("schema") && "4" == obj.get("schema").toString()) {
                        if (!obj.has("chamsSpeed")) obj.addProperty("chamsSpeed", 100)
                        if (!obj.has("chamsMotion")) obj.addProperty("chamsMotion", 100)
                        obj.addProperty("schema", 5)
                    }
                    if (obj.has("schema") && "5" == obj.get("schema").toString()) {
                        if (!obj.has("chamsCustomSource")) obj.addProperty("chamsCustomSource", "")
                        obj.addProperty("schema", 6)
                    }
                    if (obj.has("schema") && "6" == obj.get("schema").toString()) {
                        if (!obj.has("guiScale")) obj.addProperty("guiScale", 100)
                        if (!obj.has("guiPage")) obj.addProperty("guiPage", 0)
                        obj.addProperty("schema", 7)
                    }
                }
                val loaded = gson.fromJson(tree, LuxConfig::class.java)
                if (loaded != null && loaded.isValid() && tree == gson.toJsonTree(loaded)) {
                    return loaded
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
        val payload = gson.toJson(target)
        val temp = Files.createTempFile(path.parent, "${Lux.MOD_ID}-", ".tmp")
        try {
            Files.writeString(temp, payload)
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.writeString(path, payload)
            } catch (_: AccessDeniedException) {
                Files.writeString(path, payload)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}
