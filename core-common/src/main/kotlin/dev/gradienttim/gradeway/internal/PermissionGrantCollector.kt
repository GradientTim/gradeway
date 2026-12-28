/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.SharedPermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.PermissionReference
import dev.gradienttim.gradeway.reference.PermissionTemplateReference
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.GrantSource
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.PermissionGrant
import java.time.Instant
import java.util.*

/**
 * Collects the paths to every entry that allows or denies a permission, depending on [state].
 *
 * @property ownerIds The player and roles whose entries count, see [decidingOwnerIds].
 */
internal class PermissionGrantCollector(
  private val permission: String,
  private val state: PermissionState,
  private val ownerIds: Set<UUID>,
  private val gradeway: CommonGradeway<*>,
) {
  private val grants = mutableListOf<PermissionGrant>()
  private val now = gradeway.now()

  fun result(): List<PermissionGrant> =
    grants
      .distinctBy { grant -> grant.path.map { it.id } to grant.permission.id }
      .sortedBy { it.path.size }

  fun collectPlayer(player: PlayerEntity) {
    val path = listOf(GrantSource.Player(player.id, player.name))
    if (player.id in ownerIds) {
      collectEntries(path, player)
    }
    player.activeRoles(gradeway).forEach { collectRole(path, it, emptySet()) }
  }

  fun collectRole(path: List<GrantSource>, role: RoleEntity, ancestors: Set<UUID>) {
    val roleId = role.id
    if (roleId in ancestors || grants.size >= MAX_GRANTS || !leadsToEntry(roleId)) {
      return
    }

    val rolePath = path + GrantSource.Role(roleId, role.name)
    if (roleId in ownerIds) {
      collectEntries(rolePath, role)
      role.groups.loaded().forEach {
        val group = it.group
        collectEntries(rolePath + GrantSource.Group(group.id, group.name), group)
      }
    }
    role.parents.loaded().forEach { collectRole(rolePath, it.parent, ancestors + roleId) }
  }

  private fun leadsToEntry(roleId: UUID): Boolean =
    gradeway.caches.roleEffectivePermissions.get(roleId).levels.any { level ->
      val entries = if (state == PermissionState.DENIED) level.denied else level.allowed
      entries.any { it.validatePermission(permission) }
    }

  private fun <TEntity> collectEntries(path: List<GrantSource>, entity: TEntity)
    where
      TEntity : PermissionReference<out SharedPermissionEntity>,
      TEntity : PermissionTemplateReference<out SharedPermissionTemplateEntity> {
    val isAllowed = state == PermissionState.ALLOWED
    entity.permissions
      .loaded()
      .filter { it.isEnabled == isAllowed && it.isActive(now) }
      .forEach { add(path, it.permission, it.expiresAt) }

    // Templates can only allow permissions.
    if (!isAllowed) return
    entity.permissionTemplates.loaded().forEach { link ->
      val template = link.permissionTemplate
      val templatePath = path + GrantSource.Template(template.id, template.name)
      template.permissions.loaded().forEach { add(templatePath, it.permission) }
    }
  }

  private fun add(
    path: List<GrantSource>,
    permissionEntity: PermissionEntity,
    untilAt: Instant? = null,
  ) {
    if (grants.size < MAX_GRANTS && permissionEntity.validatePermission(permission)) {
      grants += PermissionGrant(path, permissionEntity, untilAt)
    }
  }

  companion object {
    /** Upper bound on reported grant paths, keeping pathological hierarchies cheap to explain. */
    const val MAX_GRANTS = 50
  }
}
