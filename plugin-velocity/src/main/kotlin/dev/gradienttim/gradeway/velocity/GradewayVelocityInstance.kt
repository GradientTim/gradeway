/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.velocity

import com.velocitypowered.api.command.BrigadierCommand
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.notification.drivers.ingame.IngameNotificationDriver
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.platform.KnownPermissionSource
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.velocity.command.context.VelocityCommandContext
import dev.gradienttim.gradeway.velocity.config.VelocityPlatformConfig
import dev.gradienttim.gradeway.velocity.listeners.ConnectionListener
import dev.gradienttim.gradeway.velocity.listeners.PermissionListener
import dev.gradienttim.gradeway.velocity.messaging.VelocityPluginMessageDriver
import dev.gradienttim.gradeway.velocity.notification.VelocityIngameNotificationPlatform
import dev.gradienttim.gradeway.velocity.platform.VelocityScheduler
import dev.gradienttim.gradeway.velocity.platform.VelocityStores
import org.slf4j.Logger
import java.nio.file.Path

class GradewayVelocityInstance(
    val plugin: GradewayPlugin,
    val logger: Logger,
    val directory: Path,
) {
    private lateinit var gradeway: CommonGradeway<VelocityPlatformConfig>

    fun initialize() {
        if (::gradeway.isInitialized) return

        gradeway = CommonGradeway(
            logger = CommonLogger.fromSlf4jLogger(logger),
            stores = VelocityStores(),
            scheduler = VelocityScheduler(plugin),
            directory = directory,
            defaultPlatformConfig = VelocityPlatformConfig(),
            platformConfigSerializer = VelocityPlatformConfig.serializer(),
            knownPermissionSource = KnownPermissionSource.NONE,
        )

        gradeway.load()
            .onFailure {
                logger.error("Failed to load Gradeway: ${it.cause().message}")
            }
            .onSuccess {
                gradeway.drivers.registerDriver(
                    id = "plugin-message",
                    type = DriverType.MESSAGING,
                    driver = VelocityPluginMessageDriver(plugin.server, this)
                )

                gradeway.drivers.registerDriver(
                    id = IngameNotificationDriver.ID,
                    type = DriverType.NOTIFICATION,
                    driver = IngameNotificationDriver(VelocityIngameNotificationPlatform(plugin.server))
                )

                gradeway.enable()
                    .onFailure { throwable ->
                        logger.error("Failed to enable Gradeway: ${throwable.cause().message}")
                    }
                    .onSuccess {
                        registerEvents()
                        registerCommands()
                    }
            }
    }

    fun terminate() {
        if (!::gradeway.isInitialized) return

        gradeway.disable()
            .onFailure { logger.error("Failed to disable Gradeway: ${it.cause().message}") }
            .onSuccess {
                gradeway.unload()
                    .onFailure { logger.error("Failed to unload Gradeway: ${it.cause().message}") }
            }
    }

    private fun registerEvents() {
        plugin.server.eventManager.register(plugin, ConnectionListener(gradeway))
        plugin.server.eventManager.register(plugin, PermissionListener(gradeway))
    }

    private fun registerCommands() {
        val commandContext = VelocityCommandContext()

        registerGradewayCommand(commandContext)
    }

    private fun registerGradewayCommand(commandContext: VelocityCommandContext) {
        val gradewayCommand = createGradewayCommand(
            literal = "gradewayvelocity",
            gradeway = gradeway,
            commandContext = commandContext,
        )

        val gradewayCommandMeta = plugin.server.commandManager
            .metaBuilder("gradewayvelocity")
            .aliases("gradewayv", "gwvelocity", "gwv")
            .plugin(plugin)
            .build()

        plugin.server.commandManager.register(gradewayCommandMeta, BrigadierCommand(gradewayCommand))
    }
}
