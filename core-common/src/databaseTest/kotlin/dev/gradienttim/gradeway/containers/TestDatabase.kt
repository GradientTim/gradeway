/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.containers

import com.microsoft.sqlserver.jdbc.SQLServerDataSource
import com.mysql.cj.jdbc.MysqlDataSource
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.driver.adapters.DatabaseAdapter
import dev.gradienttim.gradeway.managers.CommonDatabaseManager
import dev.gradienttim.gradeway.platform.Environment
import oracle.jdbc.pool.OracleDataSource
import org.jetbrains.exposed.v1.core.Table
import org.mariadb.jdbc.MariaDbDataSource
import org.postgresql.ds.PGSimpleDataSource
import org.testcontainers.containers.JdbcDatabaseContainer
import org.testcontainers.mariadb.MariaDBContainer
import org.testcontainers.mssqlserver.MSSQLServerContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.oracle.OracleContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.util.*
import javax.sql.DataSource

/**
 * A database server in Docker, started on first use and shared by every test in the JVM.
 *
 * All tests use one database on it (on Oracle: one user's schema). The first test creates Gradeway's schema there,
 * and every later test starts by emptying all of Gradeway's tables, so tests stay isolated without paying for a new
 * database and 20 tables each time (which also made SQL Server drop connections).
 */
sealed class TestDatabase {
    protected abstract val container: JdbcDatabaseContainer<*>
    protected abstract val adminUser: String

    protected abstract fun createDataSource(databaseName: String): DataSource

    protected open fun createDatabaseStatements(databaseName: String): List<String> =
        listOf("CREATE DATABASE $databaseName")

    fun createDatabaseDriver(): Driver = IsolatedDatabaseDriver(this)

    private val sharedDataSource: DataSource by lazy {
        val databaseName = "gradeway_${UUID.randomUUID().toString().replace("-", "")}"
        DriverManager.getConnection(container.jdbcUrl, adminUser, container.password).use { connection ->
            connection.createStatement().use { statement ->
                createDatabaseStatements(databaseName).forEach(statement::execute)
            }
        }
        createDataSource(databaseName)
    }

    private fun emptiedDataSource(): DataSource = sharedDataSource.also { dataSource ->
        dataSource.connection.use { connection ->
            val existingTables = connection.metaData
                .getTables(connection.catalog, connection.schema, "%", arrayOf("TABLE"))
                .use { tables -> buildSet { while (tables.next()) add(tables.getString("TABLE_NAME").lowercase()) } }

            connection.createStatement().use { statement ->
                childTablesFirst(CommonDatabaseManager.TABLES)
                    .filter { it.tableName.lowercase() in existingTables }
                    .forEach { statement.executeUpdate("DELETE FROM ${it.tableName}") }
            }
        }
    }

    /** Orders [tables] so that every table comes before the tables its foreign keys point to. */
    private fun childTablesFirst(tables: List<Table>): List<Table> {
        val remaining = tables.toMutableList()
        return buildList {
            while (remaining.isNotEmpty()) {
                val unreferenced = remaining.filter { table ->
                    remaining.none { other -> other !== table && other.foreignKeys.any { it.targetTable == table } }
                }
                check(unreferenced.isNotEmpty()) { "Foreign key cycle between ${remaining.map { it.tableName }}" }
                addAll(unreferenced)
                remaining.removeAll(unreferenced)
            }
        }
    }

    private class IsolatedDatabaseDriver(private val database: TestDatabase) : Driver(), DatabaseAdapter {
        override fun createDataSource(environment: Environment): DataSource = database.emptiedDataSource()
    }
}

object PostgresDatabase : TestDatabase() {
    override val container by lazy {
        PostgreSQLContainer("postgres:18-alpine")
            .withTmpFs(mapOf("/var/lib/postgresql" to "rw"))
            .apply { start() }
    }
    override val adminUser: String get() = container.username

    override fun createDataSource(databaseName: String): DataSource = PGSimpleDataSource().apply {
        serverNames = arrayOf(container.host)
        portNumbers = intArrayOf(container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT))
        this.databaseName = databaseName
        user = container.username
        password = container.password
    }
}

object MySqlDatabase : TestDatabase() {
    override val container by lazy {
        MySQLContainer("mysql:8.4")
            .withTmpFs(mapOf("/var/lib/mysql" to "rw"))
            .apply { start() }
    }
    override val adminUser = "root"

    override fun createDataSource(databaseName: String): DataSource = MysqlDataSource().apply {
        setUrl(
            "jdbc:mysql://${container.host}:${container.getMappedPort(MySQLContainer.MYSQL_PORT)}/$databaseName" +
                    "?sslMode=DISABLED&allowPublicKeyRetrieval=true"
        )
        user = adminUser
        password = container.password
    }
}

object MariaDbDatabase : TestDatabase() {
    private const val MARIADB_PORT = 3306

    override val container by lazy {
        MariaDBContainer("mariadb:11.8")
            .withTmpFs(mapOf("/var/lib/mysql" to "rw"))
            .apply { start() }
    }
    override val adminUser = "root"

    override fun createDataSource(databaseName: String): DataSource = MariaDbDataSource().apply {
        url = "jdbc:mariadb://${container.host}:${container.getMappedPort(MARIADB_PORT)}/$databaseName"
        user = adminUser
        setPassword(container.password)
    }
}

object SqlServerDatabase : TestDatabase() {
    override val container by lazy {
        MSSQLServerContainer("mcr.microsoft.com/mssql/server:2022-latest")
            .acceptLicense()
            .apply { start() }
    }
    override val adminUser: String get() = container.username

    override fun createDataSource(databaseName: String): DataSource = SQLServerDataSource().apply {
        serverName = container.host
        portNumber = container.getMappedPort(MSSQLServerContainer.MS_SQL_SERVER_PORT)
        this.databaseName = databaseName
        user = container.username
        setPassword(container.password)
        trustServerCertificate = true
    }
}

/** Oracle has no separate databases per server, so each test gets its own user, which owns its own schema. */
object OracleDatabase : TestDatabase() {
    override val container by lazy {
        OracleContainer("gvenzl/oracle-free:23-slim-faststart")
            .apply { start() }
    }
    override val adminUser = "system"

    override fun createDatabaseStatements(databaseName: String): List<String> = listOf(
        "CREATE USER $databaseName IDENTIFIED BY \"${container.password}\" QUOTA UNLIMITED ON USERS",
        "GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO $databaseName",
    )

    override fun createDataSource(databaseName: String): DataSource = OracleDataSource().apply {
        url = container.jdbcUrl
        user = databaseName
        setPassword(container.password)
    }
}
