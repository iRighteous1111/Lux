package dev.lux.features.impl.cosmetics.chams

import com.mojang.blaze3d.ProjectionType
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.buffers.GpuBufferSlice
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
import net.minecraft.client.renderer.SubmitNodeCollection
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.SubmitNodeStorage
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.resources.model.geometry.ItemQuads
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemDisplayContext
import org.joml.Matrix4f
import org.joml.Vector4f
import org.joml.Vector4fc
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Optional
import java.util.OptionalDouble
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

object HeldChams : Feature("Renders screen-space green-screen shader chams with smooth parallax on held items.") {
    private const val UNIFORM_SIZE = 80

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
        .withColorTargetState(ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, 7))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .build()

    @JvmField
    val MEDIA_PIPELINE: RenderPipeline = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "pipeline/held_media"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "core/held_media"))
        .withBindGroupLayout(
            BindGroupLayout.builder()
                .withUniform("ItemSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                .withUniform("MediaSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                .withUniform("Chams", UniformType.UNIFORM_BUFFER)
                .build()
        )
        .withColorTargetState(ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, 7))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .build()

    private class CaptureBatch(
        val modelView: Matrix4f,
        val projection: GpuBufferSlice?,
        val projectionType: ProjectionType,
        val lighting: GpuBufferSlice?,
        val fog: GpuBufferSlice?,
        val storage: SubmitNodeStorage
    )

    private val values: ByteBuffer = ByteBuffer.allocateDirect(UNIFORM_SIZE).order(ByteOrder.nativeOrder())
    private val storagePool = ArrayList<SubmitNodeStorage>()
    private val batches = ArrayList<CaptureBatch>()
    private var lastFrame = 0L
    private var shaderSeconds = 0.0
    private var hasTracking = false
    private var prevYaw = 0f
    private var prevPitch = 0f
    private var prevX = 0.0
    private var prevY = 0.0
    private var prevZ = 0.0
    private var targetX = 0.0
    private var targetY = 0.0
    private var smoothX = 0.0
    private var smoothY = 0.0
    private var mask: TextureTarget? = null
    private var parameters: GpuBuffer? = null
    private var inHandPass = false
    private var uniformsUpdatedThisPass = false

    @JvmStatic
    fun beginHandPass() {
        clearPendingBatches()
        uniformsUpdatedThisPass = false
        inHandPass = ConfigManager.config.chams && RenderSystem.getCompiledPipelineNullable(PIPELINE) != null
    }

    @JvmStatic
    fun endHandPass(renderer: GameRenderer, camera: CameraRenderState, depth: GpuTextureView) {
        inHandPass = false
        try {
            if (batches.isNotEmpty()) {
                draw(renderer, camera, depth)
            }
        } finally {
            clearPendingBatches()
        }
    }

    @JvmStatic
    fun collect(normal: SubmitNodeCollector): SubmitNodeCollector {
        if (!inHandPass || isOwnCollector(normal)) return normal
        return acquireStorage()
    }

    @JvmStatic
    fun redirectDirectItem(
        target: SubmitNodeCollection,
        poseStack: PoseStack,
        displayContext: ItemDisplayContext,
        light: Int,
        overlay: Int,
        outlineColor: Int,
        tintLayers: IntArray,
        itemQuads: ItemQuads,
        foilType: ItemStackRenderState.FoilType
    ): Boolean {
        if (!inHandPass || isOwnCollection(target)) return false
        acquireStorage().submitItem(poseStack, displayContext, light, overlay, outlineColor, tintLayers, itemQuads, foilType)
        return true
    }

    @JvmStatic
    fun draw(renderer: GameRenderer, camera: CameraRenderState, depth: GpuTextureView) {
        if (batches.isEmpty()) return
        val wasInHandPass = inHandPass
        inHandPass = false

        try {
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

            // Replay each batch with the matrices and lighting active at submit time so mods overriding ModelView don't jitter.
            val prevLighting = RenderSystem.getShaderLights()
            val prevFog = RenderSystem.getShaderFog()
            RenderSystem.backupProjectionMatrix()
            val mv = RenderSystem.getModelViewStack()
            var drewAny = false

            try {
                for (batch in batches) {
                    mv.pushMatrix()
                    try {
                        mv.set(batch.modelView)
                        if (batch.projection != null) {
                            RenderSystem.setProjectionMatrix(batch.projection, batch.projectionType)
                        }
                        if (batch.lighting != null) {
                            RenderSystem.setShaderLights(batch.lighting)
                        }
                        if (batch.fog != null) {
                            RenderSystem.setShaderFog(batch.fog)
                        }

                        renderer.featureRenderDispatcher().prepareFrame(batch.storage).use { frame ->
                            if (frame.isEmpty) return@use
                            val clearColor: Optional<Vector4fc> = if (!drewAny) Optional.of(Vector4f(0f, 0f, 0f, 0f)) else Optional.empty()
                            drewAny = true
                            // Reuse hand depth to keep ordinary arms and maps in front of occluded pixels.
                            gpu.createCommandEncoder().createRenderPass(
                                { "Held item mask" },
                                maskColor,
                                clearColor,
                                depth,
                                OptionalDouble.empty()
                            ).use { pass ->
                                RenderSystem.bindDefaultUniforms(pass)
                                FeatureRenderDispatcher.renderAllFeatures(pass, frame)
                            }
                        }
                    } finally {
                        mv.popMatrix()
                    }
                }
            } finally {
                RenderSystem.restoreProjectionMatrix()
                if (prevLighting != null) RenderSystem.setShaderLights(prevLighting)
                if (prevFog != null) RenderSystem.setShaderFog(prevFog)
            }

            if (!drewAny) return

            val customSource = ConfigManager.config.chamsCustomSource
            val media = if (customSource.startsWith("media:")) ChamsCustomRegistry.resolveMedia(customSource) else null
            val mediaView = media?.textureViewAt(shaderSeconds)
            val activeMedia = if (media != null && mediaView != null && RenderSystem.getCompiledPipelineNullable(MEDIA_PIPELINE) != null) {
                media to mediaView
            } else {
                null
            }
            val customPipeline = if (activeMedia == null && customSource.startsWith("glsl:")) {
                ChamsCustomRegistry.resolveShader(customSource, gpu)
            } else {
                null
            }

            if (!uniformsUpdatedThisPass) {
                updateUniforms(camera, activeMedia?.first?.aspect ?: 0f)
                uniformsUpdatedThisPass = true
            }

            val buffer = parameters ?: return
            val encoder = gpu.createCommandEncoder()
            encoder.writeToBuffer(buffer.slice(), values)
            encoder.createRenderPass({ "Held item composite" }, targetColor, Optional.empty()).use { pass ->
                when {
                    activeMedia != null -> {
                        pass.setPipeline(RenderSystem.getCompiledPipeline(MEDIA_PIPELINE))
                        pass.setUniform(
                            "ItemSampler",
                            maskColor,
                            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
                        )
                        pass.setUniform(
                            "MediaSampler",
                            activeMedia.second,
                            RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR)
                        )
                    }
                    customPipeline != null -> {
                        pass.setPipeline(customPipeline)
                        pass.setUniform(
                            "ItemSampler",
                            maskColor,
                            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
                        )
                    }
                    else -> {
                        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE))
                        pass.setUniform(
                            "ItemSampler",
                            maskColor,
                            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
                        )
                    }
                }
                pass.setUniform("Chams", buffer)
                pass.draw(3, 1, 0, 0)
            }
        } finally {
            clearPendingBatches()
            inHandPass = wasInHandPass
        }
    }

    private fun isOwnCollector(collector: SubmitNodeCollector): Boolean {
        if (collector is SubmitNodeCollection) return isOwnCollection(collector)
        return batches.any { it.storage === collector }
    }

    private fun isOwnCollection(collection: SubmitNodeCollection): Boolean {
        return batches.any { batch ->
            batch.storage.submitsPerOrder.values.any { it === collection }
        }
    }

    private fun acquireStorage(): SubmitNodeStorage {
        val mv = RenderSystem.getModelViewMatrixCopy()
        val proj = RenderSystem.getProjectionMatrixBuffer()
        val projType = RenderSystem.getProjectionType()
        val lighting = RenderSystem.getShaderLights()
        val fog = RenderSystem.getShaderFog()

        val last = batches.lastOrNull()
        if (last != null &&
            last.modelView.equals(mv, 1e-6f) &&
            last.projection === proj &&
            last.projectionType == projType &&
            last.lighting === lighting &&
            last.fog === fog
        ) {
            return last.storage
        }

        val index = batches.size
        val storage = if (index < storagePool.size) {
            storagePool[index]
        } else {
            SubmitNodeStorage().also { storagePool.add(it) }
        }
        batches.add(CaptureBatch(mv, proj, projType, lighting, fog, storage))
        return storage
    }

    private fun clearPendingBatches() {
        for (batch in batches) {
            batch.storage.drainPhases { phase ->
                phase.sortInto { _, _ -> }
            }
        }
        batches.clear()
    }

    private fun updateUniforms(camera: CameraRenderState, mediaAspect: Float = 0f) {
        val currentConfig = ConfigManager.config
        val now = System.nanoTime()
        val dt = if (lastFrame != 0L) min(0.1, (now - lastFrame) * 1e-9) else 0.0
        if (currentConfig.chamsAnimate && lastFrame != 0L) {
            shaderSeconds += dt * (currentConfig.chamsSpeed / 100.0)
        }
        lastFrame = now

        val yaw = camera.yRot
        val pitch = camera.xRot
        val pos = camera.pos
        val dx = pos.x - prevX
        val dy = pos.y - prevY
        val dz = pos.z - prevZ
        if (!hasTracking || dx * dx + dy * dy + dz * dz > 16.0) {
            prevYaw = yaw
            prevPitch = pitch
            prevX = pos.x
            prevY = pos.y
            prevZ = pos.z
            hasTracking = true
        } else {
            var dYaw = (yaw - prevYaw) % 360f
            if (dYaw > 180f) dYaw -= 360f
            if (dYaw < -180f) dYaw += 360f
            val dPitch = pitch - prevPitch
            if (dYaw.isFinite() && dPitch.isFinite()) {
                val motionScale = currentConfig.chamsMotion / 100.0

                targetX += dYaw * 0.0042 * motionScale
                targetY -= dPitch * 0.0042 * motionScale

                val yawRad = Math.toRadians(yaw.toDouble())
                val strafe = dx * (-cos(yawRad)) + dz * (-sin(yawRad))
                targetX += strafe * 0.032 * motionScale
                targetY += dy * 0.038 * motionScale
            }

            prevYaw = yaw
            prevPitch = pitch
            prevX = pos.x
            prevY = pos.y
            prevZ = pos.z
        }

        val damping = if (dt > 0.0) 1.0 - exp(-dt * 8.5) else 1.0
        smoothX += (targetX - smoothX) * damping
        smoothY += (targetY - smoothY) * damping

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
            .putFloat(mediaAspect)
        values.putFloat(smoothX.toFloat())
            .putFloat(smoothY.toFloat())
            .putFloat(0f)
            .putFloat(0f)
        values.flip()
    }

    @JvmStatic
    fun close() {
        clearPendingBatches()
        storagePool.clear()
        ChamsCustomRegistry.closeGpuResources()
        mask?.destroyBuffers()
        parameters?.close()
        mask = null
        parameters = null
        inHandPass = false
        uniformsUpdatedThisPass = false
        hasTracking = false
        lastFrame = 0L
        targetX = 0.0
        targetY = 0.0
        smoothX = 0.0
        smoothY = 0.0
    }
}
