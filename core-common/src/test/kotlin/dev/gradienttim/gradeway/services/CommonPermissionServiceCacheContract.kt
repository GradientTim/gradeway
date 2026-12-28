/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.messaging.payloads.CacheFlushPayload
import dev.gradienttim.gradeway.messaging.payloads.EventPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerPermissionChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.RolePermissionsClearedPayload
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.time.Duration
import java.util.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

abstract class CommonPermissionServiceCacheContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun createRoleWithPermission(permission: String): RoleEntity {
    val roleName = "role-${UUID.randomUUID().toString().take(8)}"
    val role = gradeway.roles.create(Actor.System, roleName).getOrElse { error(it.toString()) }
    gradeway.rolePermissions.setPermission(Actor.System, role, permission).getOrElse {
      error(it.toString())
    }
    return role
  }

  private fun createPlayerWithRole(role: RoleEntity): PlayerEntity {
    val playerName = "player-${UUID.randomUUID().toString().take(8)}"
    val player =
      gradeway.players
        .create(
          Actor.System,
          UUID.randomUUID(),
          playerName,
        )
        .getOrElse { error(it.toString()) }
    gradeway.players.addRole(Actor.System, player, role).getOrElse { error(it.toString()) }
    return player
  }

  @Test
  fun `effective player permissions are cached across calls`() {
    val permission = "gradeway.test.cache"
    val role = createRoleWithPermission(permission)
    val player = createPlayerWithRole(role)

    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

    // Bypasses CommonRolePermissionService.setPermission entirely, so no invalidation is published
    // -
    // if the cache is actually being consulted, this change must not be visible yet.
    transaction(gradeway.database) {
      role.permissions.loaded().first().isEnabled = false
    }

    assertTrue(
      gradeway.playerPermissions.hasEffectivePermission(player, permission),
      "expected the cached (stale) result, proving the cache is actually being consulted",
    )
  }

  @Test
  fun `explicit publish on role permission change invalidates the player cache`() {
    val permission = "gradeway.test.publish"
    val role = createRoleWithPermission(permission)
    val player = createPlayerWithRole(role)

    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

    gradeway.rolePermissions
      .setPermission(Actor.System, role, permission, enabled = false)
      .getOrElse { error(it.toString()) }

    assertFalse(
      gradeway.playerPermissions.hasEffectivePermission(player, permission),
      "expected the cache to be invalidated by the RolePermissionChangedPayload published from setPermission",
    )
  }

  @Test
  fun `clearing a player's permissions invalidates that player's effective permission cache`() {
    val permission = "gradeway.test.clear"
    val player =
      gradeway.players
        .create(
          Actor.System,
          UUID.randomUUID(),
          "player-${UUID.randomUUID().toString().take(8)}",
        )
        .getOrElse { error(it.toString()) }
    gradeway.playerPermissions
      .setPermission(
        Actor.System,
        player,
        permission,
        true,
      )
      .getOrElse { error(it.toString()) }

    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

    gradeway.playerPermissions.clearPermissions(Actor.System, player).getOrElse {
      error(it.toString())
    }

    assertFalse(
      gradeway.playerPermissions.hasEffectivePermission(player, permission),
      "expected the PlayerPermissionsClearedPayload published from clearPermissions to invalidate the cache",
    )
  }

  @Test
  fun `clearing a role's permissions publishes a single general cleared payload`() {
    val role = createRoleWithPermission("gradeway.test.clear-role")
    gradeway.rolePermissions
      .setPermission(
        Actor.System,
        role,
        "gradeway.test.clear-role.other",
      )
      .getOrElse { error(it.toString()) }

    val received = mutableListOf<MessagingPayload>()
    gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

    gradeway.rolePermissions.clearPermissions(Actor.System, role).getOrElse { error(it.toString()) }

    assertEquals(
      listOf<MessagingPayload>(RolePermissionsClearedPayload(role.id.toString())),
      received,
      "expected exactly one general cleared payload instead of one per removed permission",
    )
  }

  @Test
  fun `publishing a cache flush invalidates the player cache`() {
    val permission = "gradeway.test.cacheflush"
    val role = createRoleWithPermission(permission)
    val player = createPlayerWithRole(role)

    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

    // Simulates the bulk-write path (migration/backup import) that bypasses the services and
    // their per-mutation payloads entirely, so it can only rely on an explicit full flush.
    transaction(gradeway.database) {
      role.permissions.loaded().first().isEnabled = false
    }
    gradeway.messaging.publish(CacheFlushPayload)

    assertFalse(
      gradeway.playerPermissions.hasEffectivePermission(player, permission),
      "expected CacheFlushPayload to invalidate the cache with no broker connected",
    )
  }

  @Test
  fun `deleting a role through EntityHook invalidates the player cache`() {
    val permission = "gradeway.test.entityhook"
    val role = createRoleWithPermission(permission)
    val player = createPlayerWithRole(role)
    val roleId = role.id

    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

    gradeway.roles.delete(Actor.System, roleId).getOrElse { error(it.toString()) }

    assertFalse(
      gradeway.playerPermissions.hasEffectivePermission(player, permission),
      "expected EntityHook's RoleChangedPayload(DELETED) to invalidate the cache with no broker connected",
    )
  }

  @Test
  fun `a cache filled without its service is still invalidated`() {
    val permission = "gradeway.test.direct-cache"
    val role = createRoleWithPermission(permission)
    val player = createPlayerWithRole(role)

    assertTrue(
      gradeway.caches.playerEffectivePermissions.get(player.id).allowed.any {
        it.value == permission
      },
    )

    gradeway.rolePermissions.clearPermissions(Actor.System, role).getOrElse { error(it.toString()) }

    assertTrue(gradeway.caches.playerEffectivePermissions.get(player.id).allowed.isEmpty())
  }

  @Test
  fun `cached permissions, weight and attributes of a role stop applying once it expires`() {
    val permission = "gradeway.test.expiry"
    val key = Key.key("chat", "prefix")
    val role = createRoleWithPermission(permission)
    gradeway.roles.setWeight(Actor.System, role, 50).getOrElse { error(it.toString()) }
    gradeway.roleAttributes
      .addAttribute(Actor.System, role, Attribute.ofString(key, "VIP"))
      .getOrElse { error(it.toString()) }
    val player = createPlayerWithRole(role)
    val until = gradeway.now().plusSeconds(3)
    gradeway.players.setRoleUntilAt(Actor.System, player, role, until).getOrElse {
      error(it.toString())
    }

    assertContains(gradeway.caches.playerEffectiveAttributes.get(player.id), key)
    assertEquals(50, gradeway.players.getEffectiveWeight(player))
    assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))
    assertNotNull(gradeway.caches.playerEffectivePermissions.getIfPresent(player.id))

    val remaining = Duration.between(gradeway.now(), until).plusMillis(100)
    Thread.sleep(remaining.coerceAtLeast(Duration.ZERO))

    // The permissions come last, since resolving them also removes the expired role.
    assertFalse(key in gradeway.caches.playerEffectiveAttributes.get(player.id))
    assertEquals(0, gradeway.players.getEffectiveWeight(player))
    assertFalse(gradeway.playerPermissions.hasEffectivePermission(player, permission))
  }

  @Test
  fun `a permission check on another thread during a change does not cache the old state`() {
    val permission = "gradeway.test.concurrent"
    val player = createPlayerWithRole(createRoleWithPermission("*"))
    val otherThread = Executors.newSingleThreadExecutor()
    // Like Paper, which checks permissions on another thread to send the command list again.
    gradeway.messaging.subscribe { payload ->
      if (payload is PlayerPermissionChangedPayload) {
        otherThread
          .submit { gradeway.playerPermissions.hasEffectivePermission(player, permission) }
          .get(10, TimeUnit.SECONDS)
      }
    }

    try {
      assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))

      gradeway.playerPermissions.setPermission(Actor.System, player, permission, false).getOrElse {
        error(it.toString())
      }
      assertFalse(gradeway.playerPermissions.hasEffectivePermission(player, permission))

      gradeway.playerPermissions.unsetPermission(Actor.System, player, permission).getOrElse {
        error(it.toString())
      }
      assertTrue(gradeway.playerPermissions.hasEffectivePermission(player, permission))
    } finally {
      otherThread.shutdownNow()
    }
  }
}
