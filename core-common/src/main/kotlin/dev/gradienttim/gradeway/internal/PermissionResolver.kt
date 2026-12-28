/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.SharedPermissionTemplateEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.PermissionReference
import dev.gradienttim.gradeway.reference.PermissionTemplateReference
import java.time.Instant
import java.util.*

/** Collects what allows or denies permissions, ordered by who wins. */
internal class PermissionResolver(private val gradeway: CommonGradeway<*>) {
  /**
   * One level of the resolution. Permissions of groups and templates belong to the role or player
   * using them.
   *
   * @property ownerIds The player or the roles sharing this level.
   * @property validUntil When the first temporary permission of this level expires.
   */
  class Source(
    val ownerIds: Set<UUID>,
    val level: EffectivePermissions.Level,
    val validUntil: Instant? = null,
  )

  fun sourcesOf(player: PlayerEntity): List<Source> {
    val own = Entries().apply { addAllOf(player) }
    return listOf(Source(setOf(player.id), own.toLevel(), own.validUntil)) +
      sourcesOf(player.activeRoles(gradeway))
  }

  fun sourcesOf(role: RoleEntity): List<Source> = sourcesOf(listOf(role))

  fun resolve(player: PlayerEntity): EffectivePermissions = effectiveOf(sourcesOf(player))

  fun resolve(role: RoleEntity): EffectivePermissions = effectiveOf(sourcesOf(role))

  fun resolve(group: GroupEntity): EffectivePermissions =
    EffectivePermissions(listOf(Entries().apply { addAllOf(group) }.toLevel()))

  private fun sourcesOf(roots: List<RoleEntity>): List<Source> =
    gradeway.roleLevels(roots).map { roles ->
      val entries = Entries()
      roles.forEach { role ->
        entries.addAllOf(role)
        role.groups.loaded().forEach { entries.addAllOf(it.group) }
      }
      Source(roles.map { it.id }.toSet(), entries.toLevel())
    }

  private fun effectiveOf(sources: List<Source>) =
    EffectivePermissions(
      levels =
        sources.map { it.level }.filter { it.allowed.isNotEmpty() || it.denied.isNotEmpty() },
      validUntil = sources.mapNotNull { it.validUntil }.minOrNull(),
    )

  private inner class Entries {
    private val now = gradeway.now()
    private val allowed = mutableSetOf<PermissionEntity>()
    private val denied = mutableSetOf<PermissionEntity>()

    var validUntil: Instant? = null
      private set

    fun <TEntity> addAllOf(entity: TEntity)
      where
        TEntity : PermissionReference<out SharedPermissionEntity>,
        TEntity : PermissionTemplateReference<out SharedPermissionTemplateEntity> {
      val active = entity.permissions.loaded().filter { it.isActive(now) }
      active.forEach { (if (it.isEnabled) allowed else denied) += it.permission }
      validUntil = (active.mapNotNull { it.expiresAt } + listOfNotNull(validUntil)).minOrNull()

      entity.permissionTemplates.loaded().forEach { link ->
        allowed += link.permissionTemplate.permissions.loaded().map { it.permission }
      }
    }

    fun toLevel() = EffectivePermissions.Level(allowed, denied)
  }
}

/**
 * The players or roles whose entries lead to [state], leaving out everything that is overridden by
 * a closer entry with the opposite effect.
 */
internal fun List<PermissionResolver.Source>.decidingOwnerIds(
  permission: String,
  state: PermissionState,
): Set<UUID> = map {
  it.ownerIds to it.level.getState(permission)
}
  .takeWhile { (_, levelState) -> levelState == state || levelState == PermissionState.NOT_SET }
  .flatMap { (ownerIds, _) -> ownerIds }
  .toSet()
