package dev.lux.features.impl.cosmetics.chams

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.renderpearl.api.textures.GpuTextureView
import net.minecraft.client.renderer.texture.DynamicTexture
import org.w3c.dom.Element
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.file.Path
import java.util.Locale
import javax.imageio.ImageIO
import javax.imageio.metadata.IIOMetadataNode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object ChamsMediaLoader {
    private const val MAX_STATIC_DIM = 1024
    private const val MAX_GIF_DIM = 512
    private const val MAX_GIF_FRAMES = 240
    private const val MAX_GIF_PIXELS = 24_000_000.0

    class MediaFrame(val texture: DynamicTexture, val durationSeconds: Double)

    class LoadedMedia(val frames: List<MediaFrame>, val aspect: Float) : AutoCloseable {
        val totalDuration: Double = frames.sumOf { it.durationSeconds }

        fun textureViewAt(elapsedSeconds: Double): GpuTextureView? {
            if (frames.isEmpty()) return null
            if (frames.size == 1 || totalDuration <= 0.0) return frames[0].texture.textureView
            var cursor = ((elapsedSeconds % totalDuration) + totalDuration) % totalDuration
            for (frame in frames) {
                if (cursor < frame.durationSeconds) return frame.texture.textureView
                cursor -= frame.durationSeconds
            }
            return frames.last().texture.textureView
        }

        override fun close() {
            for (frame in frames) {
                frame.texture.close()
            }
        }
    }

    fun load(path: Path): LoadedMedia {
        val ext = path.fileName.toString().substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext == "gif") loadGif(path) else loadStaticImage(path)
    }

    private fun loadStaticImage(path: Path): LoadedMedia {
        val raw = ImageIO.read(path.toFile()) ?: throw IllegalStateException("Unsupported image: ${path.fileName}")
        val scale = min(1.0, MAX_STATIC_DIM.toDouble() / max(raw.width, raw.height))
        val targetW = max(1, (raw.width * scale).roundToInt())
        val targetH = max(1, (raw.height * scale).roundToInt())
        val scaled = if (scale < 1.0 || raw.type != BufferedImage.TYPE_INT_ARGB) {
            drawScaled(raw, targetW, targetH)
        } else {
            raw
        }
        val texture = uploadFrame(scaled, "Lux chams media")
        return LoadedMedia(listOf(MediaFrame(texture, 1.0)), raw.width.toFloat() / max(1, raw.height).toFloat())
    }

    private fun loadGif(path: Path): LoadedMedia {
        val readers = ImageIO.getImageReadersByFormatName("gif")
        if (!readers.hasNext()) throw IllegalStateException("No GIF ImageIO reader available")
        val reader = readers.next()
        try {
            ImageIO.createImageInputStream(path.toFile()).use { input ->
                reader.setInput(input, false)
                val firstFrame = reader.read(0)
                val streamMeta = reader.streamMetadata?.getAsTree("javax_imageio_gif_stream_1.0") as? IIOMetadataNode
                val screenDesc = findNode(streamMeta, "LogicalScreenDescriptor")
                val canvasW = screenDesc?.getAttribute("logicalScreenWidth")?.toIntOrNull()?.takeIf { it > 0 } ?: firstFrame.width
                val canvasH = screenDesc?.getAttribute("logicalScreenHeight")?.toIntOrNull()?.takeIf { it > 0 } ?: firstFrame.height

                val rawCount = runCatching { reader.getNumImages(true) }.getOrElse { 1 }.coerceIn(1, MAX_GIF_FRAMES)
                val dimScale = min(1.0, MAX_GIF_DIM.toDouble() / max(canvasW, canvasH))
                val budgetScale = sqrt(MAX_GIF_PIXELS / (canvasW.toDouble() * canvasH * rawCount))
                val scale = min(dimScale, min(1.0, budgetScale))
                val targetW = max(1, (canvasW * scale).roundToInt())
                val targetH = max(1, (canvasH * scale).roundToInt())

                val canvas = BufferedImage(canvasW, canvasH, BufferedImage.TYPE_INT_ARGB)
                val frames = ArrayList<MediaFrame>(rawCount)
                try {
                    for (i in 0 until rawCount) {
                        val img = if (i == 0) firstFrame else reader.read(i)
                        val meta = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0") as? IIOMetadataNode
                        val descriptor = findNode(meta, "ImageDescriptor")
                        val gce = findNode(meta, "GraphicControlExtension")

                        val left = descriptor?.getAttribute("imageLeftPosition")?.toIntOrNull() ?: 0
                        val top = descriptor?.getAttribute("imageTopPosition")?.toIntOrNull() ?: 0
                        val delayCs = gce?.getAttribute("delayTime")?.toIntOrNull() ?: 10
                        val duration = if (delayCs <= 1) 0.1 else delayCs / 100.0
                        val disposal = gce?.getAttribute("disposalMethod") ?: "none"

                        val previous = if (disposal == "restoreToPrevious") copyImage(canvas) else null

                        val g = canvas.createGraphics()
                        g.drawImage(img, left, top, null)
                        g.dispose()

                        val uploadImg = if (targetW != canvasW || targetH != canvasH) {
                            drawScaled(canvas, targetW, targetH)
                        } else {
                            canvas
                        }
                        frames.add(MediaFrame(uploadFrame(uploadImg, "Lux chams gif $i"), duration))

                        when (disposal) {
                            "restoreToBackgroundColor" -> {
                                val clearG = canvas.createGraphics()
                                clearG.composite = AlphaComposite.Clear
                                clearG.color = Color(0, 0, 0, 0)
                                clearG.fillRect(left, top, img.width, img.height)
                                clearG.dispose()
                            }
                            "restoreToPrevious" -> if (previous != null) {
                                val restoreG = canvas.createGraphics()
                                restoreG.composite = AlphaComposite.Src
                                restoreG.drawImage(previous, 0, 0, null)
                                restoreG.dispose()
                            }
                        }
                    }
                } catch (e: Throwable) {
                    frames.forEach { it.texture.close() }
                    throw e
                }
                return LoadedMedia(frames, canvasW.toFloat() / max(1, canvasH).toFloat())
            }
        } finally {
            reader.dispose()
        }
    }

    private fun uploadFrame(image: BufferedImage, label: String): DynamicTexture {
        val w = image.width
        val h = image.height
        val native = NativeImage(w, h, false)
        for (y in 0 until h) {
            for (x in 0 until w) {
                native.setPixel(x, y, image.getRGB(x, y))
            }
        }
        val texture = DynamicTexture({ label }, native)
        texture.upload()
        return texture
    }

    private fun drawScaled(src: BufferedImage, w: Int, h: Int): BufferedImage {
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(src, 0, 0, w, h, null)
        g.dispose()
        return out
    }

    private fun copyImage(src: BufferedImage): BufferedImage {
        val out = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.drawImage(src, 0, 0, null)
        g.dispose()
        return out
    }

    private fun findNode(root: IIOMetadataNode?, name: String): Element? {
        if (root == null) return null
        val nodes = root.getElementsByTagName(name)
        return if (nodes.length > 0) nodes.item(0) as? Element else null
    }
}
