package dev.lux

import dev.lux.config.ConfigManager
import dev.lux.config.ThemePalette
import dev.lux.event.Event
import dev.lux.event.EventBus
import dev.lux.event.priority.EventPriority
import dev.lux.features.impl.cosmetics.chams.ChamsCustomRegistry
import dev.lux.features.impl.cosmetics.chams.ChamsShader
import dev.lux.features.impl.cosmetics.jumpcircle.JumpShape
import dev.lux.ui.utils.UiAnimator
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

    val dir = Files.createTempDirectory("lux-config-")
    try {
    val file = dir.resolve("lux.json")

    var config = ConfigManager.loadFrom(file)
    checkTrue(config.isValid())
    checkTrue(
        config.chams && config.jumpCircle && config.chamsOpacity == 100
            && config.chamsTextureBlend == 0 && config.chamsSpeed == 100 && config.chamsMotion == 100
            && config.chamsCustomSource.isEmpty() && config.guiScale == 100 && config.guiPage == 0 && config.schema == 7
    )

    config.guiTheme = 5
    config.guiScale = 125
    config.guiPage = 2
    config.panelX = 24
    config.panelY = 78
    config.chamsShader = ChamsShader.entries.lastIndex
    config.chamsCustomSource = "glsl:wave.glsl"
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

    config.chamsCustomSource = "media:bg.gif"
    ConfigManager.saveTo(config, file)
    checkTrue(ConfigManager.loadFrom(file).chamsCustomSource == "media:bg.gif")
    config.chamsCustomSource = "glsl:wave.glsl"
    ConfigManager.saveTo(config, file)

    val v4Json = ConfigManager.gson.toJsonTree(config).asJsonObject
    v4Json.addProperty("schema", 4)
    v4Json.remove("chamsSpeed")
    v4Json.remove("chamsMotion")
    v4Json.remove("chamsCustomSource")
    v4Json.remove("guiScale")
    v4Json.remove("guiPage")
    Files.writeString(file, v4Json.toString())
    val migratedV4 = ConfigManager.loadFrom(file)
    checkTrue(
        migratedV4.schema == 7 && migratedV4.chamsSpeed == 100
            && migratedV4.chamsMotion == 100 && migratedV4.chamsCustomSource.isEmpty()
            && migratedV4.guiScale == 100 && migratedV4.guiPage == 0
    )

    val v5Json = ConfigManager.gson.toJsonTree(config).asJsonObject
    v5Json.addProperty("schema", 5)
    v5Json.remove("chamsCustomSource")
    v5Json.remove("guiScale")
    v5Json.remove("guiPage")
    Files.writeString(file, v5Json.toString())
    val migratedV5 = ConfigManager.loadFrom(file)
    checkTrue(migratedV5.schema == 7 && migratedV5.chamsCustomSource.isEmpty() && migratedV5.guiScale == 100 && migratedV5.guiPage == 0)

    val v6Json = ConfigManager.gson.toJsonTree(config).asJsonObject
    v6Json.addProperty("schema", 6)
    v6Json.remove("guiScale")
    v6Json.remove("guiPage")
    Files.writeString(file, v6Json.toString())
    val migratedV6 = ConfigManager.loadFrom(file)
    checkTrue(migratedV6.schema == 7 && migratedV6.guiScale == 100 && migratedV6.guiPage == 0)

    var invalidCount = 0
    val invalidInputs = listOf(
        "{",
        "null",
        "[]",
        "{}",
        "x".repeat(65537),
        expected.replace("\"schema\": 7", "\"schema\": 9"),
        expected.replace("\"guiTheme\": 5", "\"guiTheme\": 99"),
        expected.replace("\"guiScale\": 125", "\"guiScale\": 50"),
        expected.replace("\"guiScale\": 125", "\"guiScale\": 300"),
        expected.replace("\"guiPage\": 2", "\"guiPage\": 9"),
        expected.replace("\"chamsShader\": ${ChamsShader.entries.lastIndex}", "\"chamsShader\": 99"),
        expected.replace("\"chamsCustomSource\": \"glsl:wave.glsl\"", "\"chamsCustomSource\": \"glsl:../secret.glsl\""),
        expected.replace("\"chamsCustomSource\": \"glsl:wave.glsl\"", "\"chamsCustomSource\": \"media:a/b.png\""),
        expected.replace("\"chamsCustomSource\": \"glsl:wave.glsl\"", "\"chamsCustomSource\": \"other:foo\""),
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
    verifyCustomGlslWrapping()
    verifyUiAnimator()
    verifyUtils()
    verifyEventBus()

    println("PASS: LuxConfig v7 round trips, $invalidCount invalid inputs and backups, 12 shaders, custom GLSL wrapping, 24+Random jump shapes, UiAnimator and EventBus")
    } finally {
        dir.toFile().deleteRecursively()
    }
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
    checkTrue(JumpShape.entries.size == 25)
    checkTrue(JumpShape.concreteShapes.size == 24)

    for (i in 0 until 24) {
        checkTrue(JumpShape.resolve(i, JumpShape.CIRCLE).ordinal == i)
    }
    checkTrue(JumpShape.PENTAGRAM.ordinal == 9)
    checkTrue(JumpShape.HEXAGRAM.ordinal == 10)
    checkTrue(JumpShape.HEPTAGRAM.ordinal == 11)
    checkTrue(JumpShape.HEPTAGRAM_WIDE.ordinal == 12)
    checkTrue(JumpShape.OCTAGRAM.ordinal == 13)
    checkTrue(JumpShape.NONAGRAM.ordinal == 14)
    checkTrue(JumpShape.DODECAGRAM.ordinal == 15)
    checkTrue(JumpShape.MAGIC_CIRCLE.ordinal == 22)
    checkTrue(JumpShape.SACRED_SEAL.ordinal == 23)

    val randomIndex = JumpShape.RANDOM.ordinal
    var last: JumpShape? = null
    val seen = mutableSetOf<JumpShape>()
    for (i in 0 until 80) {
        val next = JumpShape.resolve(randomIndex, last)
        checkTrue(next != JumpShape.RANDOM)
        if (last != null) checkTrue(next != last, "Random jump shape repeated consecutively: $next")
        seen.add(next)
        last = next
    }
    checkTrue(seen.size >= 10)
}

private fun verifyCustomGlslWrapping() {
    val patternWrapped = ChamsCustomRegistry.wrapGlslSource("float pattern(vec2 uv, float t) { return sin(uv.x + t); }")
    checkTrue(patternWrapped.contains("#version 330") && patternWrapped.contains("pattern(lux_uv, Controls.z)"))
    checkTrue(patternWrapped.contains("out vec4 luxFragColor;"))

    val colorWrapped = ChamsCustomRegistry.wrapGlslSource("vec3 customColor(vec2 uv, float t) { return vec3(uv, 0.5); }")
    checkTrue(colorWrapped.contains("#version 330") && colorWrapped.contains("customColor(lux_uv, Controls.z)"))

    val toySource = """
        #define r(a) mat2(cos(a), -sin(a), sin(a), cos(a))
        float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
        void mainImage(out vec4 fragColor, in vec2 fragCoord) {
            fragColor = vec4(vec2(r(iGlobalTime) * vec2(1.0, 0.0)), hash(fragCoord + float(iFrame)), 1.0);
        }
    """.trimIndent()
    val toyWrapped = ChamsCustomRegistry.wrapGlslSource(toySource)
    checkTrue(toyWrapped.contains("#define iTime") && toyWrapped.contains("#define iGlobalTime"))
    checkTrue(toyWrapped.contains("#define iFrame") && toyWrapped.contains("#define texture2D texture"))
    checkTrue(toyWrapped.contains("mainImage(") && toyWrapped.contains("luxSampleMaskAlpha("))
    checkTrue(toyWrapped.indexOf("luxSampleMaskAlpha(") < toyWrapped.indexOf("#define r(a)"))
    checkTrue(Regex("""\bfloat\s+hash\s*\(""").findAll(toyWrapped).count() == 1)

    val rawFull = "#version 330\nuniform sampler2D ItemSampler;\nvoid main() {}"
    checkTrue(ChamsCustomRegistry.wrapGlslSource(rawFull) == rawFull)

    val nonLuxVersion = "#version 300 es\nprecision mediump float;\nvoid mainImage(out vec4 fragColor, in vec2 fragCoord) { fragColor = vec4(1.0); }"
    val nonLuxWrapped = ChamsCustomRegistry.wrapGlslSource(nonLuxVersion)
    checkTrue(nonLuxWrapped.startsWith("#version 330") && !nonLuxWrapped.contains("#version 300 es") && !nonLuxWrapped.contains("precision mediump float"))
    checkTrue(nonLuxWrapped.contains("#undef iTime") && nonLuxWrapped.contains("#undef texture2D"))

    val sandboxSource = """
        #extension GL_OES_standard_derivatives : enable
        uniform float time;
        uniform vec2 resolution, mouse;
        varying vec2 surfacePosition;
        float helper(float time) { return sin(time); }
        void main(void) {
            gl_FragColor = vec4(surfacePosition + mouse / max(resolution, vec2(1.0)), helper(time), 1.0);
        }
    """.trimIndent()
    val sandboxWrapped = ChamsCustomRegistry.wrapGlslSource(sandboxSource)
    checkTrue(sandboxWrapped.contains("void luxUserMain()") && sandboxWrapped.contains("lux_user_frag"))
    checkTrue(sandboxWrapped.contains("#undef gl_FragColor") && sandboxWrapped.contains("#undef gl_FragCoord"))
    checkTrue(!sandboxWrapped.contains("uniform float time") && !sandboxWrapped.contains("GL_OES_standard_derivatives"))
    checkTrue(sandboxWrapped.contains("float helper(float time)"))

    val bosSource = """
        uniform float u_time;
        uniform vec2 u_resolution;
        void main() {
            gl_FragColor = vec4(gl_FragCoord.xy / u_resolution, sin(u_time), 1.0);
        }
    """.trimIndent()
    val bosWrapped = ChamsCustomRegistry.wrapGlslSource(bosSource)
    checkTrue(bosWrapped.contains("void luxUserMain()") && bosWrapped.contains("u_resolution = lux_size;"))
    checkTrue(bosWrapped.contains("u_time = Controls.z;") && !bosWrapped.contains("uniform float u_time"))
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
