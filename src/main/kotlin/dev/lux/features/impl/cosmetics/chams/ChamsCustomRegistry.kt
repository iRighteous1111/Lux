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
    private val SANDBOX_MAIN_REGEX = Regex("""\bvoid\s+main\s*\(\s*(?:void)?\s*\)""")
    private val GL_FRAG_COLOR_REGEX = Regex("""\bgl_FragColor\b""")
    private val LUX_FULL_VERSION_REGEX = Regex("""^\s*#version\s+(?:3[3-9]\d|4\d\d)\b""", RegexOption.MULTILINE)
    private val STRIP_VERSION_REGEX = Regex("""^\s*#version[^\r\n]*\r?\n?""", RegexOption.MULTILINE)
    private val STRIP_PRECISION_REGEX = Regex("""^\s*precision\s+(?:lowp|mediump|highp)\s+\w+\s*;\s*\r?\n?""", RegexOption.MULTILINE)
    private val STRIP_EXTENSION_REGEX = Regex("""^\s*#extension\s+GL_OES_[^\r\n]*\r?\n?""", RegexOption.MULTILINE)
    private val STRIP_COMPAT_UNIFORM_REGEX = Regex(
        """^\s*uniform\s+(?:lowp\s+|mediump\s+|highp\s+)?(?:float|vec2|vec3|vec4|int)\s+(?:(?:u_)?(?:time|resolution|mouse|surfaceSize|aspect)\s*(?:,\s*(?:u_)?(?:time|resolution|mouse|surfaceSize|aspect)\s*)*);\s*\r?\n?""",
        RegexOption.MULTILINE
    )
    private val STRIP_SURFACE_POS_REGEX = Regex(
        """^\s*varying\s+(?:lowp\s+|mediump\s+|highp\s+)?vec2\s+surfacePosition\s*;\s*\r?\n?""",
        RegexOption.MULTILINE
    )
    private val VOID_MAIN_REGEX = Regex("""\bvoid\s+main\s*\(""")
    private val HASH_FN_REGEX = Regex("""\bfloat\s+hash\s*\(""")
    private val HASH2_FN_REGEX = Regex("""\bvec2\s+hash2\s*\(""")
    private val NOISE_FN_REGEX = Regex("""\bfloat\s+noise\s*\(""")
    private val CLOUDS_FN_REGEX = Regex("""\bfloat\s+clouds\s*\(""")

    private data class SandboxGlobal(val name: String, val decl: String, val assign: String)

    private val SANDBOX_GLOBALS = listOf(
        SandboxGlobal("time", "float time = 0.0;", "time = Controls.z;"),
        SandboxGlobal("u_time", "float u_time = 0.0;", "u_time = Controls.z;"),
        SandboxGlobal("resolution", "vec2 resolution = vec2(1.0);", "resolution = lux_size;"),
        SandboxGlobal("u_resolution", "vec2 u_resolution = vec2(1.0);", "u_resolution = lux_size;"),
        SandboxGlobal("mouse", "vec2 mouse = vec2(0.5);", "mouse = Motion.xy + 0.5;"),
        SandboxGlobal("u_mouse", "vec2 u_mouse = vec2(0.0);", "u_mouse = Motion.xy * lux_size;"),
        SandboxGlobal("surfacePosition", "vec2 surfacePosition = vec2(0.0);", "surfacePosition = lux_uv;"),
        SandboxGlobal("surfaceSize", "vec2 surfaceSize = vec2(1.0);", "surfaceSize = vec2(lux_size.x / lux_size.y, 1.0);"),
        SandboxGlobal("u_surfaceSize", "vec2 u_surfaceSize = vec2(1.0);", "u_surfaceSize = vec2(lux_size.x / lux_size.y, 1.0);"),
        SandboxGlobal("aspect", "float aspect = 1.0;", "aspect = lux_size.x / lux_size.y;")
    )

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
   - GLSL Sandbox / BoS:  void main() { ... gl_FragColor = ...; }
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
        if (LUX_FULL_VERSION_REGEX.containsMatchIn(raw) && raw.contains("ItemSampler") && VOID_MAIN_REGEX.containsMatchIn(raw)) {
            return raw
        }

        val sanitized = STRIP_EXTENSION_REGEX.replace(
            STRIP_PRECISION_REGEX.replace(STRIP_VERSION_REGEX.replace(raw, ""), ""),
            ""
        )
        val isMainImage = MAIN_IMAGE_REGEX.containsMatchIn(sanitized)
        val isCustomColor = !isMainImage && CUSTOM_COLOR_REGEX.containsMatchIn(sanitized)
        val isSandboxMain = !isMainImage && !isCustomColor &&
            SANDBOX_MAIN_REGEX.containsMatchIn(sanitized) &&
            GL_FRAG_COLOR_REGEX.containsMatchIn(sanitized)

        val activeSandboxGlobals = if (isSandboxMain) {
            val strippedUniforms = STRIP_SURFACE_POS_REGEX.replace(
                STRIP_COMPAT_UNIFORM_REGEX.replace(sanitized, ""),
                ""
            )
            SANDBOX_GLOBALS.filter { g ->
                val used = Regex("""\b${Regex.escape(g.name)}\b""").containsMatchIn(strippedUniforms)
                val topLevelDecl = Regex(
                    """^(?:const\s+)?(?:lowp\s+|mediump\s+|highp\s+)?(?:float|vec[234]|int)\s+${Regex.escape(g.name)}\s*[=;]""",
                    RegexOption.MULTILINE
                ).containsMatchIn(strippedUniforms)
                used && !topLevelDecl
            }
        } else {
            emptyList()
        }

        val userCode = if (isSandboxMain) {
            val stripped = STRIP_SURFACE_POS_REGEX.replace(
                STRIP_COMPAT_UNIFORM_REGEX.replace(sanitized, ""),
                ""
            )
            SANDBOX_MAIN_REGEX.replaceFirst(stripped, "void luxUserMain()")
        } else {
            sanitized
        }

        val userBody = when {
            isMainImage -> """
                vec4 lux_col = vec4(0.0);
                vec2 lux_fc = texCoord * lux_size + Motion.xy * lux_size.y;
                mainImage(lux_col, lux_fc);
                vec3 lux_rgb = mix(SecondaryColor.rgb, clamp(lux_col.rgb, 0.0, 1.0), PrimaryColor.a);
            """.trimIndent()
            isCustomColor -> """
                vec3 lux_col = customColor(lux_uv, Controls.z);
                vec3 lux_rgb = mix(SecondaryColor.rgb, clamp(lux_col, 0.0, 1.0), PrimaryColor.a);
            """.trimIndent()
            isSandboxMain -> buildString {
                appendLine("lux_user_frag = vec4(0.0);")
                appendLine("lux_user_fc = texCoord * lux_size + Motion.xy * lux_size.y;")
                for (g in activeSandboxGlobals) appendLine(g.assign)
                appendLine("luxUserMain();")
                append("vec3 lux_rgb = mix(SecondaryColor.rgb, clamp(lux_user_frag.rgb, 0.0, 1.0), PrimaryColor.a);")
            }
            else -> """
                float lux_power = pattern(lux_uv, Controls.z);
                vec3 lux_pat = mix(SecondaryColor.rgb, PrimaryColor.rgb, clamp(lux_power, 0.0, 1.0))
                    + vec3(max(0.0, lux_power - 0.82) * 0.75);
                vec3 lux_rgb = mix(SecondaryColor.rgb, lux_pat, PrimaryColor.a);
            """.trimIndent()
        }

        val helpers = if (!isMainImage && !isSandboxMain) {
            buildString {
                if (!HASH_FN_REGEX.containsMatchIn(sanitized)) {
                    appendLine("""
float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}""")
                }
                if (!HASH2_FN_REGEX.containsMatchIn(sanitized)) {
                    appendLine("""
vec2 hash2(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}""")
                }
                if (!NOISE_FN_REGEX.containsMatchIn(sanitized)) {
                    appendLine("""
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 u = fract(p);
    u = u * u * (3.0 - 2.0 * u);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), u.x),
        u.y
    );
}""")
                }
                if (!CLOUDS_FN_REGEX.containsMatchIn(sanitized)) {
                    appendLine("""
float clouds(vec2 p) {
    mat2 m = mat2(1.7, -1.2, 1.2, 1.7);
    return 0.55 * noise(p) + 0.28 * noise(m * p) + 0.17 * noise(m * m * p);
}""")
                }
            }
        } else {
            ""
        }

        val compatGlobals = when {
            isMainImage -> """
                #define iTime (Controls.z)
                #define iGlobalTime (Controls.z)
                #define iTimeDelta (0.0166667)
                #define iFrame (int(Controls.z * 60.0))
                #define iFrameRate (60.0)
                #define iSampleRate (44100.0)
                #define iDate (vec4(2026.0, 1.0, 1.0, Controls.z))
                #define iResolution (vec3(vec2(textureSize(ItemSampler, 0)), 1.0))
                #define iMouse (vec4(Motion.xy * vec2(textureSize(ItemSampler, 0)), 0.0, 0.0))
                #define texture2D texture
                #define textureCube texture
            """.trimIndent()
            isSandboxMain -> buildString {
                // Real globals let user functions shadow names like `time` cleanly.
                appendLine("vec4 lux_user_frag = vec4(0.0);")
                appendLine("vec2 lux_user_fc = vec2(0.0);")
                for (g in activeSandboxGlobals) appendLine(g.decl)
                appendLine("#define gl_FragColor lux_user_frag")
                appendLine("#define gl_FragCoord vec4(lux_user_fc, 0.0, 1.0)")
                appendLine("#define texture2D texture")
                append("#define textureCube texture")
            }
            else -> ""
        }

        val compatUndefs = when {
            isMainImage -> """
                #undef iTime
                #undef iGlobalTime
                #undef iTimeDelta
                #undef iFrame
                #undef iFrameRate
                #undef iSampleRate
                #undef iDate
                #undef iResolution
                #undef iMouse
                #undef texture2D
                #undef textureCube
            """.trimIndent()
            isSandboxMain -> """
                #undef gl_FragColor
                #undef gl_FragCoord
                #undef texture2D
                #undef textureCube
            """.trimIndent()
            else -> ""
        }

        // Keep mask helper above user code and prefix main() locals so Shadertoy #defines cannot collide.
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
layout(location = 0) out vec4 luxFragColor;

float luxSampleMaskAlpha(vec2 luxUv, vec2 luxPx) {
    float luxA = texture(ItemSampler, luxUv).a;
    if (luxA >= 0.004) return luxA;
    float luxL = texture(ItemSampler, luxUv + vec2(-luxPx.x, 0.0)).a;
    float luxR = texture(ItemSampler, luxUv + vec2(luxPx.x, 0.0)).a;
    float luxU = texture(ItemSampler, luxUv + vec2(0.0, luxPx.y)).a;
    float luxD = texture(ItemSampler, luxUv + vec2(0.0, -luxPx.y)).a;
    return max(luxA, max(min(luxL, luxR), min(luxU, luxD)));
}

$helpers
$compatGlobals

$userCode

$compatUndefs

void main() {
    vec2 lux_size = vec2(textureSize(ItemSampler, 0));
    vec2 lux_px = 1.0 / lux_size;
    vec4 lux_src = texture(ItemSampler, texCoord);
    if (lux_src.a < 0.004) {
        vec4 lux_l = texture(ItemSampler, texCoord + vec2(-lux_px.x, 0.0));
        vec4 lux_r = texture(ItemSampler, texCoord + vec2(lux_px.x, 0.0));
        vec4 lux_u = texture(ItemSampler, texCoord + vec2(0.0, lux_px.y));
        vec4 lux_d = texture(ItemSampler, texCoord + vec2(0.0, -lux_px.y));
        float lux_bridge = max(min(lux_l.a, lux_r.a), min(lux_u.a, lux_d.a));
        if (lux_bridge < 0.5) discard;
        float lux_w = max(lux_l.a + lux_r.a + lux_u.a + lux_d.a, 0.001);
        lux_src = vec4((lux_l.rgb * lux_l.a + lux_r.rgb * lux_r.a + lux_u.rgb * lux_u.a + lux_d.rgb * lux_d.a) / lux_w, lux_bridge);
    }

    vec2 lux_uv = (texCoord - 0.5) * vec2(lux_size.x / lux_size.y, 1.0) + Motion.xy;

    $userBody

    float lux_edge = 0.0;
    if (OutlineColor.a > 0.5) {
        vec2 lux_step = vec2(max(1.0, round(lux_size.y / 520.0))) * lux_px;
        float lux_cov = 1.0;
        for (int lux_i = -1; lux_i <= 1; lux_i++) {
            for (int lux_j = -1; lux_j <= 1; lux_j++) {
                if (lux_i == 0 && lux_j == 0) continue;
                lux_cov = min(lux_cov, luxSampleMaskAlpha(texCoord + vec2(lux_i, lux_j) * lux_step, lux_px));
            }
        }
        lux_edge = 1.0 - smoothstep(0.01, 0.65, lux_cov);
    }

    vec3 lux_blend = mix(lux_rgb, lux_src.rgb, SecondaryColor.a);
    vec3 lux_final = mix(lux_blend, OutlineColor.rgb, lux_edge);

    luxFragColor = vec4(lux_final, lux_src.a * Controls.x);
}
"""
    }
}
