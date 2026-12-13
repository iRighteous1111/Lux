package dev.lux.features.impl.cosmetics.chams

import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.pipeline.BindGroupLayout
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.mojang.renderpearl.api.pipeline.UniformType
import com.mojang.renderpearl.api.textures.FilterMode
import com.mojang.renderpearl.api.textures.GpuTextureView
import dev.lux.Lux
import dev.lux.config.ConfigManager
import dev.lux.features.Feature
import dev.lux.utils.ColorUtils
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.SubmitNodeStorage
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.resources.Identifier
import org.joml.Matrix4f
import org.joml.Vector4f
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Optional
import java.util.OptionalDouble
import kotlin.math.abs
import kotlin.math.min

object HeldChams : Feature("Renders world-locked green-screen shader chams on held first-person items.") {
    private const val UNIFORM_SIZE = 128

    @JvmField
    val PIPELINE: RenderPipeline = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "pipeline/held"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "core/held"))
        .withBindGroupLayout(
            BindGroupLayout.builder()
                .withUniform("ItemSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                .withUniform("Chams", UniformType.UNIFORM_BUFFER)
                .build()
        )
        .withColorTargetState(
            ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, 7)
        )
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .build()

    private val values: ByteBuffer = ByteBuffer.allocateDirect(UNIFORM_SIZE).order(ByteOrder.nativeOrder())
    private val invViewProj = Matrix4f()
    private val items = SubmitNodeStorage()
    private var lastFrame = 0L
    private var shaderSeconds = 0.0
    private var mask: TextureTarget? = null
    private var parameters: GpuBuffer? = null
    private var pending = false

    @JvmStatic
    fun collect(normal: SubmitNodeCollector): SubmitNodeCollector {
        if (!ConfigManager.config.chams || RenderSystem.getCompiledPipelineNullable(PIPELINE) == null) {
            return normal
        }
        pending = true
        return items
    }

    @JvmStatic
    fun draw(renderer: GameRenderer, camera: CameraRenderState, depth: GpuTextureView) {
        if (!pending) return
        pending = false

        val target = renderer.mainRenderTarget()
        val gpu = RenderSystem.getDevice()
        var currentMask = mask
        if (currentMask == null) {
            currentMask = TextureTarget("Held item mask", target.width, target.height, GpuFormat.RGBA8_UNORM, null)
            mask = currentMask
            parameters = gpu.createBuffer({ "Chams" }, GpuBuffer.USAGE_UNIFORM or GpuBuffer.USAGE_COPY_DST, UNIFORM_SIZE.toLong())
        } else if (currentMask.width != target.width || currentMask.height != target.height) {
            currentMask.resize(target.width, target.height)
        }

        val maskColor = currentMask.colorTextureView ?: return
        val targetColor = target.colorTextureView ?: return

        // Reuse hand depth to keep ordinary arms and maps in front of occluded pixels.
        val encoder = gpu.createCommandEncoder()
        renderer.featureRenderDispatcher().prepareFrame(items).use { frame ->
            encoder.createRenderPass(
                { "Held item mask" },
                maskColor,
                Optional.of(Vector4f(0f, 0f, 0f, 0f)),
                depth,
                OptionalDouble.empty()
            ).use { pass ->
                RenderSystem.bindDefaultUniforms(pass)
                FeatureRenderDispatcher.renderAllFeatures(pass, frame)
            }
        }

        val currentConfig = ConfigManager.config
        val now = System.nanoTime()
        if (currentConfig.chamsAnimate && lastFrame != 0L) {
            shaderSeconds += min(0.1, (now - lastFrame) * 1e-9)
        }
        lastFrame = now

        invViewProj.set(camera.projectionMatrix).mul(camera.viewRotationMatrix)
        if (abs(invViewProj.determinant()) > 1e-6f) {
            invViewProj.invert()
        } else {
            invViewProj.identity()
        }

        values.clear()
        values.putFloat(ColorUtils.redFloat(currentConfig.chamsPrimaryColor))
            .putFloat(ColorUtils.greenFloat(currentConfig.chamsPrimaryColor))
            .putFloat(ColorUtils.blueFloat(currentConfig.chamsPrimaryColor))
            .putFloat(currentConfig.chamsEffectStrength / 100f)
        values.putFloat(ColorUtils.redFloat(currentConfig.chamsBackgroundColor))
            .putFloat(ColorUtils.greenFloat(currentConfig.chamsBackgroundColor))
            .putFloat(ColorUtils.blueFloat(currentConfig.chamsBackgroundColor))
            .putFloat(currentConfig.chamsTextureBlend / 100f)
        values.putFloat(ColorUtils.redFloat(currentConfig.chamsOutlineColor))
            .putFloat(ColorUtils.greenFloat(currentConfig.chamsOutlineColor))
            .putFloat(ColorUtils.blueFloat(currentConfig.chamsOutlineColor))
            .putFloat(if (currentConfig.chamsOutline) 1f else 0f)
        values.putFloat(currentConfig.chamsOpacity / 100f)
            .putFloat(currentConfig.chamsShader.toFloat())
            .putFloat(shaderSeconds.toFloat())
            .putFloat(0f)
        invViewProj.get(64, values)
        values.position(0)
        values.limit(UNIFORM_SIZE)

        val buffer = parameters ?: return
        encoder.writeToBuffer(buffer.slice(), values)
        encoder.createRenderPass({ "Held item composite" }, targetColor, Optional.empty()).use { pass ->
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE))
            pass.setUniform(
                "ItemSampler",
                maskColor,
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
            )
            pass.setUniform("Chams", buffer)
            pass.draw(3, 1, 0, 0)
        }
    }

    @JvmStatic
    fun close() {
        mask?.destroyBuffers()
        parameters?.close()
        mask = null
        parameters = null
        pending = false
    }
}
