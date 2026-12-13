package dev.lux.features.impl.cosmetics.jumpcircle

import dev.lux.config.ConfigManager
import dev.lux.config.Profile
import dev.lux.utils.ColorUtils
import dev.lux.utils.MathUtils
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.particle.SingleQuadParticle
import net.minecraft.client.renderer.state.level.QuadParticleRenderState
import net.minecraft.data.AtlasIds
import org.joml.Quaternionf
import kotlin.math.min

class JumpHaloParticle(
    mc: Minecraft,
    x: Double,
    y: Double,
    z: Double,
    color: Int,
    profile: Profile,
    private val intensity: Float,
    core: Boolean
) : SingleQuadParticle(
    mc.level!!,
    x,
    y,
    z,
    mc.atlasManager.getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(JumpShape.byIndex(profile.shape).sprite(core))
) {
    private val radius = profile.radius

    init {
        hasPhysics = false
        lifetime = profile.ticks
        setBoundingBox(boundingBox.inflate(radius * 0.16))
        setColor(ColorUtils.redFloat(color), ColorUtils.greenFloat(color), ColorUtils.blueFloat(color))
        setAlpha(intensity)
    }

    override fun tick() {
        if (++age >= lifetime || !ConfigManager.currentProfile().ring) {
            remove()
        }
    }

    override fun getQuadSize(partial: Float): Float =
        (MathUtils.jumpRingRadius(min(1.0, (age + partial).toDouble() / lifetime), radius) / 0.66).toFloat()

    override fun extract(state: QuadParticleRenderState, camera: Camera, partial: Float) {
        setAlpha(intensity * ((1f - (age + partial) / lifetime) * 1.8f).coerceIn(0f, 1f))
        extractRotatedQuad(state, camera, Quaternionf().rotationX((-Math.PI / 2.0).toFloat()), partial)
    }

    override fun getLightCoords(partial: Float): Int = 0xf000f0

    override fun getLayer(): Layer = Layer.TRANSLUCENT
}
