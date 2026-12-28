/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.*

abstract class CommonDeniedPermissionContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

  private fun createRole(): RoleEntity =
    gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }

  private fun createPlayer(): PlayerEntity =
    gradeway.players
      .create(
        Actor.System,
        UUID.randomUUID(),
        uniqueName("player"),
      )
      .getOrElse { error(it.toString()) }

  private val node = "gradeway.test.${UUID.randomUUID()}"

  private fun createRole(weight: Int, enabled: Boolean? = null): RoleEntity =
    createRole().also { role ->
      gradeway.roles.setWeight(Actor.System, role, weight).getOrElse { error(it.toString()) }
      if (enabled != null) role.set(enabled)
    }

  private fun RoleEntity.set(enabled: Boolean, permission: String = node) {
    gradeway.rolePermissions.setPermission(Actor.System, this, permission, enabled).getOrElse {
      error(it.toString())
    }
  }

  private fun PlayerEntity.set(enabled: Boolean) {
    gradeway.playerPermissions.setPermission(Actor.System, this, node, enabled).getOrElse {
      error(it.toString())
    }
  }

  private fun RoleEntity.inherit(parent: RoleEntity) {
    gradeway.roles.addParent(Actor.System, this, parent).getOrElse { error(it.toString()) }
  }

  private fun createPlayer(vararg roles: RoleEntity): PlayerEntity =
    createPlayer().also { player ->
      roles.forEach { role ->
        gradeway.players.addRole(Actor.System, player, role, null).getOrElse {
          error(it.toString())
        }
      }
    }

  private fun createPrefix(): String {
    val prefix = "gradeway.test.${UUID.randomUUID()}."
    gradeway.permissions
      .createPermission(Actor.System, prefix, PermissionEntity.Type.STARTS_WITH)
      .getOrElse { error(it.toString()) }
    return prefix
  }

  private fun stateOf(player: PlayerEntity): PermissionState =
    gradeway.playerPermissions.getEffectivePermissionState(player, node)

  private fun stateOf(role: RoleEntity): PermissionState =
    gradeway.rolePermissions.getEffectivePermissionState(role, node)

  @Test
  fun `the player's own entry wins over its roles`() {
    val denied = createPlayer(createRole(100, true)).also { it.set(false) }
    val allowed = createPlayer(createRole(100, false)).also { it.set(true) }

    assertEquals(PermissionState.DENIED, stateOf(denied))
    assertFalse(gradeway.playerPermissions.hasEffectivePermission(denied, node))
    assertEquals(PermissionState.ALLOWED, stateOf(allowed))
  }

  @Test
  fun `the role with the highest weight wins`() {
    assertEquals(
      PermissionState.DENIED,
      stateOf(createPlayer(createRole(10, true), createRole(20, false))),
    )
    assertEquals(
      PermissionState.ALLOWED,
      stateOf(createPlayer(createRole(10, false), createRole(20, true))),
    )
  }

  @Test
  fun `a denied permission wins among roles with the same weight`() {
    assertEquals(
      PermissionState.DENIED,
      stateOf(createPlayer(createRole(10, true), createRole(10, false))),
    )
  }

  @Test
  fun `a role wins over its parents and parents win by weight`() {
    val role = createRole(1, true)
    role.inherit(createRole(99, false))
    assertEquals(PermissionState.ALLOWED, stateOf(role))

    val child = createRole(1)
    child.inherit(createRole(10, true))
    child.inherit(createRole(20, false))
    assertEquals(PermissionState.DENIED, stateOf(child))
  }

  @Test
  fun `every active role wins over the parents of a higher role`() {
    val high = createRole(20)
    high.inherit(createRole(99, false))

    assertEquals(PermissionState.ALLOWED, stateOf(createPlayer(high, createRole(10, true))))
  }

  @Test
  fun `a paused role does not deny permissions`() {
    val denying = createRole(20, false)
    val player = createPlayer(denying, createRole(10, true))
    gradeway.players.pauseRole(Actor.System, player, denying).getOrElse { error(it.toString()) }

    assertEquals(PermissionState.ALLOWED, stateOf(player))
  }

  @Test
  fun `a denied permission of a group wins over the role using it`() {
    val role = createRole(10, true)
    val group =
      gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
    gradeway.groupPermissions.setPermission(Actor.System, group, node, false).getOrElse {
      error(it.toString())
    }
    gradeway.groups.addRoleToGroup(Actor.System, group, role).getOrElse { error(it.toString()) }

    assertEquals(
      PermissionState.DENIED,
      gradeway.groupPermissions.getEffectivePermissionState(group, node),
    )
    assertEquals(PermissionState.DENIED, stateOf(role))
  }

  @Test
  fun `a denied permission wins over a linked template`() {
    val role = createRole(10, false)
    val template =
      gradeway.templates.createTemplate(Actor.System, uniqueName("template")).getOrElse {
        error(it.toString())
      }
    val permission =
      gradeway.permissions.findPermissionByValue(node) ?: error("missing permission $node")
    gradeway.templates.addPermissionToTemplate(Actor.System, template, permission).getOrElse {
      error(it.toString())
    }
    gradeway.templates.linkTemplateToRole(Actor.System, template, role).getOrElse {
      error(it.toString())
    }

    assertEquals(PermissionState.DENIED, stateOf(role))
  }

  @Test
  fun `a single permission can be denied from a prefix`() {
    val prefix = createPrefix()
    val role = createRole()
    role.set(true, prefix)
    role.set(false, "${prefix}god")

    assertTrue(gradeway.rolePermissions.hasEffectivePermission(role, "${prefix}home"))
    assertFalse(gradeway.rolePermissions.hasEffectivePermission(role, "${prefix}god"))
    assertFalse(gradeway.rolePermissions.hasPermission(role, "${prefix}god"))
    assertEquals(
      setOf(prefix),
      gradeway.rolePermissions.getEffectivePermissions(role).map { it.value }.toSet(),
    )
  }

  @Test
  fun `getEffectivePermissions leaves out overridden permissions`() {
    val prefix = createPrefix()
    val parent = createRole()
    parent.set(true, "${prefix}home")
    parent.set(true, node)
    val role = createRole()
    role.set(false, prefix)
    role.inherit(parent)

    assertEquals(
      setOf(node),
      gradeway.rolePermissions.getEffectivePermissions(role).map { it.value }.toSet(),
    )
  }

  @Test
  fun `a permission nobody set is not set`() {
    assertEquals(PermissionState.NOT_SET, stateOf(createPlayer(createRole(10))))
  }

  @Test
  fun `changing a weight changes which role wins`() {
    val denying = createRole(10, false)
    val player = createPlayer(denying, createRole(20, true))
    assertEquals(PermissionState.ALLOWED, stateOf(player))

    gradeway.roles.setWeight(Actor.System, denying, 30).getOrElse { error(it.toString()) }

    assertEquals(PermissionState.DENIED, stateOf(player))
  }
}
