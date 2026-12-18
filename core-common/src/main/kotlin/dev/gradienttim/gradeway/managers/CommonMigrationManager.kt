/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.events.lifecycle.MigrationCompletedEvent
import dev.gradienttim.gradeway.extensions.createDirectoryIfNotExists
import dev.gradienttim.gradeway.extensions.resolveWithinDirectory
import dev.gradienttim.gradeway.registries.MigrationStrategyRegistry
import dev.gradienttim.gradeway.strategies.LuckPermsMigrationStrategy
import dev.gradienttim.gradeway.strategy.MigrationStrategy
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.resulted
import java.nio.file.Files

class CommonMigrationManager(val gradeway: CommonGradeway<*>) : MigrationManager {
    private val directory = gradeway.directory.createDirectoryIfNotExists(
        name = "migrations",
        requiresRead = true,
        requiresWrite = false
    )

    private val builtInStrategies: List<MigrationStrategy> = listOf(LuckPermsMigrationStrategy(gradeway))

    override fun load(): LifecycleResult = lifecycle {
        builtInStrategies.forEach(MigrationStrategyRegistry::register)
    }

    /**
     * Removes the built-in strategies again. The registry is global, and they hold this Gradeway instance, so
     * leaving them registered would keep an unloaded instance alive and let `find` return it after a reload.
     */
    override fun unload(): LifecycleResult = lifecycle {
        builtInStrategies.forEach { MigrationStrategyRegistry.unregister(it.type) }
    }

    override fun migrate(
        type: String,
        fileName: String
    ): GradewayResult<Unit, MigrationManager.MigrateError> =
        resulted<_, MigrationManager.MigrateError>(MigrationManager.MigrateError::Unexpected) {
            val strategy = MigrationStrategyRegistry.find(type)
                ?: fail(MigrationManager.MigrateError.StrategyNotRegistered)

            migrate(strategy, fileName).bind()
        }

    override fun migrate(
        strategy: MigrationStrategy,
        fileName: String
    ): GradewayResult<Unit, MigrationManager.MigrateError> =
        resulted<_, MigrationManager.MigrateError>(MigrationManager.MigrateError::Unexpected) {
            val file = directory.resolveWithinDirectory(fileName)
            if (file == null || !Files.exists(file)) {
                fail(MigrationManager.MigrateError.FileNotFound)
            }

            strategy.migrate(file.toFile())
                .onFailure { fail(MigrationManager.MigrateError.Unexpected(it)) }

            gradeway.events.fire(MigrationCompletedEvent(strategy.type, fileName))
        }
}
