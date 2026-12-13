package dev.lux.commands

import com.mojang.brigadier.Command
import dev.lux.features.impl.general.MenuKeybind
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands

object LuxCommand {
    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal("lux").executes {
                    MenuKeybind.openNextTick()
                    Command.SINGLE_SUCCESS
                }
            )
        }
    }
}
