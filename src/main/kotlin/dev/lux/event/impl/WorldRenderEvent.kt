package dev.lux.event.impl

import dev.lux.event.Event
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.state.level.CameraRenderState

class WorldRenderEvent(
    val camera: CameraRenderState,
    val collector: SubmitNodeCollector
) : Event()
