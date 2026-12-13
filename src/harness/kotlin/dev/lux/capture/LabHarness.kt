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
    private val motionReview = java.lang.Boolean.getBoolean("lux.motion")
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
            player.xRot = 82f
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
        if (motionReview) {
            when (tick) {
                118 -> config.active = 1
                155 -> config.active = 2
                192 -> config.active = 0
                232 -> mc.gui.setScreen(ClickGuiScreen())
            }
            if (currentScreen is ClickGuiScreen) {
                when (tick) {
                    240 -> currentScreen.clickAt(45, 120)
                    248 -> currentScreen.clickAt(466, 325)
                    260 -> currentScreen.clickAt(465, 85)
                    279 -> currentScreen.onClose()
                }
            }
            if (tick == 284) {
                if (!config.current().still || !config.current().sword || !config.current().chams) {
                    throw AssertionError("Off selection failed")
                }
                println("LAB OFF selected, chams on")
            }
            if (tick == 305) config.current().animateShader = false
            if (tick == 330) config.current().sword = false
            if (tick in setOf(82, 124, 161, 196, 202, 208, 216, 287, 311, 336)) {
                println("LAB swing $tick")
                player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true)
            }
            if (tick == 364) finish(mc)
            return
        }

        if (tick in setOf(86, 139, 180, 216)) {
            player.jumpFromGround()
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true)
        }
        if (tick == 110 || tick == 240) mc.gui.setScreen(ClickGuiScreen())
        if (currentScreen is ClickGuiScreen) {
            when (tick) {
                118 -> currentScreen.clickAt(292, 84)
                130, 272 -> currentScreen.onClose()
                248 -> currentScreen.clickAt(45, 120)
                256 -> currentScreen.clickAt(224, 108)
                266 -> currentScreen.clickAt(242, 133)
            }
        }
        if (tick == 166) config.current().applyTheme(8)
        if (tick == 204) config.current().applyTheme(13)
        if (tick == 277) {
            config.current().applyTheme(5)
            val block = ItemStack(Items.STONE)
            mc.gameMode?.handleCreativeModeItemAdd(block, 36)
            player.setItemInHand(InteractionHand.MAIN_HAND, block)
        }
        if (tick == 296) config.current().shader = 3
        if (tick == 311) config.current().chams = false
        if (tick == 326) {
            config.active = 0
            config.current().applyTheme(0)
            config.current().chams = true
            config.current().alpha = 38
            config.current().opacity = 0
            val sword = ItemStack(Items.DIAMOND_SWORD)
            mc.gameMode?.handleCreativeModeItemAdd(sword, 36)
            player.setItemInHand(InteractionHand.MAIN_HAND, sword)
        }
        if (tick == 345) config.active = 1
        if (tick == 360) config.active = 2
        if (tick == 375) config.active = 3
        if (tick == 402) finish(mc)
    }

    private fun finish(mc: Minecraft) {
        io.shutdown()
        io.awaitTermination(60, TimeUnit.SECONDS)
        println("LAB DONE $frame")
        mc.stop()
    }

    @JvmStatic
    fun capture() {
        val endTick = if (motionReview) 352 else 390
        if (tick < 70 || tick >= endTick || System.nanoTime() < nextCaptureNanos) return
        val interval = if (motionReview) 16_666_667L else 33_333_333L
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
