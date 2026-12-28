/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import java.time.Instant
import java.util.*

/**
 * Read-only service answering questions about *effective* permissions: why an entity has a
 * permission or not ("why") and which entities have it ("who can"). Both follow exactly the same
 * rules as effective permission resolution: own permissions, linked permission templates, active
 * (not paused, not expired) player roles, role groups, and role parents. Entries that are
 * overridden by a closer one are left out.
 */
interface PermissionInspectionService {
  /**
   * Explains why a player effectively has a permission.
   *
   * @param id The UUID of the player.
   * @param permission The permission being checked, e.g. `essentials.home`.
   * @return Every grant path leading to the permission, shortest first. Empty if the player does
   *   not exist or does not have the permission.
   */
  fun explainPlayerPermission(id: UUID, permission: String): List<PermissionGrant>

  /**
   * Explains why a player effectively has a permission.
   *
   * @param entity The player entity.
   * @param permission The permission being checked.
   * @return Every grant path leading to the permission, shortest first.
   */
  fun explainPlayerPermission(entity: PlayerEntity, permission: String): List<PermissionGrant>

  /**
   * Explains why a role effectively has a permission.
   *
   * @param id The UUID of the role.
   * @param permission The permission being checked.
   * @return Every grant path leading to the permission, shortest first. Empty if the role does not
   *   exist or does not have the permission.
   */
  fun explainRolePermission(id: UUID, permission: String): List<PermissionGrant>

  /**
   * Explains why a role effectively has a permission.
   *
   * @param entity The role entity.
   * @param permission The permission being checked.
   * @return Every grant path leading to the permission, shortest first.
   */
  fun explainRolePermission(entity: RoleEntity, permission: String): List<PermissionGrant>

  /**
   * Finds every role and player that effectively has a permission, including those that only
   * inherit it through roles, parents, groups, or templates.
   *
   * @param permission The permission being checked, e.g. `essentials.fly`.
   * @return The roles and players holding the permission, each sorted by name.
   */
  fun findPermissionHolders(permission: String): PermissionHolders

  /**
   * Explains why a permission is denied for a player.
   *
   * @param id The UUID of the player.
   * @param permission The permission being checked, e.g. `essentials.god`.
   * @return Every path to an entry denying the permission, shortest first. Empty if the player does
   *   not exist, has the permission, or it is just not set.
   */
  fun explainPlayerDenial(id: UUID, permission: String): List<PermissionGrant>

  /**
   * Explains why a permission is denied for a player.
   *
   * @param entity The player entity.
   * @param permission The permission being checked.
   * @return Every path to an entry denying the permission, shortest first.
   */
  fun explainPlayerDenial(entity: PlayerEntity, permission: String): List<PermissionGrant>

  /**
   * Explains why a permission is denied for a role.
   *
   * @param id The UUID of the role.
   * @param permission The permission being checked.
   * @return Every path to an entry denying the permission, shortest first. Empty if the role does
   *   not exist, has the permission, or it is just not set.
   */
  fun explainRoleDenial(id: UUID, permission: String): List<PermissionGrant>

  /**
   * Explains why a permission is denied for a role.
   *
   * @param entity The role entity.
   * @param permission The permission being checked.
   * @return Every path to an entry denying the permission, shortest first.
   */
  fun explainRoleDenial(entity: RoleEntity, permission: String): List<PermissionGrant>

  /**
   * Compares the effective permissions of two roles.
   *
   * @param firstId The UUID of the first role.
   * @param secondId The UUID of the second role.
   * @return What only one of the roles has, or `null` if one of them does not exist.
   * @see diffRolePermissions
   */
  fun diffRolePermissions(firstId: UUID, secondId: UUID): PermissionDiff?

  /**
   * Compares the effective permissions of two roles, including what they inherit.
   *
   * Only the stored permission nodes are compared, so a wildcard, prefix, suffix, or regex node of
   * one role is not recognized as covering a node of the other.
   *
   * @param first The first role.
   * @param second The second role.
   * @return What only one of the roles has.
   */
  fun diffRolePermissions(first: RoleEntity, second: RoleEntity): PermissionDiff

  /** A single node on a [PermissionGrant] path. */
  sealed interface GrantSource {
    val id: UUID
    val name: String

    data class Player(override val id: UUID, override val name: String) : GrantSource

    data class Role(override val id: UUID, override val name: String) : GrantSource

    data class Group(override val id: UUID, override val name: String) : GrantSource

    data class Template(override val id: UUID, override val name: String) : GrantSource
  }

  /**
   * One way an entity obtains a permission, or is denied it.
   *
   * @property path The chain from the inspected entity (first) to the entity or template that holds
   *   the matching permission node (last), e.g. `Steve -> VIP -> Member -> basic-cmds`.
   * @property permission The stored permission node that matched, which may differ from the checked
   *   permission for wildcard, prefix, suffix, or regex nodes.
   * @property untilAt When the matching permission expires, null if it is permanent.
   */
  data class PermissionGrant(
    val path: List<GrantSource>,
    val permission: PermissionEntity,
    val untilAt: Instant? = null,
  )

  /**
   * An entity effectively holding a permission.
   *
   * @property direct `true` when the entity itself holds a matching permission or links a template
   *   containing one; `false` when the permission is only inherited.
   */
  data class PermissionHolder(
    val id: UUID,
    val name: String,
    val direct: Boolean,
  )

  data class PermissionHolders(
    val roles: List<PermissionHolder>,
    val players: List<PermissionHolder>,
  )

  /**
   * The effective permissions that only one of two roles has.
   *
   * A permission allowed for one role and denied for the other is part of both sides.
   */
  data class PermissionDiff(
    val onlyInFirst: PermissionEntries,
    val onlyInSecond: PermissionEntries,
  ) {
    val isEmpty: Boolean
      get() = onlyInFirst.isEmpty && onlyInSecond.isEmpty
  }

  /** Stored permission nodes by their effect, each sorted by value. */
  data class PermissionEntries(
    val allowed: List<PermissionEntity>,
    val denied: List<PermissionEntity>,
  ) {
    val isEmpty: Boolean
      get() = allowed.isEmpty() && denied.isEmpty()
  }
}
