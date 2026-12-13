package dev.lux.features.impl.cosmetics.jumpcircle

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import dev.lux.Lux
import dev.lux.mixin.RenderTypeAccessor
import dev.lux.utils.ColorUtils
import dev.lux.utils.MathUtils
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.resources.Identifier
import java.util.Optional
import kotlin.math.roundToInt

object JumpCircleRenderer {
    @JvmField
    val PIPELINES: Array<RenderPipeline> = Array(JumpShape.entries.size) { index ->
        val shape = JumpShape.entries[index]
        RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "pipeline/jump_circle_${shape.name.lowercase()}"))
            .withVertexShader(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "core/jump_circle"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(Lux.MOD_ID, "core/jump_circle"))
            .withShaderDefine("LUX_SHAPE", shape.ordinal)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, 7))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build()
    }

    private val renderTypes: Array<RenderType> by lazy {
        Array(JumpShape.entries.size) { index ->
            val shape = JumpShape.entries[index]
            RenderTypeAccessor.`lux$create`(
                "lux_jump_circle_${shape.name.lowercase()}",
                RenderSetup.builder(PIPELINES[index]).sortOnUpload().createRenderSetup()
            )
        }
    }

    private val poseStack = PoseStack()

    fun render(
        camera: CameraRenderState,
        collector: SubmitNodeCollector,
        rings: List<JumpCircle.ActiveRing>,
        nowNanos: Long
    ) {
        if (rings.isEmpty()) return

        val camX = camera.pos.x
        val camY = camera.pos.y
        val camZ = camera.pos.z

        for (shape in JumpShape.entries) {
            val shapeRings = rings.filter { it.shape == shape }
            if (shapeRings.isEmpty()) continue

            collector.submitCustomGeometry(poseStack, renderTypes[shape.ordinal]) { pose, consumer ->
                for (ring in shapeRings) {
                    val progress = ((nowNanos - ring.startNanos).toDouble() / ring.durationNanos).coerceIn(0.0, 1.0)
                    val radius = MathUtils.jumpRingRadius(progress, ring.radiusTenths).toFloat()
                    val quadHalf = radius + 0.25f
                    val radiusMm = (radius * 1000f).roundToInt().coerceIn(0, 32767)
                    val glowScaled = (ring.glow * 10000f).roundToInt().coerceIn(0, 32767)
                    val alpha = ((1.0 - progress) * 1.8).toFloat().coerceIn(0f, 1f)

                    val r = ColorUtils.redFloat(ring.color)
                    val g = ColorUtils.greenFloat(ring.color)
                    val b = ColorUtils.blueFloat(ring.color)

                    val rx = (ring.x - camX).toFloat()
                    val ry = (ring.y - camY).toFloat()
                    val rz = (ring.z - camZ).toFloat()

                    consumer.addVertex(pose, rx - quadHalf, ry, rz - quadHalf)
                        .setUv(-quadHalf, -quadHalf)
                        .setUv2(radiusMm, glowScaled)
                        .setColor(r, g, b, alpha)
                    consumer.addVertex(pose, rx - quadHalf, ry, rz + quadHalf)
                        .setUv(-quadHalf, quadHalf)
                        .setUv2(radiusMm, glowScaled)
                        .setColor(r, g, b, alpha)
                    consumer.addVertex(pose, rx + quadHalf, ry, rz + quadHalf)
                        .setUv(quadHalf, quadHalf)
                        .setUv2(radiusMm, glowScaled)
                        .setColor(r, g, b, alpha)
                    consumer.addVertex(pose, rx + quadHalf, ry, rz - quadHalf)
                        .setUv(quadHalf, -quadHalf)
                        .setUv2(radiusMm, glowScaled)
                        .setColor(r, g, b, alpha)
                }
            }
        }
    }
}
