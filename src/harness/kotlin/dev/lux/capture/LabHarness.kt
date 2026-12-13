package dev.lux.capture

import dev.lux.config.ConfigManager
import dev.lux.config.LuxConfig
import dev.lux.ui.clickgui.ClickGuiScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.Screenshot
import net.minecraft.world.Difficulty
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.SwingAnimation
import net.minecraft.world.level.GameType
import net.minecraft.world.level.LevelSettings
import net.minecraft.world.level.WorldDataConfiguration
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.WorldOptions
import net.minecraft.world.level.levelgen.presets.WorldPresets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max

object LabHarness {
    private var opened = false
    private var tick = 0
    private var total = 0
    private var frame = 0
    private var nextCaptureNanos = 0L
    private val io = Executors.newFixedThreadPool(3)
    private val dir: Path = Path.of("frames-${System.currentTimeMillis()}")

    @JvmStatic
    fun tick() {
        val mc = Minecraft.getInstance()
        if (++total % 100 == 0) println("LAB $total ${mc.gui.screen()} $tick")
        if (total > 1200) {
            mc.stop()
            return
        }
        if (!mc.isGameLoadFinished || mc.gui.overlay() != null) return
        mc.options.pauseOnLostFocus = false

        if (!opened) {
            val titleScreen = mc.gui.screen() ?: return
            opened = true
            ConfigManager.config = LuxConfig()
            Files.createDirectories(dir)
            val flows = mc.createWorldOpenFlows()
            flows.createFreshLevel(
                "Lab-${System.currentTimeMillis()}",
                LevelSettings(
                    "Lab",
                    GameType.CREATIVE,
                    LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                    true,
                    WorldDataConfiguration.DEFAULT
                ),
                WorldOptions(42, false, false),
                WorldPresets::createTestWorldDimensions,
                titleScreen
            )
            return
        }

        val player = mc.player ?: return
        val currentScreen = mc.gui.screen()
        if (currentScreen != null && currentScreen !is ClickGuiScreen) return

        if (++tick == 10) {
            val sword = ItemStack(Items.DIAMOND_SWORD)
            mc.gameMode?.handleCreativeModeItemAdd(sword, 36)
            player.setItemInHand(InteractionHand.MAIN_HAND, sword)
            player.xRot = 72f
            player.yRot = 30f
            val server = mc.singleplayerServer
            val center = player.blockPosition().below()
            server?.execute {
                for (x in -7..7) {
                    for (z in -7..7) {
                        val tile = if (((x + z) and 1) == 0) Blocks.POLISHED_BLACKSTONE else Blocks.POLISHED_ANDESITE
                        server.overworld().setBlockAndUpdate(center.offset(x, 0, z), tile.defaultBlockState())
                    }
                }
            }
        }

        val config = ConfigManager.config
        if (tick in setOf(86, 140, 195)) {
            player.jumpFromGround()
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true)
        }
        if (tick in 95..125) {
            player.yRot += 2.2f
        }
        if (tick == 135) {
            config.chamsShader = 4
            config.chamsPrimaryColor = 0xff4acc
            config.jumpShape = 2
        }
        if (tick == 190) {
            config.jumpShape = 1
            config.jumpMatchChams = true
        }
        if (tick == 240) mc.gui.setScreen(ClickGuiScreen())
        if (currentScreen is ClickGuiScreen) {
            when (tick) {
                250 -> currentScreen.clickAt(224, 108)
                260 -> currentScreen.clickAt(242, 133)
                272 -> currentScreen.onClose()
            }
        }
        if (tick == 280) {
            config.chamsOpacity = 55
            config.chamsTextureBlend = 35
        }
        if (tick == 320) finish(mc)
    }

    private fun finish(mc: Minecraft) {
        io.shutdown()
        io.awaitTermination(60, TimeUnit.SECONDS)
        println("LAB DONE $frame")
        mc.stop()
    }

    @JvmStatic
    fun capture() {
        if (tick < 70 || tick >= 310 || System.nanoTime() < nextCaptureNanos) return
        val interval = 33_333_333L
        nextCaptureNanos = max(nextCaptureNanos, System.nanoTime() - interval * 3 / 4) + interval
        println("FRAME $frame $tick ${System.nanoTime()}")
        val file = dir.resolve(String.format("%05d.png", frame++))
        Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget()) { image ->
            io.submit {
                try {
                    image.use { it.writeToFile(file) }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
