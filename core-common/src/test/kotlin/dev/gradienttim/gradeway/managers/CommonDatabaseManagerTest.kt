/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.*
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.driver.adapters.DatabaseAdapter
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.platform.Environment
import dev.gradienttim.gradeway.platform.KnownPermissionSource
import dev.gradienttim.gradeway.throwables.database.ColumnValuesTooLongThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverBlankIdentifierThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverNotFoundThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverUnsupportedAdapterThrowable
import dev.gradienttim.gradeway.utilities.result.errorOrNull
import dev.gradienttim.gradeway.utilities.result.getOrElse
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.exists
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.nio.file.Files
import java.util.*
import kotlin.io.path.writeText
import javax.sql.DataSource
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class NotADatabaseDriver : Driver()

private class FixedDataSourceDriver(private val dataSource: DataSource) : Driver(), DatabaseAdapter {
    override fun createDataSource(environment: Environment): DataSource = dataSource
}

private object UnboundedPermissionsTable : UUIDTable("gradeway_permissions") {
    val value = text("value").uniqueIndex()
}

private val CommonGradeway<*>.databaseManager: CommonDatabaseManager
    get() = databases as CommonDatabaseManager

class CommonDatabaseManagerTest {
    private var gradeway: CommonGradeway<TestPlatformConfig>? = null

    private fun createLoadedGradeway(driversToml: String? = null): CommonGradeway<TestPlatformConfig> {
        val directory = Files.createTempDirectory("database-manager-test")
        driversToml?.let { directory.resolve("drivers.toml").writeText(it) }
        val instance = CommonGradeway(
            logger = CommonLogger(onInfo = {}, onWarn = {}, onError = {}, onPanic = {}),
            scheduler = TestScheduler(),
            directory = directory,
            defaultPlatformConfig = TestPlatformConfig(),
            platformConfigSerializer = TestPlatformConfig.serializer(),
            stores = TestStores(),
            knownPermissionSource = KnownPermissionSource.NONE,
        )
        instance.load().getOrElse { error(it.toString()) }
        gradeway = instance
        return instance
    }

    @AfterTest
    fun tearDown() {
        gradeway?.unload()?.getOrElse { error(it.toString()) }
        gradeway = null
    }

    @Test
    fun `enable fails with a blank driver id`() {
        val gradeway = createLoadedGradeway()
        gradeway.configs.driversEntry.config.database.driver = ""

        val result = gradeway.databases.enable()

        assertIs<DriverBlankIdentifierThrowable>(result.errorOrNull()?.cause())
    }

    @Test
    fun `enable fails when the driver is not registered`() {
        val gradeway = createLoadedGradeway()
        gradeway.configs.driversEntry.config.database.driver = "does-not-exist"

        val result = gradeway.databases.enable()

        assertIs<DriverNotFoundThrowable>(result.errorOrNull()?.cause())
    }

    @Test
    fun `enable fails when the registered driver is not a DatabaseAdapter`() {
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(
            id = "not-a-db-adapter",
            type = DriverType.DATABASE,
            driver = NotADatabaseDriver()
        )
        gradeway.configs.driversEntry.config.database.driver = "not-a-db-adapter"

        val result = gradeway.databases.enable()

        assertIs<DriverUnsupportedAdapterThrowable>(result.errorOrNull()?.cause())
    }

    @Test
    fun `enable with a valid driver creates the expected tables`() {
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(id = "test", type = DriverType.DATABASE, driver = TestDatabaseDriver())
        gradeway.configs.driversEntry.config.database.driver = "test"

        gradeway.databases.enable().getOrElse { error(it.toString()) }

        assertTrue(transaction(gradeway.database) { RolesTable.exists() })
    }

    @Test
    fun `disable is idempotent`() {
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(id = "test", type = DriverType.DATABASE, driver = TestDatabaseDriver())
        gradeway.configs.driversEntry.config.database.driver = "test"
        gradeway.databases.enable().getOrElse { error(it.toString()) }

        gradeway.databases.disable().getOrElse { error(it.toString()) }
        gradeway.databases.disable().getOrElse { error(it.toString()) }
    }

    @Test
    fun `enable opens a pool with the configured settings`() {
        val gradeway = createLoadedGradeway(
            driversToml = "[database]\ndriver = \"test\"\n[database.pool]\nmaximumPoolSize = 3\nminimumIdle = 1\n"
        )
        gradeway.drivers.registerDriver(id = "test", type = DriverType.DATABASE, driver = TestDatabaseDriver())

        gradeway.databases.enable().getOrElse { error(it.toString()) }

        val pool = assertNotNull(gradeway.databaseManager.pool)
        assertEquals(3, pool.maximumPoolSize)
        assertEquals(1, pool.minimumIdle)
    }

    @Test
    fun `enable limits the pool to one connection on SQLite`() {
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(id = "test", type = DriverType.DATABASE, driver = TestSqliteDatabaseDriver())
        gradeway.configs.driversEntry.config.database.driver = "test"

        gradeway.databases.enable().getOrElse { error(it.toString()) }

        assertEquals(1, assertNotNull(gradeway.databaseManager.pool).maximumPoolSize)
    }

    @Test
    fun `disable closes the pool`() {
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(id = "test", type = DriverType.DATABASE, driver = TestDatabaseDriver())
        gradeway.configs.driversEntry.config.database.driver = "test"
        gradeway.databases.enable().getOrElse { error(it.toString()) }
        val pool = assertNotNull(gradeway.databaseManager.pool)

        gradeway.databases.disable().getOrElse { error(it.toString()) }

        assertTrue(pool.isClosed)
        assertNull(gradeway.databaseManager.pool)
    }

    @Test
    fun `enable reports existing permission values that no longer fit instead of migrating`() {
        val dataSource = JdbcDataSource().apply {
            setUrl("jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
        }
        transaction(Database.connect(dataSource)) {
            SchemaUtils.create(UnboundedPermissionsTable)
            UnboundedPermissionsTable.insert {
                it[value] = "a".repeat(TableConstants.PERMISSIONS_TABLE_MAX_VALUE_LENGTH + 1)
            }
        }
        val gradeway = createLoadedGradeway()
        gradeway.drivers.registerDriver(
            id = "test",
            type = DriverType.DATABASE,
            driver = FixedDataSourceDriver(dataSource),
        )
        gradeway.configs.driversEntry.config.database.driver = "test"

        val error = gradeway.databases.enable().errorOrNull()?.cause()

        assertIs<ColumnValuesTooLongThrowable>(error)
        assertEquals(1, error.count)
        assertNull(gradeway.databaseManager.pool)
    }
}
