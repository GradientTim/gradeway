/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.paper

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.bukkit.config.BukkitPlatformConfig
import dev.gradienttim.gradeway.bukkit.listeners.ConnectionListener
import dev.gradienttim.gradeway.bukkit.listeners.PluginLifecycleListener
import dev.gradienttim.gradeway.bukkit.messaging.PluginMessageDriver
import dev.gradienttim.gradeway.bukkit.platform.BukkitScheduler
import dev.gradienttim.gradeway.bukkit.platform.BukkitStores
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.notification.drivers.ingame.IngameNotificationDriver
import dev.gradienttim.gradeway.paper.command.context.PaperCommandContext
import dev.gradienttim.gradeway.paper.notification.PaperIngameNotificationPlatform
import dev.gradienttim.gradeway.paper.platform.FoliaScheduler
import dev.gradienttim.gradeway.paper.platform.PaperKnownPermissionSource
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import io.papermc.paper.ServerBuildInfo
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import net.kyori.adventure.key.Key
import org.bukkit.plugin.java.JavaPlugin

class GradewayPlugin : JavaPlugin() {
    val gradeway: CommonGradeway<BukkitPlatformConfig> = CommonGradeway(
        logger = CommonLogger.fromSlf4jLogger(slF4JLogger),
        stores = BukkitStores(
            persistentNotifications = { gradeway.configs.platformEntry.config.notification.persistent },
        ),
        scheduler = if (isFolia()) FoliaScheduler(this) else BukkitScheduler(this),
        directory = dataFolder.toPath(),
        defaultPlatformConfig = BukkitPlatformConfig(),
        platformConfigSerializer = BukkitPlatformConfig.serializer(),
        knownPermissionSource = PaperKnownPermissionSource(server),
    )
    private val notificationPlatform by lazy { PaperIngameNotificationPlatform(server) }

    override fun onEnable() {
        gradeway.load()
            .onFailure { throwable ->
                slF4JLogger.error("Failed to load Gradeway: ${throwable.cause().message}")
            }
            .onSuccess {
                gradeway.drivers.registerDriver(
                    id = "plugin-message",
                    type = DriverType.MESSAGING,
                    driver = PluginMessageDriver(this)
                )

                gradeway.drivers.registerDriver(
                    id = IngameNotificationDriver.ID,
                    type = DriverType.NOTIFICATION,
                    driver = IngameNotificationDriver(notificationPlatform)
                )

                gradeway.enable()
                    .onFailure { throwable ->
                        slF4JLogger.error("Failed to enable Gradeway: ${throwable.cause().message}")
                    }
                    .onSuccess {
                        registerEvents()
                        registerCommands()
                    }
            }
    }

    override fun onDisable() {
        gradeway.disable()
            .onFailure { slF4JLogger.error("Failed to disable Gradeway: ${it.cause().message}") }
            .onSuccess {
                gradeway.unload()
                    .onFailure { slF4JLogger.error("Failed to unload Gradeway: ${it.cause().message}") }
            }
    }

    private fun registerEvents() {
        server.pluginManager.registerEvents(ConnectionListener(server, gradeway, notificationPlatform), this)
        server.pluginManager.registerEvents(PluginLifecycleListener(gradeway), this)
    }

    private fun registerCommands() {
        val commandContext = PaperCommandContext(gradeway)

        lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) {
            val commands = it.registrar()

            registerGradewayCommand(commands, commandContext)
        }
    }

    private fun registerGradewayCommand(
        commands: Commands,
        commandContext: PaperCommandContext,
    ) {
        val gradewayCommand = createGradewayCommand(
            literal = "gradeway",
            gradeway = gradeway,
            commandContext = commandContext,
        )

        commands.register(gradewayCommand.build(), listOf("gw", "gradewayp", "gwpaper", "gwp"))
    }

    // https://docs.papermc.io/paper/dev/folia-support/#checking-for-folia
    private fun isFolia(): Boolean {
        return ServerBuildInfo.buildInfo().isBrandCompatible(Key.key("papermc", "folia"))
    }
}
