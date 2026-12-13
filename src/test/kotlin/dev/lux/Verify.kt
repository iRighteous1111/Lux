package dev.lux

import dev.lux.config.ConfigManager
import dev.lux.config.LuxConfig
import dev.lux.config.ThemePalette
import dev.lux.event.Event
import dev.lux.event.EventBus
import dev.lux.event.priority.EventPriority
import dev.lux.utils.ColorUtils
import dev.lux.utils.MathUtils
import java.nio.file.Files
import java.nio.file.Path

private class DummyCancelableEvent : Event(cancelable = true) {
    val trace = mutableListOf<String>()
}

private fun checkTrue(condition: Boolean, message: String = "Assertion failed") {
    if (!condition) throw AssertionError(message)
}

fun main() {
    if (!DummyCancelableEvent::class.java.desiredAssertionStatus()) {
        throw AssertionError("Assertions must be enabled")
    }

    val dir = Files.createTempDirectory(Files.createDirectories(Path.of("build", "checks")), "config-")
    val file = dir.resolve("lux.json")

    var config = ConfigManager.loadFrom(file)
    checkTrue(config.isValid())
    checkTrue(config.chams && config.jumpCircle && config.chamsOpacity == 100 && config.chamsTextureBlend == 0)

    config.guiTheme = 5
    config.panelX = 24
    config.panelY = 78
    config.chamsShader = 4
    config.chamsOpacity = 85
    config.chamsTextureBlend = 20
    config.chamsEffectStrength = 90
    config.chamsOutline = false
    config.chamsAnimate = false
    config.chamsPrimaryColor = 0xff4acc
    config.chamsBackgroundColor = 0x101420
    config.chamsOutlineColor = 0xffffff
    config.jumpShape = 2
    config.jumpRadius = 25
    config.jumpDurationTicks = 30
    config.jumpGlow = 80
    config.jumpColor = 0x65dfff
    config.jumpMatchChams = false
    checkTrue(config.effectiveJumpColor() == 0x65dfff)

    config.jumpMatchChams = true
    checkTrue(config.effectiveJumpColor() == 0xff4acc)

    ConfigManager.saveTo(config, file)
    val expected = ConfigManager.gson.toJson(config)
    config = ConfigManager.loadFrom(file)
    checkTrue(expected == ConfigManager.gson.toJson(config))

    var invalidCount = 0
    val invalidInputs = listOf(
        "{",
        "null",
        "[]",
        "{}",
        "x".repeat(65537),
        expected.replace("\"schema\": 4", "\"schema\": 9"),
        expected.replace("\"guiTheme\": 5", "\"guiTheme\": 99"),
        expected.replace("\"chamsOpacity\": 85", "\"chamsOpacity\": 150"),
        expected.replace("\"jumpShape\": 2", "\"jumpShape\": 7"),
        expected.replace("\"chamsOutline\": false", "\"chamsOutline\": \"false\"")
    )
    for (invalid in invalidInputs) {
        Files.writeString(file, invalid)
        val fallback = ConfigManager.loadFrom(file)
        checkTrue(fallback.isValid() && fallback.chams && fallback.chamsOpacity == 100)
        ConfigManager.saveTo(fallback, file)
        Files.list(dir).use { files ->
            val backups = files.filter { path -> path.toString().contains(".invalid-") }.toList()
            checkTrue(backups.size == ++invalidCount)
            var found = false
            for (path in backups) {
                if (Files.readString(path) == invalid) found = true
            }
            checkTrue(found)
        }
    }

    verifyUtils()
    verifyEventBus()

    println("PASS: LuxConfig round trips, $invalidCount invalid inputs and backups, ColorUtils, ring math and EventBus")
}

private fun verifyUtils() {
    for (i in 1..20) {
        checkTrue(MathUtils.jumpRingRadius(i / 20.0, 15) > MathUtils.jumpRingRadius((i - 1) / 20.0, 15))
    }
    checkTrue(MathUtils.jumpRingRadius(1.0, 15) == 1.5)
    checkTrue(ColorUtils.toHex(0x22eed2) == "#22EED2")
    checkTrue(ColorUtils.mix(0x000000, 0xffffff, 0.0) == 0x000000)
    checkTrue(ColorUtils.mix(0x000000, 0xffffff, 1.0) == 0xffffff)
    checkTrue(ThemePalette.entries.size == 14)
}

private fun verifyEventBus() {
    val lowListener = EventBus.register<DummyCancelableEvent>(priority = EventPriority.LOW) {
        event.trace.add("low")
    }
    val highListener = EventBus.register<DummyCancelableEvent>(priority = EventPriority.HIGH) {
        event.trace.add("high")
        event.cancel()
    }
    val receiveCancelledListener = EventBus.register<DummyCancelableEvent>(
        priority = EventPriority.LOWEST,
        receiveCancelled = true
    ) {
        event.trace.add("lowest-cancelled")
    }

    val first = DummyCancelableEvent()
    checkTrue(EventBus.post(first))
    checkTrue(first.trace == listOf("high", "lowest-cancelled"))

    highListener.unregister()
    lowListener.unregister()
    receiveCancelledListener.unregister()

    val second = DummyCancelableEvent()
    checkTrue(!EventBus.post(second))
    checkTrue(second.trace.isEmpty())
}
