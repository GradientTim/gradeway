/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.platform.KnownPermissionSource
import dev.gradienttim.gradeway.registries.MigrationStrategyRegistry
import dev.gradienttim.gradeway.strategies.LuckPermsMigrationStrategy
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleError
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeText
import kotlin.test.*

private class GradewayCapturingDriver : Driver() {
    var gradewayOnLoad: Gradeway<*>? = null
        private set

    override fun load() {
        gradewayOnLoad = gradeway
    }
}

class CommonGradewayLifecycleTest {
    private val instances = mutableListOf<CommonGradeway<TestPlatformConfig>>()

    @AfterTest
    fun tearDown() {
        instances.filter { it.state == GradewayState.LOADED }
            .forEach { gradeway -> gradeway.unload().getOrElse { error(it.toString()) } }
    }

    private fun createGradeway(
        directory: Path = Files.createTempDirectory("gradeway-lifecycle-test"),
    ): CommonGradeway<TestPlatformConfig> = CommonGradeway(
        logger = CommonLogger(onInfo = {}, onWarn = {}, onError = {}, onPanic = {}),
        scheduler = TestScheduler(),
        directory = directory,
        defaultPlatformConfig = TestPlatformConfig(),
        platformConfigSerializer = TestPlatformConfig.serializer(),
        stores = TestStores(),
        knownPermissionSource = KnownPermissionSource.NONE,
    ).also(instances::add)

    private fun luckPermsStrategies() =
        MigrationStrategyRegistry.items.filterIsInstance<LuckPermsMigrationStrategy>()

    @Test
    fun `the instance is only available while Gradeway is loaded`() {
        val gradeway = createGradeway()
        assertNull(Gradeway.getOrNull())
        assertFailsWith<IllegalStateException> { Gradeway.getOrThrow() }

        gradeway.load().getOrElse { error(it.toString()) }
        assertSame<Gradeway<*>?>(gradeway, Gradeway.getOrNull())
        assertSame<Gradeway<*>>(gradeway, Gradeway.getOrThrow())

        gradeway.unload().getOrElse { error(it.toString()) }
        assertNull(Gradeway.getOrNull())
    }

    @Test
    fun `a failed load clears the instance and can be retried`() {
        val directory = Files.createTempDirectory("gradeway-lifecycle-test")
        val config = directory.resolve("config.toml").apply { writeText("not valid toml") }
        val gradeway = createGradeway(directory)

        assertTrue(gradeway.load().isFailure)
        assertNull(Gradeway.getOrNull())
        assertEquals(GradewayState.UNLOADED, gradeway.state)

        config.deleteExisting()
        gradeway.load().getOrElse { error(it.toString()) }
        assertSame<Gradeway<*>?>(gradeway, Gradeway.getOrNull())
    }

    @Test
    fun `loading twice is rejected and keeps the instance loaded`() {
        val gradeway = createGradeway()
        gradeway.load().getOrElse { error(it.toString()) }

        assertEquals(LifecycleError.AlreadyLoaded, gradeway.load().errorOrNull())
        assertEquals(GradewayState.LOADED, gradeway.state)
        assertSame<Gradeway<*>?>(gradeway, Gradeway.getOrNull())
        gradeway.reload().getOrElse { error(it.toString()) }
    }

    @Test
    fun `unloading while not loaded is rejected and keeps the instance unloaded`() {
        val gradeway = createGradeway()

        assertEquals(LifecycleError.AlreadyUnloaded, gradeway.unload().errorOrNull())
        assertEquals(GradewayState.UNLOADED, gradeway.state)

        gradeway.load().getOrElse { error(it.toString()) }
        gradeway.unload().getOrElse { error(it.toString()) }

        assertEquals(LifecycleError.AlreadyUnloaded, gradeway.unload().errorOrNull())
        assertEquals(GradewayState.UNLOADED, gradeway.state)
    }

    @Test
    fun `loading a second instance fails without replacing the first`() {
        val first = createGradeway()
        val second = createGradeway()
        first.load().getOrElse { error(it.toString()) }

        assertTrue(second.load().isFailure)
        assertSame<Gradeway<*>?>(first, Gradeway.getOrNull())
    }

    @Test
    fun `the same instance works again after unloading`() {
        val gradeway = createTestGradeway()
        gradeway.disposeTestGradeway()
        assertEquals(emptyList(), luckPermsStrategies())

        gradeway.load().getOrElse { error(it.toString()) }
        gradeway.drivers.registerDriver("test", DriverType.DATABASE, TestDatabaseDriver())
        gradeway.configs.driversEntry.config.database.driver = "test"
        gradeway.configs.gradewayEntry.config.updateChecker.enabled = false
        gradeway.enable().getOrElse { error(it.toString()) }
        try {
            assertSame(gradeway, luckPermsStrategies().single().gradeway)

            val role = gradeway.roles.create(Actor.System, "role").getOrElse { error(it.toString()) }
            role.setName(Actor.System, "renamed").getOrElse { error(it.toString()) }

            assertEquals("renamed", gradeway.caches.suggestions.roles[role.id.value])
        } finally {
            gradeway.disposeTestGradeway()
        }
    }

    @Test
    fun `drivers get their Gradeway instance before they are loaded`() {
        val gradeway = createGradeway()
        gradeway.load().getOrElse { error(it.toString()) }
        val driver = GradewayCapturingDriver()

        gradeway.drivers.registerDriver("capturing", DriverType.MESSAGING, driver)

        assertSame<Gradeway<*>?>(gradeway, driver.gradewayOnLoad)
    }
}
