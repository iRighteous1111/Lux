package dev.lux

import dev.lux.commands.LuxCommand
import dev.lux.config.ConfigManager
import dev.lux.features.FeatureManager
import net.fabricmc.api.ClientModInitializer
import net.minecraft.client.Minecraft
import org.slf4j.LoggerFactory

object Lux : ClientModInitializer {
    const val MOD_ID = "lux"
    const val MOD_NAME = "Lux"
    const val MOD_VERSION = "0.5.0"

    @JvmField
    val logger = LoggerFactory.getLogger(MOD_NAME)

    @JvmStatic
    val mc: Minecraft by lazy { Minecraft.getInstance() }

    override fun onInitializeClient() {
        ConfigManager.load()
        FeatureManager.initAll()
        LuxCommand.register()
        logger.info("$MOD_NAME client initialized")
    }
}
