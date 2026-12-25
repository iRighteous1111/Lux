package dev.lux.features.impl.cosmetics.chams

import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.device.GpuDevice
import com.mojang.renderpearl.api.pipeline.BindGroupLayout
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.mojang.renderpearl.api.pipeline.ShaderSource
import com.mojang.renderpearl.api.pipeline.ShaderType
import com.mojang.renderpearl.api.pipeline.UniformType
import dev.lux.Lux
import dev.lux.config.LuxConfig
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.Identifier
import net.minecraft.util.Util
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.Optional
import java.util.concurrent.CompletableFuture

object ChamsCustomRegistry {
    enum class CustomKind(val prefix: String, val badge: String) {
        GLSL("glsl:", "GLSL"),
        IMAGE("media:", "IMG"),
        GIF("media:", "GIF")
    }

    data class CustomEntry(
        val id: String,
        val displayName: String,
        val kind: CustomKind,
        val path: Path
    )

    private const val SCREENQUAD_VSH = """#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) out vec2 texCoord;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    vec4 pos = vec4(uv * vec2(2, 2) + vec2(-1, -1), 0, 1);

    gl_Position = pos;
    texCoord = uv;
}
"""

    private val SHADER_EXTENSIONS = setOf("glsl", "fsh")
    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "bmp")
    private val MAIN_IMAGE_REGEX = Regex("""\bvoid\s+mainImage\s*\(""")
    private val CUSTOM_COLOR_REGEX = Regex("""\bvec3\s+customColor\s*\(""")

    private val baseDir: Path by lazy { FabricLoader.getInstance().configDir.resolve(Lux.MOD_ID) }
    private val shadersDir: Path by lazy { baseDir.resolve("shaders") }
    private val mediaDir: Path by lazy { baseDir.resolve("media") }

    var entries: List<CustomEntry> = emptyList()
        private set
    var lastError: String? = null
        private set

    private var scanned = false
    private var activeShaderId: String? = null
    private var pendingCompile: CompletableFuture<CompiledRenderPipeline.Pending>? = null
    private var compiledPipeline: CompiledRenderPipeline? = null

    private var activeMediaId: String? = null
    private var loadedMedia: ChamsMediaLoader.LoadedMedia? = null

    private class InlineShaderSource(private val fragmentSource: String) : ShaderSource {
        override fun getShader(id: Identifier, type: ShaderType): String? = when (type) {
            ShaderType.VERTEX -> SCREENQUAD_VSH
            ShaderType.FRAGMENT -> fragmentSource
        }

        override fun getInclude(id: Identifier): ShaderSource.CachedIncludeSource? = null
        override fun close() {}
    }

    fun ensureDirectories() {
        runCatching {
            Files.createDirectories(shadersDir)
            Files.createDirectories(mediaDir)
            val readme = baseDir.resolve("README.txt")
            if (Files.notExists(readme)) {
                Files.writeString(
                    readme,
                    """Lux Custom Chams Guide
======================

1. Custom GLSL shaders -> config/lux/shaders/ (.glsl or .fsh)
   Supported formats:
   - Pattern function:    float pattern(vec2 uv, float t) { ... }
   - RGB function:        vec3 customColor(vec2 uv, float t) { ... }
   - Shadertoy snippet:   void mainImage(out vec4 fragColor, in vec2 fragCoord) { ... }
   - Full shader:         starts with #version 330

2. Custom Images / Animated GIFs -> config/lux/media/
   Supported formats: .png, .jpg, .jpeg, .bmp, .gif

Use the ClickGUI shader menu (Open Folder / Reload) or /lux reload.
"""
                )
            }
        }.onFailure { Lux.logger.warn("Failed to create Lux custom directories", it) }
    }

    fun scan() {
        ensureDirectories()
        val found = ArrayList<CustomEntry>()
        scanDir(shadersDir) { file, ext ->
            if (ext in SHADER_EXTENSIONS) {
                val fileName = file.fileName.toString()
                found.add(CustomEntry("glsl:$fileName", fileName.substringBeforeLast('.'), CustomKind.GLSL, file))
            }
        }
        scanDir(mediaDir) { file, ext ->
            val fileName = file.fileName.toString()
            when (ext) {
                "gif" -> found.add(CustomEntry("media:$fileName", fileName.substringBeforeLast('.'), CustomKind.GIF, file))
                in IMAGE_EXTENSIONS -> found.add(CustomEntry("media:$fileName", fileName.substringBeforeLast('.'), CustomKind.IMAGE, file))
            }
        }
        entries = found.sortedWith(compareBy({ it.kind.ordinal }, { it.displayName.lowercase(Locale.ROOT) }))
        scanned = true
    }

    private fun scanDir(dir: Path, visitor: (Path, String) -> Unit) {
        if (Files.notExists(dir)) return
        runCatching {
            Files.list(dir).use { stream ->
                stream.filter { Files.isRegularFile(it) }.forEach { file ->
                    val ext = file.fileName.toString().substringAfterLast('.', "").lowercase(Locale.ROOT)
                    visitor(file, ext)
                }
            }
        }.onFailure { Lux.logger.warn("Failed to scan {}", dir, it) }
    }

    fun openFolder() {
        ensureDirectories()
        runCatching {
            val command = when (Util.getPlatform()) {
                Util.OS.WINDOWS -> listOf("explorer.exe", baseDir.toAbsolutePath().toString())
                Util.OS.OSX -> listOf("open", baseDir.toAbsolutePath().toString())
                else -> listOf("xdg-open", baseDir.toAbsolutePath().toString())
            }
            ProcessBuilder(command).start()
        }.onFailure { Lux.logger.warn("Failed to open Lux folder", it) }
    }

    fun reload() {
        closeGpuResources()
        lastError = null
        scan()
    }

    fun displayNameFor(config: LuxConfig): String {
        val custom = config.chamsCustomSource
        if (custom.isEmpty()) {
            return ChamsShader.entries[config.chamsShader.coerceIn(0, ChamsShader.entries.lastIndex)].displayName
        }
        val entry = entries.firstOrNull { it.id == custom }
        if (entry != null) return "[${entry.kind.badge}] ${entry.displayName}"
        val rawName = custom.substringAfter(':').substringBeforeLast('.')
        return if (custom.startsWith("glsl:")) "[GLSL] $rawName" else rawName
    }

    fun resolveShader(sourceId: String, gpu: GpuDevice): CompiledRenderPipeline? {
        if (!scanned) scan()
        if (sourceId != activeShaderId) {
            closeShaderResources()
            activeShaderId = sourceId
            lastError = null

            val fileName = sourceId.removePrefix("glsl:")
            val path = shadersDir.resolve(fileName)
            if (!Files.isRegularFile(path)) {
                lastError = "Missing shader: $fileName"
                return null
            }

            try {
                val raw = Files.readString(path)
                val wrapped = wrapGlslSource(raw)
                val pipeline = RenderPipeline.builder()
                    .withLocation(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "pipeline/custom_held"))
                    .withVertexShader("core/screenquad")
                    .withFragmentShader(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "core/custom_held"))
                    .withBindGroupLayout(
                        BindGroupLayout.builder()
                            .withUniform("ItemSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                            .withUniform("Chams", UniformType.UNIFORM_BUFFER)
                            .build()
                    )
                    .withColorTargetState(ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, 7))
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .build()
                pendingCompile = gpu.compilePipeline(pipeline, InlineShaderSource(wrapped), Util.backgroundExecutor())
            } catch (e: Throwable) {
                lastError = "Shader load failed: ${e.message ?: fileName}"
                Lux.logger.warn("Failed to load custom chams shader {}", fileName, e)
                return null
            }
        }

        val future = pendingCompile
        if (future != null && future.isDone) {
            pendingCompile = null
            try {
                val compiled = future.join()?.finishCompile()
                if (compiled == null || compiled.isClosed) {
                    lastError = "Shader compile failed"
                    return null
                }
                compiledPipeline = compiled
            } catch (e: Throwable) {
                lastError = "Shader compile failed"
                Lux.logger.warn("Failed to compile custom chams shader {}", sourceId, e)
                return null
            }
        }
        return compiledPipeline
    }

    fun resolveMedia(sourceId: String): ChamsMediaLoader.LoadedMedia? {
        if (!scanned) scan()
        if (sourceId != activeMediaId) {
            closeMediaResources()
            activeMediaId = sourceId
            lastError = null

            val fileName = sourceId.removePrefix("media:")
            val path = mediaDir.resolve(fileName)
            if (!Files.isRegularFile(path)) {
                lastError = "Missing media: $fileName"
                return null
            }

            try {
                loadedMedia = ChamsMediaLoader.load(path)
            } catch (e: Throwable) {
                lastError = "Media load failed: ${e.message ?: fileName}"
                Lux.logger.warn("Failed to load custom chams media {}", fileName, e)
                return null
            }
        }
        return loadedMedia
    }

    fun closeGpuResources() {
        closeShaderResources()
        closeMediaResources()
    }

    private fun closeShaderResources() {
        pendingCompile?.cancel(false)
        pendingCompile = null
        compiledPipeline?.close()
        compiledPipeline = null
        activeShaderId = null
    }

    private fun closeMediaResources() {
        loadedMedia?.close()
        loadedMedia = null
        activeMediaId = null
    }

    fun wrapGlslSource(raw: String): String {
        if (raw.contains("#version")) return raw

        val isMainImage = MAIN_IMAGE_REGEX.containsMatchIn(raw)
        val isCustomColor = CUSTOM_COLOR_REGEX.containsMatchIn(raw)

        val userBody = when {
            isMainImage -> """
                vec4 userColor = vec4(0.0);
                vec2 fragCoord = texCoord * size + Motion.xy * size.y;
                mainImage(userColor, fragCoord);
                vec3 chamsRgb = mix(SecondaryColor.rgb, userColor.rgb, PrimaryColor.a);
            """.trimIndent()
            isCustomColor -> """
                vec3 userRgb = customColor(uv, Controls.z);
                vec3 chamsRgb = mix(SecondaryColor.rgb, userRgb, PrimaryColor.a);
            """.trimIndent()
            else -> """
                float power = pattern(uv, Controls.z);
                vec3 patternRgb = mix(SecondaryColor.rgb, PrimaryColor.rgb, clamp(power, 0.0, 1.0))
                    + vec3(max(0.0, power - 0.82) * 0.75);
                vec3 chamsRgb = mix(SecondaryColor.rgb, patternRgb, PrimaryColor.a);
            """.trimIndent()
        }

        val compatGlobals = if (isMainImage) {
            """
            #define iTime (Controls.z)
            #define iResolution (vec3(vec2(textureSize(ItemSampler, 0)), 1.0))
            #define iMouse (vec4(Motion.xy * vec2(textureSize(ItemSampler, 0)), 0.0, 0.0))
            """.trimIndent()
        } else {
            ""
        }

        return """#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D ItemSampler;

layout(std140) uniform Chams {
    vec4 PrimaryColor;
    vec4 SecondaryColor;
    vec4 OutlineColor;
    vec4 Controls;
    vec4 Motion;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 hash2(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 u = fract(p);
    u = u * u * (3.0 - 2.0 * u);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), u.x),
        u.y
    );
}

float clouds(vec2 p) {
    mat2 m = mat2(1.7, -1.2, 1.2, 1.7);
    return 0.55 * noise(p) + 0.28 * noise(m * p) + 0.17 * noise(m * m * p);
}

$compatGlobals

$raw

float sampleMaskAlpha(vec2 uv, vec2 px) {
    float a = texture(ItemSampler, uv).a;
    if (a >= 0.004) return a;
    float l = texture(ItemSampler, uv + vec2(-px.x, 0.0)).a;
    float r = texture(ItemSampler, uv + vec2(px.x, 0.0)).a;
    float u = texture(ItemSampler, uv + vec2(0.0, px.y)).a;
    float d = texture(ItemSampler, uv + vec2(0.0, -px.y)).a;
    return max(a, max(min(l, r), min(u, d)));
}

void main() {
    vec2 size = vec2(textureSize(ItemSampler, 0));
    vec2 px = 1.0 / size;
    vec4 source = texture(ItemSampler, texCoord);
    if (source.a < 0.004) {
        vec4 l = texture(ItemSampler, texCoord + vec2(-px.x, 0.0));
        vec4 r = texture(ItemSampler, texCoord + vec2(px.x, 0.0));
        vec4 u = texture(ItemSampler, texCoord + vec2(0.0, px.y));
        vec4 d = texture(ItemSampler, texCoord + vec2(0.0, -px.y));
        float bridge = max(min(l.a, r.a), min(u.a, d.a));
        if (bridge < 0.5) discard;
        float weightSum = max(l.a + r.a + u.a + d.a, 0.001);
        source = vec4((l.rgb * l.a + r.rgb * r.a + u.rgb * u.a + d.rgb * d.a) / weightSum, bridge);
    }

    vec2 uv = (texCoord - 0.5) * vec2(size.x / size.y, 1.0) + Motion.xy;

    $userBody

    float edge = 0.0;
    if (OutlineColor.a > 0.5) {
        vec2 d = vec2(max(1.0, round(size.y / 520.0))) * px;
        float coverage = 1.0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (i == 0 && j == 0) continue;
                coverage = min(coverage, sampleMaskAlpha(texCoord + vec2(i, j) * d, px));
            }
        }
        edge = 1.0 - smoothstep(0.01, 0.65, coverage);
    }

    vec3 blendedRgb = mix(chamsRgb, source.rgb, SecondaryColor.a);
    vec3 finalRgb = mix(blendedRgb, OutlineColor.rgb, edge);

    fragColor = vec4(finalRgb, source.a * Controls.x);
}
"""
    }
}
