/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.platform.KnownPermissionSource
import dev.gradienttim.gradeway.platform.Scheduler
import dev.gradienttim.gradeway.platform.Stores
import dev.gradienttim.gradeway.platform.stores.MemoryUuidBooleanStore
import dev.gradienttim.gradeway.utilities.result.getOrElse
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import java.nio.file.Files
import java.util.concurrent.TimeUnit

fun createTestGradeway(databaseDriver: Driver = TestDatabaseDriver()): CommonGradeway<TestPlatformConfig> {
    val gradeway = CommonGradeway(
        logger = CommonLogger(onInfo = {}, onWarn = {}, onError = {}, onPanic = {}),
        scheduler = TestScheduler(),
        directory = Files.createTempDirectory("gradeway-test"),
        defaultPlatformConfig = TestPlatformConfig(),
        platformConfigSerializer = TestPlatformConfig.serializer(),
        stores = TestStores(),
        knownPermissionSource = KnownPermissionSource.NONE,
    )

    gradeway.load()
        .onFailure { error("Failed to load test Gradeway: $it") }
        .onSuccess {
            gradeway.drivers.registerDriver(
                id = "test",
                type = DriverType.DATABASE,
                driver = databaseDriver
            )
            gradeway.configs.driversEntry.config.database.driver = "test"
            gradeway.configs.gradewayEntry.config.updateChecker.enabled = false

            gradeway.enable().onFailure {
                gradeway.unload()
                error("Failed to enable test Gradeway: $it")
            }
        }

    return gradeway
}

fun CommonGradeway<TestPlatformConfig>.disposeTestGradeway() {
    disable()
        .onFailure {
            error("Failed to disable test Gradeway: $it")
        }
        .onSuccess {
            unload().getOrElse { error("Failed to unload test Gradeway: $it") }
        }
}

class TestScheduler : Scheduler {
    override fun runTask(task: Runnable) {
        task.run()
    }

    override fun runTaskLater(delay: Long, unit: TimeUnit, task: Runnable): Scheduler.Task {
        task.run()
        return TestGradewayTask()
    }

    override fun runTaskTimer(
        delay: Long,
        delayUnit: TimeUnit,
        interval: Long,
        intervalUnit: TimeUnit,
        task: Runnable
    ): Scheduler.Task {
        task.run()
        return TestGradewayTask()
    }

    class TestGradewayTask : Scheduler.Task {
        override fun cancel(): Boolean = true
    }
}

class TestStores : Stores {
    override val notification = MemoryUuidBooleanStore()
}

