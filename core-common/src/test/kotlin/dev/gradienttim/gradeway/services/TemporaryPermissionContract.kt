/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.mojang.brigadier.CommandDispatcher
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionsTable
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.driver.adapters.DatabaseAdapter
import dev.gradienttim.gradeway.entity.player.CommonPlayerPermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.events.permission.PermissionsAssignedEvent
import dev.gradienttim.gradeway.events.player.PlayerPermissionExpiredEvent
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.platform.Environment
import dev.gradienttim.gradeway.services.shared.SharedPermissionService.SetPermissionError
import dev.gradienttim.gradeway.services.shared.SharedPermissionService.UnsetPermissionError
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.time.Duration
import java.time.Instant
import java.util.*
import javax.sql.DataSource
import kotlin.test.*
import net.kyori.adventure.text.Component
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

abstract class TemporaryPermissionContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> =
    createTestGradeway(ReconnectingDriver(databaseDriver()))
  private val service = gradeway.playerPermissions
  private val context = RenderingContext()
  private val dispatcher =
    CommandDispatcher<Actor>().apply {
      register(createGradewayCommand("gradeway", gradeway, context))
    }
  private val node = "gradeway.test.${UUID.randomUUID()}"
  private val steve: PlayerEntity =
    gradeway.players.create(Actor.System, UUID.randomUUID(), "Steve").orFail()

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun <T> GradewayResult<T, *>.orFail(): T = getOrElse { error(it.toString()) }

  private fun setTemporary(
    enabled: Boolean = true,
    duration: Duration = Duration.ofHours(1),
    permission: String = node,
    player: PlayerEntity = steve,
  ) {
    service
      .setPermission(Actor.System, player, permission, enabled, gradeway.now().plus(duration))
      .orFail()
  }

  private fun setExpired(
    enabled: Boolean = true,
    permission: String = node,
    player: PlayerEntity = steve,
  ) {
    setTemporary(enabled, permission = permission, player = player)
    transaction(gradeway.database) {
      val entity = service.getPermissions(player).single { it.permission.value == permission }
      (entity as CommonPlayerPermissionEntity).row.untilAt = gradeway.now().minusSeconds(1)
    }
    gradeway.caches.invalidateAll()
  }

  private fun state(): PermissionState = service.getEffectivePermissionState(steve, node)

  private fun collectExpired(): List<PlayerPermissionExpiredEvent> {
    val events = Collections.synchronizedList(mutableListOf<PlayerPermissionExpiredEvent>())
    gradeway.events.subscribe(this, PlayerPermissionExpiredEvent::class.java) { events += it }
    return events
  }

  private fun run(command: String): List<String> {
    context.messages.clear()
    dispatcher.execute("gradeway $command", Actor.Console)
    return context.messages.map { it.plainText() }
  }

  private fun lastHoverTexts(): List<String> =
    context.messages
      .last()
      .descendants()
      .mapNotNull { (it.hoverEvent()?.value() as? Component)?.plainText() }
      .toList()

  @Test
  fun `a temporary permission works until it expires`() {
    setTemporary()

    assertEquals(PermissionState.ALLOWED, state())
    assertTrue(service.hasPermission(steve, node))
    assertNotNull(service.getPermissions(steve).single().untilAt)
  }

  @Test
  fun `a cached permission stops working once it expires`() {
    val until = gradeway.now().plusSeconds(3)
    service.setPermission(Actor.System, steve, node, true, until).orFail()
    assertEquals(PermissionState.ALLOWED, state())
    assertNotNull(gradeway.caches.playerEffectivePermissions.getIfPresent(steve.id))

    Thread.sleep(
      Duration.between(Instant.now(), until).plusMillis(100).coerceAtLeast(Duration.ZERO),
    )

    assertEquals(PermissionState.NOT_SET, state())
    assertEquals(1, service.getPermissions(steve).size)
  }

  @Test
  fun `an expired denial falls back to the player's roles`() {
    val role = gradeway.roles.create(Actor.System, "vip").orFail()
    gradeway.rolePermissions.setPermission(Actor.System, role, node, true).orFail()
    gradeway.players.addRole(Actor.System, steve, role).orFail()

    setTemporary(enabled = false)
    assertEquals(PermissionState.DENIED, state())

    setExpired(enabled = false, permission = "$node.other")
    transaction(gradeway.database) {
      val entity = service.getPermissions(steve).single { it.permission.value == node }
      (entity as CommonPlayerPermissionEntity).row.untilAt = gradeway.now().minusSeconds(1)
    }
    gradeway.caches.invalidateAll()

    assertEquals(PermissionState.ALLOWED, state())
  }

  @Test
  fun `an expiry in the past is rejected`() {
    val result =
      service.setPermission(Actor.System, steve, node, true, gradeway.now().minusSeconds(1))

    assertEquals(SetPermissionError.UntilInPast, result.errorOrNull())
    assertTrue(service.getPermissions(steve).isEmpty())
  }

  @Test
  fun `the expiry of an existing permission can be changed and removed`() {
    val assigned = Collections.synchronizedList(mutableListOf<PermissionsAssignedEvent>())
    gradeway.events.subscribe(this, PermissionsAssignedEvent::class.java) { assigned += it }

    service.setPermission(Actor.System, steve, node, true).orFail()
    setTemporary()
    assertNotNull(service.getPermissions(steve).single().untilAt)

    service.setPermission(Actor.System, steve, node, true).orFail()
    assertNull(service.getPermissions(steve).single().untilAt)
    assertEquals(
      SetPermissionError.PermissionAlreadyEnabled,
      service.setPermission(Actor.System, steve, node, true).errorOrNull(),
    )
    assertEquals(listOf(false, true, false), assigned.map { it.until != null })
  }

  @Test
  fun `an expired permission doesn't count as existing`() {
    val expired = collectExpired()

    setExpired()
    service.setPermission(Actor.System, steve, node, true).orFail()
    assertEquals(PermissionState.ALLOWED, state())
    assertEquals(1, expired.size)

    service.unsetPermission(Actor.System, steve, node).orFail()
    setExpired()
    service.setPermissions(Actor.System, steve, mapOf(node to true)).orFail()
    assertEquals(PermissionState.ALLOWED, state())

    service.clearPermissions(Actor.System, steve).orFail()
    setExpired()
    assertEquals(
      UnsetPermissionError.PermissionNotFound,
      service.unsetPermission(Actor.System, steve, node).errorOrNull(),
    )
  }

  @Test
  fun `removeExpiredPermissions only removes expired permissions of all players`() {
    val alex = gradeway.players.create(Actor.System, UUID.randomUUID(), "Alex").orFail()
    setTemporary(permission = "$node.temporary")
    service.setPermission(Actor.System, steve, "$node.permanent", true).orFail()
    setExpired(player = alex, enabled = false)
    setExpired()
    val events = collectExpired()

    val removed = service.removeExpiredPermissions(Actor.System).orFail()

    assertEquals(mapOf(steve.id to listOf(node), alex.id to listOf(node)), removed)
    assertEquals(
      setOf("$node.temporary", "$node.permanent"),
      transaction(gradeway.database) {
        service.getPermissions(steve).map { it.permission.value }.toSet()
      },
    )
    assertEquals(
      setOf(Triple(steve.id, node, true), Triple(alex.id, node, false)),
      events.map { Triple(it.playerId, it.permission, it.isEnabled) }.toSet(),
    )
    assertTrue(service.removeExpiredPermissions(Actor.System).orFail().isEmpty())
  }

  @Test
  fun `the inspector knows about the expiry`() {
    setTemporary()
    assertNotNull(
      gradeway.permissions.explainPlayerPermission(steve, node).single().untilAt,
    )
    assertEquals(
      listOf("Steve"),
      gradeway.permissions.findPermissionHolders(node).players.map { it.name },
    )

    setExpired()
    assertTrue(gradeway.permissions.explainPlayerPermission(steve, node).isEmpty())
    assertTrue(gradeway.permissions.findPermissionHolders(node).players.isEmpty())
  }

  @Test
  fun `the commands set and show the expiry`() {
    val set = run("player modify Steve permissions set essentials.fly true 7D").single()
    assertTrue(
      Regex("The permission essentials.fly has been set for player Steve until .+ UTC\\.")
        .matches(set),
      set,
    )
    val remaining = Duration.between(gradeway.now(), service.getPermissions(steve).single().untilAt)
    assertEquals(7, remaining.plusMinutes(5).toDays())

    assertContains(run("why Steve essentials.fly").last(), "essentials.fly (6d 23h)")
    assertTrue(lastHoverTexts().any { "Until: " in it })
    assertContains(run("player modify Steve permissions list").last(), "essentials.fly (6d 23h)")
    assertTrue(lastHoverTexts().any { "Until: " in it })
    assertContains(run("player info Steve").single(), "Permissions: 1")

    run("player modify Steve permissions set essentials.fly false 1h")
    assertFalse(service.hasEffectivePermission(steve, "essentials.fly"))
    assertContains(
      run("why Steve essentials.fly").last(),
      Regex("essentials\\.fly \\(59m( \\d+s)?\\)"),
    )
  }

  @Test
  fun `the command rejects an invalid duration`() {
    assertEquals(
      listOf("soon is not a valid time format."),
      run("player modify Steve permissions set essentials.fly true soon"),
    )
    assertEquals(
      listOf("The expiry time for permission essentials.fly must be in the future."),
      run("player modify Steve permissions set essentials.fly true 0s"),
    )
    assertTrue(service.getPermissions(steve).isEmpty())
  }

  @Test
  fun `the player info only counts permissions that aren't expired`() {
    setExpired()

    assertContains(run("player info Steve").single(), "Permissions: 0")
    assertEquals(
      listOf("No permissions found."),
      run("player modify Steve permissions list"),
    )
  }

  @Test
  fun `the expiry column is added to an existing table`() {
    service.setPermission(Actor.System, steve, node, true).orFail()
    transaction(gradeway.database) {
      exec("ALTER TABLE ${PlayerPermissionsTable.tableName} DROP COLUMN until_at")
    }

    gradeway.databases.disable().getOrElse { error(it.toString()) }
    gradeway.databases.enable().getOrElse { error(it.toString()) }

    assertNull(service.getPermissions(steve).single().untilAt)
    setTemporary()
    assertNotNull(service.getPermissions(steve).single().untilAt)
  }

  /** Keeps the database when it is disabled and enabled again. */
  private class ReconnectingDriver(private val driver: Driver) : Driver(), DatabaseAdapter {
    private var dataSource: DataSource? = null

    override fun createDataSource(environment: Environment): DataSource =
      dataSource
        ?: (driver as DatabaseAdapter).createDataSource(environment).also { dataSource = it }
  }
}
