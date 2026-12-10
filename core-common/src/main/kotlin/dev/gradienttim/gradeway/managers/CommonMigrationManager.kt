/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import arrow.core.Either
import arrow.core.raise.either
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.events.lifecycle.MigrationCompletedEvent
import dev.gradienttim.gradeway.extensions.createDirectoryIfNotExists
import dev.gradienttim.gradeway.extensions.resolveWithinDirectory
import dev.gradienttim.gradeway.registries.MigrationStrategyRegistry
import dev.gradienttim.gradeway.strategies.LuckPermsMigrationStrategy
import dev.gradienttim.gradeway.strategy.MigrationStrategy
import java.nio.file.Files

class CommonMigrationManager(val gradeway: CommonGradeway<*>) : MigrationManager {
    private val directory = gradeway.directory.createDirectoryIfNotExists(
        name = "migrations",
        requiresRead = true,
        requiresWrite = false
    )

    /**
     * Removes the built-in strategies again. The registry is global, and they hold this Gradeway instance, so
     * leaving them registered would keep an unloaded instance alive and let `find` return it after a reload.
     */
    override fun unload(): Either<Throwable, Unit> = either {
        builtInStrategies.forEach { MigrationStrategyRegistry.unregister(it.type) }
    }

    override fun migrate(
        type: String,
        fileName: String
    ): Either<MigrationManager.MigrateError, Unit> = either {
        val strategy = MigrationStrategyRegistry.find(type)
            ?: raise(MigrationManager.MigrateError.StrategyNotRegistered)

        return migrate(strategy, fileName)
    }

    override fun migrate(
        strategy: MigrationStrategy,
        fileName: String
    ): Either<MigrationManager.MigrateError, Unit> = either {
        val file = directory.resolveWithinDirectory(fileName)
        if (file == null || !Files.exists(file)) {
            raise(MigrationManager.MigrateError.FileNotFound)
        }

        strategy.migrate(file.toFile())
            .onLeft { raise(MigrationManager.MigrateError.Unexpected(it)) }

        gradeway.events.fire(MigrationCompletedEvent(strategy.type, fileName))
    }

    private val builtInStrategies: List<MigrationStrategy> = listOf(LuckPermsMigrationStrategy(gradeway))

    init {
        builtInStrategies.forEach(MigrationStrategyRegistry::register)
    }
}
