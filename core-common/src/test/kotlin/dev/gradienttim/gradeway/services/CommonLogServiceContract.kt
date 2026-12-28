/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Snapshot
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.configs.GradewayConfig
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.database.models.log.AuditLogsTable
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.managers.CommonConfigManager
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.fields.AuditLogFields
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.time.Duration
import java.time.Instant
import java.util.*
import kotlin.test.*
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

abstract class CommonLogServiceContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
  private val roleId = UUID.randomUUID()
  private val start = Instant.parse("2026-01-01T00:00:00Z")

  @BeforeTest
  fun setUp() {
    createLog(Actor.Api("first-plugin"), "test.create", Target.role(roleId), hour = 0)
    createLog(Actor.System, "test.update", Target.role(roleId), hour = 1)
    createLog(Actor.System, "test.delete", Target.permission(UUID.randomUUID()), hour = 2)
  }

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun createLog(actor: Actor, action: String, target: Target, hour: Long) {
    val entry =
      gradeway.logs
        .createAuditLog(actor, action, Snapshot(target, before = null, after = null))
        .getOrElse { error(it.toString()) }
    transaction(gradeway.database) {
      AuditLogsTable.update({ AuditLogsTable.id eq entry.id }) {
        it[timestamp] = start.plusSeconds(hour * 3600)
      }
    }
  }

  private fun Query<AuditLogEntity>.actions(): List<String> = items().join().map { it.action }

  @Test
  fun `query returns the newest entries first`() {
    assertEquals(
      listOf("test.delete", "test.update", "test.create"),
      gradeway.logs.query().actions(),
    )
    assertEquals(listOf("test.delete"), gradeway.logs.query().limit(1).actions())
    assertEquals(
      listOf("test.create", "test.update", "test.delete"),
      gradeway.logs.query().orderBy(AuditLogFields.timestamp).actions(),
    )
  }

  @Test
  fun `query filters by actor target and time`() {
    val query = gradeway.logs.query()

    assertEquals(
      listOf("test.update", "test.create"),
      query.where(AuditLogFields.targetId, roleId).actions(),
    )
    assertEquals(
      listOf("test.create"),
      query.whereEqualsIgnoreCase(AuditLogFields.actorIdentifier, "First-Plugin").actions(),
    )
    assertEquals(
      listOf("test.delete", "test.update"),
      query.where(AuditLogFields.actorType, Actor.System.type).actions(),
    )
    assertEquals(
      listOf("test.update"),
      query
        .whereBetween(AuditLogFields.timestamp, start.plusSeconds(60), start.plusSeconds(3600))
        .actions(),
    )
  }

  @Test
  fun `every audit log field can be queried`() {
    AuditLogFields.fields.forEach { field ->
      assertEquals(
        3,
        gradeway.logs.query().orderBy(field).actions().size,
        "Failed for field '${field.name}'",
      )
    }
  }

  @Test
  fun `an entry can be found and deleted by its id`() {
    val entry = assertNotNull(gradeway.logs.query().first().join())

    assertEquals(entry, gradeway.logs.findById(entry.id))
    assertTrue(gradeway.logs.deleteAuditLog(entry.id).isSuccess)
    assertNull(gradeway.logs.findById(entry.id))
    assertEquals(2, gradeway.logs.query().count().join())
  }

  @Test
  fun `entries recorded before a time can be deleted`() {
    val deleted = gradeway.logs.deleteAuditLogsBefore(start.plusSeconds(3600))

    assertEquals(1, deleted.getOrElse { error(it.toString()) })
    assertEquals(listOf("test.delete", "test.update"), gradeway.logs.query().actions())
  }

  @Test
  fun `expired entries are only deleted with a retention`() {
    gradeway.logs
      .createAuditLog(Actor.System, "test.recent", Snapshot(Target.role(roleId), null, null))
      .getOrElse { error(it.toString()) }
    setRetentionDays(0)
    gradeway.deleteExpiredAuditLogs()
    assertEquals(4, gradeway.logs.query().count().join())

    val age = Duration.between(start, Instant.now()).toDays().toInt()
    setRetentionDays(age + 1)
    gradeway.deleteExpiredAuditLogs()
    assertEquals(4, gradeway.logs.query().count().join())

    setRetentionDays(1)
    gradeway.deleteExpiredAuditLogs()
    assertEquals(listOf("test.recent"), gradeway.logs.query().actions())
  }

  private fun setRetentionDays(days: Int) {
    val entry =
      gradeway.configs.gradewayEntry as CommonConfigManager.CommonConfigEntry<GradewayConfig>
    entry.config = entry.config.copy(auditLog = entry.config.auditLog.copy(retentionDays = days))
  }
}
