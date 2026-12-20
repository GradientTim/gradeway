/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.driver

import dev.gradienttim.gradeway.driver.adapters.DatabaseAdapter
import dev.gradienttim.gradeway.driver.meta.CreateDriver
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.platform.Environment
import javax.sql.DataSource
import org.sqlite.SQLiteDataSource

@CreateDriver(
  id = "sqlite",
  type = DriverType.DATABASE,
)
class SQLiteDriver : Driver(), DatabaseAdapter {
  override fun createDataSource(environment: Environment): DataSource {
    val databaseFile =
      environment.stringRequired(
        names = arrayOf("GRADEWAY_DATABASE_FILE", "GRADEWAY_SQLITE_FILE"),
      )

    return SQLiteDataSource().apply {
      url = "jdbc:sqlite:$databaseFile"
    }
  }
}
