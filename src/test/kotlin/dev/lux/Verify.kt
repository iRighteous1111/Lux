package dev.lux

import dev.lux.config.ConfigManager
import dev.lux.config.ThemePalette
import dev.lux.event.Event
import dev.lux.event.EventBus
import dev.lux.event.priority.EventPriority
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.clickgui.UiAnimator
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
    checkTrue(
        config.chams && config.jumpCircle && config.chamsOpacity == 100
            && config.chamsTextureBlend == 0 && config.chamsSpeed == 100 && config.chamsMotion == 100
    )

    config.guiTheme = 5
    config.panelX = 24
    config.panelY = 78
    config.chamsShader = ChamsShader.entries.lastIndex
    config.chamsOpacity = 85
    config.chamsTextureBlend = 20
    config.chamsEffectStrength = 90
    config.chamsSpeed = 165
    config.chamsMotion = 140
    config.chamsOutline = false
    config.chamsAnimate = false
    config.chamsPrimaryColor = 0xff4acc
    config.chamsBackgroundColor = 0x101420
    config.chamsOutlineColor = 0xffffff
    config.jumpShape = JumpShape.entries.lastIndex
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

    val v4Json = ConfigManager.gson.toJsonTree(config).asJsonObject
    v4Json.addProperty("schema", 4)
    v4Json.remove("chamsSpeed")
    v4Json.remove("chamsMotion")
    Files.writeString(file, v4Json.toString())
    val migratedV4 = ConfigManager.loadFrom(file)
    checkTrue(migratedV4.schema == 5 && migratedV4.chamsSpeed == 100 && migratedV4.chamsMotion == 100)

    var invalidCount = 0
    val invalidInputs = listOf(
        "{",
        "null",
        "[]",
        "{}",
        "x".repeat(65537),
        expected.replace("\"schema\": 5", "\"schema\": 9"),
        expected.replace("\"guiTheme\": 5", "\"guiTheme\": 99"),
        expected.replace("\"chamsShader\": ${ChamsShader.entries.lastIndex}", "\"chamsShader\": 99"),
        expected.replace("\"chamsOpacity\": 85", "\"chamsOpacity\": 150"),
        expected.replace("\"chamsSpeed\": 165", "\"chamsSpeed\": 500"),
        expected.replace("\"chamsMotion\": 140", "\"chamsMotion\": 500"),
        expected.replace("\"jumpShape\": ${JumpShape.entries.lastIndex}", "\"jumpShape\": 99"),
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

    verifyShapesAndShaders()
    verifyUiAnimator()
    verifyUtils()
    verifyEventBus()

    println("PASS: LuxConfig round trips, $invalidCount invalid inputs and backups, 12 shaders, 12+Random jump shapes, UiAnimator and EventBus")
}

private fun verifyUiAnimator() {
    val animator = UiAnimator()
    checkTrue(animator.track("init", 1.0) == 1.0)
    animator.trigger("slide", 0.0, 1.0, speed = 16.0)
    checkTrue(animator.track("slide", 1.0, speed = 16.0) == 0.0)
    checkTrue(animator.step(0L))

    var t = 0L
    var prev = 0.0
    for (i in 1..40) {
        t += 16_000_000L
        animator.step(t)
        val cur = animator.track("slide", 1.0, speed = 16.0)
        checkTrue(cur >= prev && cur <= 1.0)
        prev = cur
    }
    checkTrue(prev > 0.99)

    for (i in 1..40) {
        t += 16_000_000L
        animator.step(t)
    }
    checkTrue(!animator.step(t + 16_000_000L))
    checkTrue(animator.track("slide", 1.0, speed = 16.0) == 1.0)
}

private fun verifyShapesAndShaders() {
    checkTrue(ChamsShader.entries.size == 12)
    checkTrue(JumpShape.entries.size == 13)
    checkTrue(JumpShape.concreteShapes.size == 12)

    for (i in 0 until 12) {
        checkTrue(JumpShape.resolve(i, JumpShape.CIRCLE).ordinal == i)
    }

    val randomIndex = JumpShape.RANDOM.ordinal
    var last: JumpShape? = null
    val seen = mutableSetOf<JumpShape>()
    for (i in 0 until 60) {
        val next = JumpShape.resolve(randomIndex, last)
        checkTrue(next != JumpShape.RANDOM)
        if (last != null) checkTrue(next != last, "Random jump shape repeated consecutively: $next")
        seen.add(next)
        last = next
    }
    checkTrue(seen.size >= 6)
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
