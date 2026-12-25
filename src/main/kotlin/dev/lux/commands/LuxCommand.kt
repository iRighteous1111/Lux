package dev.lux.commands

import com.mojang.brigadier.Command
import dev.lux.features.impl.cosmetics.chams.ChamsCustomRegistry
import dev.lux.features.impl.general.MenuKeybind
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.network.chat.Component

object LuxCommand {
    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal("lux")
                    .executes {
                        MenuKeybind.openNextTick()
                        Command.SINGLE_SUCCESS
                    }
                    .then(
                        ClientCommands.literal("reload").executes { context ->
                            ChamsCustomRegistry.reload()
                            context.source.sendFeedback(
                                Component.literal("Lux: Reloaded ${ChamsCustomRegistry.entries.size} custom chams entries.")
                            )
                            Command.SINGLE_SUCCESS
                        }
                    )
                    .then(
                        ClientCommands.literal("folder").executes { context ->
                            ChamsCustomRegistry.openFolder()
                            context.source.sendFeedback(Component.literal("Lux: Opened config/lux/ folder."))
                            Command.SINGLE_SUCCESS
                        }
                    )
            )
        }
    }
}
