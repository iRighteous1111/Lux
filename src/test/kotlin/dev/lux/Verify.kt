package dev.lux

import dev.lux.config.ConfigManager
import dev.lux.config.Profile
import dev.lux.config.ThemePalette
import dev.lux.event.Event
import dev.lux.event.EventBus
import dev.lux.event.priority.EventPriority
import dev.lux.features.impl.cosmetics.sword.SwingEdge
import dev.lux.features.impl.cosmetics.sword.SwingTimeline
import dev.lux.features.impl.cosmetics.sword.SwordPose
import dev.lux.utils.MathUtils
import java.lang.Math.IEEEremainder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.math.roundToLong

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

    val dir = Files.createTempDirectory(Files.createDirectories(Path.of("build", "checks")), "profiles-")
    val file = dir.resolve("settings.json")

    var config = ConfigManager.loadFrom(file)
    checkTrue(config.current().ring && config.current().sword)

    val first = config.current()
    first.corners = 9
    first.backdrop = 3
    first.face = 2
    first.size = 18
    first.scale = 135
    first.x = 99
    first.y = 0
    first.theme = 1
    first.radius = 35
    first.density = 16
    first.ticks = 40
    first.color = 4
    first.angle = 120
    first.speed = 50
    first.offset = 0
    first.trigger = 1
    first.ring = false

    config.active = 1
    checkTrue(config.current().ring && config.current().sword)
    config.current().trigger = 2
    ConfigManager.saveTo(config, file)

    val expected = ConfigManager.gson.toJson(config)
    config = ConfigManager.loadFrom(file)
    checkTrue(config.active == 1 && expected == ConfigManager.gson.toJson(config))

    config.active = 0
    ConfigManager.saveTo(config, file)
    config = ConfigManager.loadFrom(file)
    checkTrue(!config.current().ring && config.current().sword && config.current().x == 99)

    Files.writeString(file, """{"schema":1,"active":1,"profiles":[{"radius":31},{"theme":1}]}""")
    val upgraded = ConfigManager.loadFrom(file)
    checkTrue(upgraded.active == 1 && upgraded.profiles.size == 4 && upgraded.profiles[0].radius == 31)

    checkTrue(ConfigManager.importProfile(ConfigManager.gson.toJson(first))?.corners == 9)
    checkTrue(ConfigManager.importProfile("{}") == null && ConfigManager.importProfile("x".repeat(4097)) == null)
    checkTrue(
        ConfigManager.importProfile(
            ConfigManager.gson.toJson(first).replace("\"angle\": 120", "\"angle\": 250")
        ) == null
    )

    for (palette in ThemePalette.entries) {
        val test = Profile()
        test.applyTheme(palette.ordinal)
        checkTrue(test.isValid() && test.ringColor() == test.tint && test.theme == palette.ordinal)
        test.alpha = 45
        test.opacity = 24
        test.outline = false
        val copy = ConfigManager.importProfile(ConfigManager.gson.toJson(test))
        checkTrue(copy != null && copy.tint == test.tint && copy.opacity == 24 && !copy.outline && copy.alpha == 45)
    }

    val previous = ConfigManager.gson.toJsonTree(config).asJsonObject
    previous.addProperty("schema", 2)
    for (item in previous.getAsJsonArray("profiles")) {
        val profileObj = item.asJsonObject
        for (key in listOf("chams", "outline", "tint", "alpha", "shader", "motion", "shape", "bladeSize")) {
            profileObj.remove(key)
        }
        profileObj.remove("backdropOpacity")
        profileObj.addProperty("opacity", 47)
    }
    Files.writeString(file, previous.toString())
    val migrated = ConfigManager.loadFrom(file)
    checkTrue(migrated.schema == 3 && migrated.current().backdropOpacity == 47 && migrated.current().x == 99)

    var invalidCount = 0
    val invalidInputs = listOf(
        "{",
        "null",
        "[]",
        "{}",
        "x".repeat(65537),
        expected.replace("\"schema\": 3", "\"schema\": 7"),
        expected.replace("\"active\": 1", "\"active\": -1"),
        expected.replace("\"angle\": 120", "\"angle\": 500"),
        expected.replace("\"ring\": false", "\"ring\": \"false\""),
        expected.replace("\"color\": 4", "\"color\": null")
    )
    for (invalid in invalidInputs) {
        Files.writeString(file, invalid)
        val fallback = ConfigManager.loadFrom(file)
        checkTrue(fallback.active == 0 && fallback.current().ring)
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

    verifyAnimation()
    verifyEventBus()

    checkTrue(
        SwingTimeline.poseEnvelope(0.0) == 0.0
            && SwingTimeline.poseEnvelope(0.4) == 1.0
            && SwingTimeline.poseEnvelope(0.55) == 1.0
            && SwingTimeline.poseEnvelope(1.0) == 0.0
    )
    checkTrue(SwingTimeline.poseEnvelope(0.2) > 0.0 && SwingTimeline.poseEnvelope(0.8) < 1.0)
    for (i in 1..20) {
        checkTrue(MathUtils.jumpRingRadius(i / 20.0, 15) > MathUtils.jumpRingRadius((i - 1) / 20.0, 15))
    }
    checkTrue(MathUtils.jumpRingRadius(1.0, 15) == 1.5)

    println("PASS: profile round trips, $invalidCount invalid inputs and backups, ring, three poses, retriggers, Off and EventBus")
}

private fun verifyAnimation() {
    val edge = SwingEdge()
    checkTrue(!edge.update(false, 0f))
    checkTrue(edge.update(true, 0f))
    checkTrue(!edge.update(true, 0f))
    checkTrue(!edge.update(true, 0.2f))
    checkTrue(!edge.update(true, 0.7f))
    checkTrue(edge.update(true, 0.1f))
    checkTrue(!edge.update(false, 0f))
    checkTrue(edge.update(true, 0.15f))

    checkTrue(SwingTimeline.poseEnvelope(0.095) < 0.2 && SwingTimeline.poseEnvelope(0.32) == 1.0)
    checkTrue(SwingTimeline.poseEnvelope(0.001) < 1e-6 && SwingTimeline.poseEnvelope(0.999) < 1e-6)
    checkTrue(MathUtils.smoothSpin(0.0) == 0.0 && MathUtils.smoothSpin(0.5) == 0.5 && MathUtils.smoothSpin(1.0) == 1.0)
    checkTrue(MathUtils.smoothSpin(0.001) < 1e-6 && MathUtils.smoothSpin(0.999) > 1.0 - 1e-6)
    for (i in 1..1000) {
        checkTrue(MathUtils.smoothSpin(i / 1000.0) >= MathUtils.smoothSpin((i - 1) / 1000.0))
    }

    val p = Profile()
    val ms = 1_000_000L
    for (style in 0..2) {
        p.motion = style
        for (speed in intArrayOf(50, 100, 135, 200)) {
            p.speed = speed
            val duration = (1100.0 * ms * 100.0 / speed).roundToLong()
            val timeline = SwingTimeline()
            timeline.trigger(0L, p)
            checkTrue(timeline.sample(0L, p).amount == 0f)
            val mid = timeline.sample(duration / 2, p)
            checkTrue(mid.amount == 1f)
            if (style == 1) checkTrue(abs(mid.roll - 180f) < 0.001f)
            else checkTrue(if (style == 0) mid.turn > 0f else mid.turn < 0f)
            checkTrue(timeline.sample(duration, p) == SwingTimeline.REST)
        }

        p.speed = 100
        val timeline = SwingTimeline()
        timeline.trigger(0L, p)
        var last: SwordPose = SwingTimeline.REST
        // Retrigger during rise, hold, return and just before a cycle boundary.
        for (i in 1..4500) {
            val time = i * ms
            val current = timeline.sample(time, p)
            if (i == 100 || i == 480 || i == 1350 || i == 2449 || (i in 2500 until 3000 && i % 10 == 0)) {
                timeline.trigger(time, p)
                checkTrue(timeline.sample(time, p) == current)
            }
            checkTrue(abs(current.amount - last.amount) < 0.006f)
            checkTrue(abs(current.turn - last.turn) < 0.65f)
            checkTrue(abs(IEEEremainder((current.roll - last.roll).toDouble(), 360.0)) < 0.55)
            last = current
        }
        checkTrue(last == SwingTimeline.REST)

        timeline.trigger(0L, p)
        checkTrue(timeline.sample(500 * ms, p).amount > 0f)
        p.still = true
        checkTrue(timeline.sample(501 * ms, p) == SwingTimeline.REST)
        timeline.trigger(502 * ms, p)
        checkTrue(timeline.sample(800 * ms, p) == SwingTimeline.REST)
        p.still = false
        checkTrue(timeline.sample(801 * ms, p) == SwingTimeline.REST)
        p.sword = false
        timeline.trigger(900 * ms, p)
        checkTrue(timeline.sample(1200 * ms, p) == SwingTimeline.REST)
        p.sword = true
    }

    p.still = true
    p.animateShader = false
    val copy = ConfigManager.importProfile(ConfigManager.gson.toJson(p))
    checkTrue(copy != null && copy.still && !copy.animateShader)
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
