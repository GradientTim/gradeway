/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.configs.DriversConfig
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.group.GroupPermissionsTable
import dev.gradienttim.gradeway.database.models.group.GroupsTable
import dev.gradienttim.gradeway.database.models.log.AuditLogsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatePermissionsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.database.models.role.*
import dev.gradienttim.gradeway.database.models.track.TrackStagesTable
import dev.gradienttim.gradeway.database.models.track.TracksTable
import dev.gradienttim.gradeway.driver.adapters.DatabaseAdapter
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.throwables.database.ColumnValuesTooLongThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverBlankIdentifierThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverNotFoundThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverUnsupportedAdapterThrowable
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleError
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import org.jetbrains.exposed.v1.core.CharLength
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.QueryBuilder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.exists
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import javax.sql.DataSource

class CommonDatabaseManager(val gradeway: CommonGradeway<*>) : DatabaseManager {
    companion object {
        /** Every table Gradeway manages, in no particular order. */
        val TABLES: List<Table>
            get() = listOf(
                GroupsTable,
                GroupPermissionsTable,
                GroupPermissionTemplatesTable,
                PermissionsTable,
                PermissionTemplatePermissionsTable,
                PermissionTemplatesTable,
                PlayersTable,
                PlayerRolesTable,
                PlayerAttributesTable,
                PlayerPermissionsTable,
                PlayerPermissionTemplatesTable,
                RolesTable,
                RoleGroupsTable,
                RoleParentsTable,
                RoleAttributesTable,
                RolePermissionsTable,
                RolePermissionTemplatesTable,
                TracksTable,
                TrackStagesTable,
                AuditLogsTable,
            )
    }

    /** The connection pool behind [CommonGradeway.database], or null while disabled. */
    var pool: HikariDataSource? = null
        private set

    @Suppress("LongMethod")
    override fun enable(): LifecycleResult = lifecycle {
        val driverId = gradeway.configs.driversEntry.config.database.driver
        if (driverId.isBlank()) {
            fail(LifecycleError.Unexpected(DriverBlankIdentifierThrowable()))
        }

        val databaseDriver = gradeway.drivers.findDriver(driverId, DriverType.DATABASE)
            ?: fail(LifecycleError.Unexpected(DriverNotFoundThrowable(id = driverId)))

        if (databaseDriver !is DatabaseAdapter) {
            fail(
                LifecycleError.Unexpected(
                    DriverUnsupportedAdapterThrowable(id = driverId, adapter = DatabaseAdapter::class)
                )
            )
        }

        try {
            val pool = createPool(
                dataSource = databaseDriver.createDataSource(gradeway.environment),
                config = gradeway.configs.driversEntry.config.database.pool,
            )
            this@CommonDatabaseManager.pool = pool
            gradeway.database = Database.connect(pool)

            transaction(gradeway.database) {
                // DDL isn't transactional on every database (MySQL, Oracle), so a retry would run against a
                // half-created schema and fail with a misleading error instead of the real one.
                maxAttempts = 1

                val tableStates = TABLES.map { it to it.exists() }

                val existingTables = tableStates.filter { (_, exists) -> exists }.map { (table, _) -> table }
                val nonExistingTables = tableStates.filter { (_, exists) -> !exists }.map { (table, _) -> table }

                SchemaUtils.create(*nonExistingTables.toTypedArray())

                if (existingTables.isNotEmpty()) {
                    checkLengthLimitedColumns(existingTables)

                    val migrationStatements = MigrationUtils.statementsRequiredForDatabaseMigration(
                        *existingTables.toTypedArray(),
                        withLogs = false
                    )

                    if (migrationStatements.isNotEmpty()) {
                        migrationStatements.forEach { statement -> exec(statement) }
                    }
                }
            }
        } catch (throwable: Throwable) {
            closePool()
            fail(LifecycleError.Unexpected(throwable))
        }
    }

    override fun disable(): LifecycleResult = lifecycle {
        // Exposed keeps every connected Database in a global registry until it's unregistered, which would
        // otherwise keep this whole Gradeway instance alive across a disable/enable cycle.
        TransactionManager.closeAndUnregister(gradeway.database)
        closePool()
    }

    private fun createPool(dataSource: DataSource, config: DriversConfig.DatabasePoolConfig): HikariDataSource {
        // Several connections to one SQLite file fail with "database is locked" on concurrent writes.
        val isSqlite = dataSource.connection.use { connection ->
            connection.metaData.databaseProductName.equals("SQLite", ignoreCase = true)
        }

        return HikariDataSource(HikariConfig().apply {
            this.dataSource = dataSource
            poolName = "gradeway"
            maximumPoolSize = if (isSqlite) 1 else config.maximumPoolSize
            minimumIdle = minOf(config.minimumIdle, maximumPoolSize)
            connectionTimeout = config.connectionTimeout
            idleTimeout = config.idleTimeout
            maxLifetime = config.maxLifetime
            keepaliveTime = config.keepaliveTime
        })
    }

    private fun closePool() {
        pool?.close()
        pool = null
    }

    /**
     * Columns that used to be unbounded TEXT and are now VARCHARs. Migrating an existing table would fail on a
     * value that no longer fits, with a database-specific error, so this reports such rows clearly instead.
     */
    private fun checkLengthLimitedColumns(existingTables: List<Table>) {
        val limitedColumns = listOf(
            PermissionsTable.value to TableConstants.PERMISSIONS_TABLE_MAX_VALUE_LENGTH,
            PlayerAttributesTable.key to TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH,
            RoleAttributesTable.key to TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH,
        )

        for ((column, maxLength) in limitedColumns) {
            if (column.table !in existingTables) continue

            val count = column.table.selectAll()
                .where { CharLength(RawText(column)) greater maxLength }
                .count()
            if (count > 0) {
                throw ColumnValuesTooLongThrowable(column.table.tableName, column.name, maxLength, count)
            }
        }
    }

    private class RawText(private val column: Column<*>) : Expression<String>() {
        override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder { append(column) }
    }
}
