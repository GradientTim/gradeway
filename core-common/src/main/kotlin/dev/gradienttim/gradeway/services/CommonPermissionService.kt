/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.database.models.permission.*
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.SharedPermissionTemplateEntity
import dev.gradienttim.gradeway.entity.group.toApi
import dev.gradienttim.gradeway.entity.permission.*
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.permission.*
import dev.gradienttim.gradeway.extensions.*
import dev.gradienttim.gradeway.internal.PermissionGrantCollector
import dev.gradienttim.gradeway.internal.PermissionResolver
import dev.gradienttim.gradeway.internal.decidingOwnerIds
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.query.permissionQuery
import dev.gradienttim.gradeway.reference.PermissionReference
import dev.gradienttim.gradeway.reference.PermissionTemplateReference
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.*
import dev.gradienttim.gradeway.spec.PermissionCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.resulted
import java.util.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LargeClass", "TooManyFunctions")
class CommonPermissionService(
  val gradeway: CommonGradeway<*>,
) : PermissionService {
  override fun query(): Query<PermissionEntity> = gradeway.permissionQuery()

  override fun createPermission(
    actor: Actor,
    value: String,
    type: PermissionEntity.Type,
  ): GradewayResult<PermissionEntity, PermissionService.CreatePermissionError> =
    gradeway.audited<_, PermissionService.CreatePermissionError>(
      actor = actor,
      onException = { throwable ->
        if (throwable.isIntegrityConstraintViolation()) {
          PermissionService.CreatePermissionError.AlreadyExists
        } else {
          PermissionService.CreatePermissionError.Unexpected(throwable)
        }
      },
    ) { audit ->
      if (!value.isPermissionValueValid()) {
        fail(PermissionService.CreatePermissionError.InvalidValue)
      }
      val spec = PermissionCreateSpec(value, type)
      fireCancellable(
        gradeway,
        PermissionNodeCreateEvent(actor, spec),
        PermissionService.CreatePermissionError.Cancelled,
      )
      transaction(gradeway.database) {
        PermissionRow.new {
            this.value = spec.value
            this.type = spec.type
          }
          .toApi(gradeway)
          .also {
            audit.created(it)
            audit.emit(PermissionNodeCreatedEvent(actor, it.id, it.value, it.type))
          }
      }
    }

  override fun deletePermission(
    actor: Actor,
    id: UUID,
  ): GradewayResult<Unit, PermissionService.DeletePermissionError> =
    resulted<_, PermissionService.DeletePermissionError>(
      PermissionService.DeletePermissionError::Unexpected,
    ) {
      val entity =
        findPermissionById(id) ?: fail(PermissionService.DeletePermissionError.EntityNotFound)
      deletePermission(actor, entity).bind()
    }

  override fun deletePermission(
    actor: Actor,
    entity: PermissionEntity,
  ): GradewayResult<Unit, PermissionService.DeletePermissionError> =
    gradeway.audited<_, PermissionService.DeletePermissionError>(
      actor = actor,
      onException = PermissionService.DeletePermissionError::Unexpected,
    ) { audit ->
      if (entity !is CommonPermissionEntity) {
        val throwable = Throwable("Entity is not a type of CommonPermissionEntity")
        fail(PermissionService.DeletePermissionError.Unexpected(throwable))
      }
      fireCancellable(
        gradeway,
        PermissionNodeDeleteEvent(actor, entity),
        PermissionService.DeletePermissionError.Cancelled,
      )

      transaction(gradeway.database) {
        audit.deleted(entity)
        audit.emit(PermissionNodeDeletedEvent(actor, entity.id, entity.value))
        entity.row.delete()
      }
    }

  override fun deletePermission(
    actor: Actor,
    idOrValue: String,
  ): GradewayResult<Unit, PermissionService.DeletePermissionError> =
    resulted<_, PermissionService.DeletePermissionError>(
      PermissionService.DeletePermissionError::Unexpected,
    ) {
      val entity =
        findPermissionByIdOrValue(idOrValue)
          ?: fail(PermissionService.DeletePermissionError.EntityNotFound)
      deletePermission(actor, entity).bind()
    }

  override fun updatePermissionValue(
    actor: Actor,
    id: UUID,
    value: String,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionValueError> =
    resulted<_, PermissionService.UpdatePermissionValueError>(
      onException = PermissionService.UpdatePermissionValueError::Unexpected,
    ) {
      val entity =
        findPermissionById(id) ?: fail(PermissionService.UpdatePermissionValueError.EntityNotFound)
      updatePermissionValue(actor, entity, value).bind()
    }

  override fun updatePermissionValue(
    actor: Actor,
    entity: PermissionEntity,
    value: String,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionValueError> =
    gradeway.audited<_, PermissionService.UpdatePermissionValueError>(
      actor = actor,
      onException = PermissionService.UpdatePermissionValueError::Unexpected,
    ) { audit ->
      if (entity.value == value) {
        fail(PermissionService.UpdatePermissionValueError.ValueAlreadySet)
      }
      if (!value.isPermissionValueValid()) {
        fail(PermissionService.UpdatePermissionValueError.InvalidValue)
      }

      if (entity !is CommonPermissionEntity) {
        val throwable = Throwable("Entity is not a type of CommonPermissionEntity")
        fail(PermissionService.UpdatePermissionValueError.Unexpected(throwable))
      }
      fireCancellable(
        gradeway,
        PermissionNodeValueChangeEvent(actor, entity, value),
        PermissionService.UpdatePermissionValueError.Cancelled,
      )

      transaction(gradeway.database) {
        val before = entity.snapshot()
        audit.emit(PermissionNodeValueChangedEvent(actor, entity.id, entity.value, value))
        entity.row.value = value
        val flushed = entity.row.flush()
        audit.updated(entity, before)
        flushed
      }
    }

  override fun updatePermissionValue(
    actor: Actor,
    idOrValue: String,
    value: String,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionValueError> =
    resulted<_, PermissionService.UpdatePermissionValueError>(
      onException = PermissionService.UpdatePermissionValueError::Unexpected,
    ) {
      val entity =
        findPermissionByIdOrValue(idOrValue)
          ?: fail(PermissionService.UpdatePermissionValueError.EntityNotFound)
      updatePermissionValue(actor, entity, value).bind()
    }

  override fun updatePermissionType(
    actor: Actor,
    id: UUID,
    type: PermissionEntity.Type,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionTypeError> =
    resulted<_, PermissionService.UpdatePermissionTypeError>(
      onException = PermissionService.UpdatePermissionTypeError::Unexpected,
    ) {
      val entity =
        findPermissionById(id) ?: fail(PermissionService.UpdatePermissionTypeError.EntityNotFound)
      updatePermissionType(actor, entity, type).bind()
    }

  override fun updatePermissionType(
    actor: Actor,
    entity: PermissionEntity,
    type: PermissionEntity.Type,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionTypeError> =
    gradeway.audited<_, PermissionService.UpdatePermissionTypeError>(
      actor = actor,
      onException = PermissionService.UpdatePermissionTypeError::Unexpected,
    ) { audit ->
      if (entity.type == type) {
        fail(PermissionService.UpdatePermissionTypeError.TypeAlreadySet)
      }

      if (entity !is CommonPermissionEntity) {
        val throwable = Throwable("Entity is not a type of CommonPermissionEntity")
        fail(PermissionService.UpdatePermissionTypeError.Unexpected(throwable))
      }
      fireCancellable(
        gradeway,
        PermissionNodeTypeChangeEvent(actor, entity, type),
        PermissionService.UpdatePermissionTypeError.Cancelled,
      )

      transaction(gradeway.database) {
        val before = entity.snapshot()
        audit.emit(PermissionNodeTypeChangedEvent(actor, entity.id, entity.type, type))
        entity.row.type = type
        val flushed = entity.row.flush()
        audit.updated(entity, before)
        flushed
      }
    }

  override fun updatePermissionType(
    actor: Actor,
    idOrValue: String,
    type: PermissionEntity.Type,
  ): GradewayResult<Boolean, PermissionService.UpdatePermissionTypeError> =
    resulted<_, PermissionService.UpdatePermissionTypeError>(
      onException = PermissionService.UpdatePermissionTypeError::Unexpected,
    ) {
      val entity =
        findPermissionByIdOrValue(idOrValue)
          ?: fail(PermissionService.UpdatePermissionTypeError.EntityNotFound)
      updatePermissionType(actor, entity, type).bind()
    }

  override fun findPermissionById(id: UUID): PermissionEntity? {
    return try {
      transaction(gradeway.database) {
        PermissionRow.findById(id)?.toApi(gradeway)
      }
    } catch (throwable: Throwable) {
      gradeway.logger.error("Failed to find permission by id '$id': ${throwable.localizedMessage}")
      null
    }
  }

  override fun findPermissionByValue(value: String): PermissionEntity? {
    return try {
      transaction(gradeway.database) {
        PermissionRow.find { PermissionsTable.value eq value }.firstOrNull()?.toApi(gradeway)
      }
    } catch (throwable: Throwable) {
      gradeway.logger.error(
        "Failed to find permission by value '$value': ${throwable.localizedMessage}",
      )
      null
    }
  }

  override fun findPermissionByIdOrValue(value: String): PermissionEntity? {
    return try {
      transaction(gradeway.database) {
        PermissionRow.find {
            (PermissionsTable.id eqUuidStr value) or (PermissionsTable.value eq value)
          }
          .limit(1)
          .firstOrNull()
          ?.toApi(gradeway)
      }
    } catch (throwable: Throwable) {
      gradeway.logger.error(
        "Failed to find permission by id or name '$value': ${throwable.localizedMessage}",
      )
      null
    }
  }

  override fun explainPlayerPermission(id: UUID, permission: String): List<PermissionGrant> {
    val entity = gradeway.players.findById(id) ?: return emptyList()
    return explainPlayerPermission(entity, permission)
  }

  override fun explainPlayerPermission(
    entity: PlayerEntity,
    permission: String,
  ): List<PermissionGrant> = explainPlayer(entity, permission, PermissionState.ALLOWED)

  override fun explainPlayerDenial(id: UUID, permission: String): List<PermissionGrant> {
    val entity = gradeway.players.findById(id) ?: return emptyList()
    return explainPlayerDenial(entity, permission)
  }

  override fun explainPlayerDenial(
    entity: PlayerEntity,
    permission: String,
  ): List<PermissionGrant> = explainPlayer(entity, permission, PermissionState.DENIED)

  override fun explainRolePermission(id: UUID, permission: String): List<PermissionGrant> {
    val entity = gradeway.roles.findById(id) ?: return emptyList()
    return explainRolePermission(entity, permission)
  }

  override fun explainRolePermission(
    entity: RoleEntity,
    permission: String,
  ): List<PermissionGrant> = explainRole(entity, permission, PermissionState.ALLOWED)

  override fun explainRoleDenial(id: UUID, permission: String): List<PermissionGrant> {
    val entity = gradeway.roles.findById(id) ?: return emptyList()
    return explainRoleDenial(entity, permission)
  }

  override fun explainRoleDenial(
    entity: RoleEntity,
    permission: String,
  ): List<PermissionGrant> = explainRole(entity, permission, PermissionState.DENIED)

  override fun diffRolePermissions(firstId: UUID, secondId: UUID): PermissionDiff? {
    val first = gradeway.roles.findById(firstId) ?: return null
    val second = gradeway.roles.findById(secondId) ?: return null
    return diffRolePermissions(first, second)
  }

  override fun diffRolePermissions(first: RoleEntity, second: RoleEntity): PermissionDiff {
    val firstPermissions = gradeway.caches.roleEffectivePermissions.get(first.id)
    val secondPermissions = gradeway.caches.roleEffectivePermissions.get(second.id)
    return PermissionDiff(
      onlyInFirst = firstPermissions - secondPermissions,
      onlyInSecond = secondPermissions - firstPermissions,
    )
  }

  private operator fun EffectivePermissions.minus(other: EffectivePermissions) =
    PermissionEntries(
      allowed = (allowed - other.allowed).sortedBy { it.value },
      denied = (denied - other.denied).sortedBy { it.value },
    )

  private fun explainPlayer(
    player: PlayerEntity,
    permission: String,
    state: PermissionState,
  ): List<PermissionGrant> {
    if (gradeway.playerPermissions.getEffectivePermissionState(player.id, permission) != state) {
      return emptyList()
    }
    return transaction(gradeway.database) {
      val sources = PermissionResolver(gradeway).sourcesOf(player)
      val ownerIds = sources.decidingOwnerIds(permission, state)
      PermissionGrantCollector(permission, state, ownerIds, gradeway)
        .apply { collectPlayer(player) }
        .result()
    }
  }

  private fun explainRole(
    role: RoleEntity,
    permission: String,
    state: PermissionState,
  ): List<PermissionGrant> {
    if (gradeway.rolePermissions.getEffectivePermissionState(role.id, permission) != state) {
      return emptyList()
    }
    return transaction(gradeway.database) {
      val sources = PermissionResolver(gradeway).sourcesOf(role)
      val ownerIds = sources.decidingOwnerIds(permission, state)
      PermissionGrantCollector(permission, state, ownerIds, gradeway)
        .apply { collectRole(emptyList(), role, emptySet()) }
        .result()
    }
  }

  override fun findPermissionHolders(permission: String): PermissionHolders {
    return transaction(gradeway.database) {
      val matchingPermissionIds =
        PermissionRow.all()
          .map { it.toApi(gradeway) }
          .filter { it.validatePermission(permission) }
          .map { it.id }

      val roles = findRoleHolders(permission)
      val players =
        findPlayerHolders(
          permission = permission,
          matchingPermissionIds = matchingPermissionIds,
          holderRoleIds = roles.map { it.id },
        )

      PermissionHolders(roles = roles, players = players)
    }
  }

  private fun findRoleHolders(permission: String): List<PermissionHolder> {
    return findRoleIds()
      .filter { roleId -> gradeway.rolePermissions.hasEffectivePermission(roleId, permission) }
      .mapNotNull { roleId -> gradeway.roles.findById(roleId) }
      .map { role ->
        PermissionHolder(
          id = role.id,
          name = role.name,
          direct = holdsDirectly(role, permission),
        )
      }
      .sortedBy { it.name.lowercase() }
  }

  private fun findPlayerHolders(
    permission: String,
    matchingPermissionIds: List<UUID>,
    holderRoleIds: List<UUID>,
  ): List<PermissionHolder> {
    if (matchingPermissionIds.isEmpty()) {
      return emptyList()
    }

    val deniedIds = findPlayersWithEntry(matchingPermissionIds, enabled = false)
    val directIds =
      findPlayersWithEntry(matchingPermissionIds, enabled = true) +
        findPlayersWithTemplate(matchingPermissionIds) - deniedIds

    // A role only keeps players from having a permission through another role if it denies it, so
    // everyone else doesn't have to be resolved one by one.
    val possiblyDeniedIds = findPlayersWithActiveRole(findDenyingRoleIds(permission))
    val inheritingIds =
      (findPlayersWithActiveRole(holderRoleIds) - deniedIds - directIds).filter {
        it !in possiblyDeniedIds ||
          gradeway.playerPermissions.hasEffectivePermission(it, permission)
      }

    val holderIds = directIds + inheritingIds
    if (holderIds.isEmpty()) {
      return emptyList()
    }

    return PlayersTable.select(PlayersTable.id, PlayersTable.name)
      .where { PlayersTable.id inList holderIds }
      .map { row ->
        val id = row[PlayersTable.id].value
        PermissionHolder(id = id, name = row[PlayersTable.name], direct = id in directIds)
      }
      .sortedBy { it.name.lowercase() }
  }

  private fun findRoleIds(): List<UUID> =
    RolesTable.select(RolesTable.id).map { it[RolesTable.id].value }

  private fun findDenyingRoleIds(permission: String): List<UUID> =
    findRoleIds().filter { roleId ->
      gradeway.caches.roleEffectivePermissions.get(roleId).levels.any {
        it.getState(permission) == PermissionState.DENIED
      }
    }

  private fun findPlayersWithEntry(permissionIds: List<UUID>, enabled: Boolean): Set<UUID> =
    PlayerPermissionsTable.select(PlayerPermissionsTable.playerId)
      .where {
        (PlayerPermissionsTable.permissionId inList permissionIds) and
          (PlayerPermissionsTable.isEnabled eq enabled) and
          (PlayerPermissionsTable.untilAt.isNull() or
            (PlayerPermissionsTable.untilAt greater gradeway.now()))
      }
      .map { it[PlayerPermissionsTable.playerId].value }
      .toSet()

  private fun findPlayersWithTemplate(permissionIds: List<UUID>): Set<UUID> {
    val templateIds =
      PermissionTemplatePermissionsTable.select(PermissionTemplatePermissionsTable.templateId)
        .where { PermissionTemplatePermissionsTable.permissionId inList permissionIds }
        .map { it[PermissionTemplatePermissionsTable.templateId].value }
        .distinct()
    if (templateIds.isEmpty()) {
      return emptySet()
    }
    return PlayerPermissionTemplatesTable.select(PlayerPermissionTemplatesTable.playerId)
      .where { PlayerPermissionTemplatesTable.permissionTemplateId inList templateIds }
      .map { it[PlayerPermissionTemplatesTable.playerId].value }
      .toSet()
  }

  private fun findPlayersWithActiveRole(roleIds: List<UUID>): Set<UUID> {
    if (roleIds.isEmpty()) {
      return emptySet()
    }
    val now = gradeway.now()
    return PlayerRolesTable.select(PlayerRolesTable.playerId)
      .where {
        (PlayerRolesTable.roleId inList roleIds) and
          PlayerRolesTable.pausedAt.isNull() and
          (PlayerRolesTable.untilAt.isNull() or (PlayerRolesTable.untilAt greater now))
      }
      .map { it[PlayerRolesTable.playerId].value }
      .toSet()
  }

  private fun <TEntity> holdsDirectly(entity: TEntity, permission: String): Boolean
    where
      TEntity : PermissionReference<out SharedPermissionEntity>,
      TEntity : PermissionTemplateReference<out SharedPermissionTemplateEntity> {
    val ownMatch =
      entity.permissions.loaded().any {
        it.isEnabled && it.permission.validatePermission(permission)
      }
    return ownMatch ||
      entity.permissionTemplates.loaded().any { link ->
        link.permissionTemplate.permissions.loaded().any {
          it.permission.validatePermission(permission)
        }
      }
  }
}
