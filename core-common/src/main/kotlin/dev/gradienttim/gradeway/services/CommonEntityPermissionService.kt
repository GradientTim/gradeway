/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.audit.Auditable
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.permission.*
import dev.gradienttim.gradeway.extensions.isPermissionValueValid
import dev.gradienttim.gradeway.internal.expiresAt
import dev.gradienttim.gradeway.internal.isActive
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.PermissionReference
import dev.gradienttim.gradeway.services.shared.SharedPermissionService
import dev.gradienttim.gradeway.services.shared.SharedPermissionService.*
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.resulted
import java.time.Instant
import java.util.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * The permission logic shared by roles, groups and players. Subclasses only say how to find the
 * owner, how to store a new permission row, and which payloads and cache belong to their kind of
 * owner.
 */
@Suppress("TooManyFunctions")
abstract class CommonEntityPermissionService<TEntity, TPermissionEntity>(
  protected val gradeway: CommonGradeway<*>,
) : SharedPermissionService<TEntity, TPermissionEntity>
  where
    TEntity : PermissionReference<TPermissionEntity>,
    TPermissionEntity : SharedPermissionEntity,
    TPermissionEntity : Auditable {
  protected abstract val effectivePermissions: LoadingCache<UUID, EffectivePermissions>

  protected abstract fun findEntity(id: UUID): TEntity?

  protected abstract fun findEntity(idOrName: String): TEntity?

  protected abstract fun idOf(entity: TEntity): UUID

  protected abstract fun createRow(
    entity: TEntity,
    permission: PermissionEntity,
    enabled: Boolean,
    untilAt: Instant?,
  ): TPermissionEntity

  protected open fun updateRow(
    permissionEntity: TPermissionEntity,
    enabled: Boolean,
    untilAt: Instant?,
  ) {
    permissionEntity.isEnabled = enabled
  }

  /** Called before permissions of [entity] change, so an expired one doesn't count as existing. */
  protected open fun removeExpired(actor: Actor, entity: TEntity) = Unit

  protected abstract fun changedPayload(entity: TEntity, permission: String): MessagingPayload

  /**
   * A single payload for a whole clear instead of one [changedPayload] per removed permission,
   * since receivers treat any payload as an invalidation signal and re-read the current state.
   */
  protected abstract fun clearedPayload(entity: TEntity): MessagingPayload

  override fun setPermission(
    actor: Actor,
    id: UUID,
    permission: String,
    enabled: Boolean,
  ): GradewayResult<Unit, SetPermissionError> =
    resulted<_, SetPermissionError>(SetPermissionError::Unexpected) {
      val entity = findEntity(id) ?: fail(SetPermissionError.EntityNotFound)
      setPermission(actor, entity, permission, enabled).bind()
    }

  override fun setPermission(
    actor: Actor,
    idOrName: String,
    permission: String,
    enabled: Boolean,
  ): GradewayResult<Unit, SetPermissionError> =
    resulted<_, SetPermissionError>(SetPermissionError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(SetPermissionError.EntityNotFound)
      setPermission(actor, entity, permission, enabled).bind()
    }

  override fun setPermission(
    actor: Actor,
    entity: TEntity,
    permission: String,
    enabled: Boolean,
  ): GradewayResult<Unit, SetPermissionError> =
    assignPermission(actor, entity, permission, enabled, null)

  protected fun assignPermission(
    actor: Actor,
    entity: TEntity,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError> =
    gradeway.audited<_, SetPermissionError>(
      actor = actor,
      onException = SetPermissionError::Unexpected,
    ) { audit ->
      if (!permission.isPermissionValueValid()) {
        fail(SetPermissionError.InvalidValue)
      }
      if (untilAt != null && untilAt <= gradeway.now()) {
        fail(SetPermissionError.UntilInPast)
      }
      removeExpired(actor, entity)

      val assignEvent =
        PermissionsAssignEvent(
          actor,
          eventSubjectOf(entity),
          mapOf(permission to enabled),
          untilAt,
        )
      val assignedEvent =
        PermissionsAssignedEvent(actor, assignEvent.subject, assignEvent.permissions, untilAt)
      transaction(gradeway.database) {
        val existingPermission =
          entity.permissions.loaded().find { it.permission.value == permission }
        if (existingPermission != null) {
          if (existingPermission !is CommonEntity<*>) {
            val throwable = Throwable("Entity is not a database Entity")
            fail(SetPermissionError.Unexpected(throwable))
          }

          if (existingPermission.isEnabled == enabled && existingPermission.expiresAt == untilAt) {
            fail(
              if (enabled) SetPermissionError.PermissionAlreadyEnabled
              else SetPermissionError.PermissionAlreadyDisabled,
            )
          }
          fireCancellable(gradeway, assignEvent, SetPermissionError.Cancelled)

          try {
            val before = existingPermission.snapshot()
            updateRow(existingPermission, enabled, untilAt)
            existingPermission.row.flush()
            audit.updated(existingPermission, before)
            audit.emit(assignedEvent)

            gradeway.messaging.publish(changedPayload(entity, permission))
          } catch (throwable: Throwable) {
            fail(SetPermissionError.Unexpected(throwable))
          }
          return@transaction
        }

        fireCancellable(gradeway, assignEvent, SetPermissionError.Cancelled)
        try {
          val permissionEntity = findOrCreatePermission(actor, audit, permission)
          audit.created(createRow(entity, permissionEntity, enabled, untilAt))
          audit.emit(assignedEvent)

          gradeway.messaging.publish(changedPayload(entity, permission))
        } catch (throwable: Throwable) {
          fail(SetPermissionError.Unexpected(throwable))
        }
      }
    }

  override fun setPermissions(
    actor: Actor,
    id: UUID,
    permissions: Map<String, Boolean>,
  ): GradewayResult<Unit, BulkSetPermissionError> =
    resulted<_, BulkSetPermissionError>(BulkSetPermissionError::Unexpected) {
      val entity = findEntity(id) ?: fail(BulkSetPermissionError.EntityNotFound)
      setPermissions(actor, entity, permissions).bind()
    }

  override fun setPermissions(
    actor: Actor,
    idOrName: String,
    permissions: Map<String, Boolean>,
  ): GradewayResult<Unit, BulkSetPermissionError> =
    resulted<_, BulkSetPermissionError>(BulkSetPermissionError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(BulkSetPermissionError.EntityNotFound)
      setPermissions(actor, entity, permissions).bind()
    }

  override fun setPermissions(
    actor: Actor,
    entity: TEntity,
    permissions: Map<String, Boolean>,
  ): GradewayResult<Unit, BulkSetPermissionError> =
    gradeway.audited<_, BulkSetPermissionError>(
      actor = actor,
      onException = BulkSetPermissionError::Unexpected,
    ) { audit ->
      if (!permissions.keys.all { it.isPermissionValueValid() }) {
        fail(BulkSetPermissionError.InvalidValue)
      }
      removeExpired(actor, entity)

      val subject = eventSubjectOf(entity)
      fireCancellable(
        gradeway,
        PermissionsAssignEvent(actor, subject, permissions),
        BulkSetPermissionError.Cancelled,
      )
      val createdPermissions =
        try {
          transaction(gradeway.database) {
            val existingPermissions = entity.permissions.loaded()
            val created = mutableListOf<String>()
            for ((permissionValue, enabled) in permissions) {
              if (existingPermissions.any { it.permission.value == permissionValue }) continue
              val permissionEntity = findOrCreatePermission(actor, audit, permissionValue)
              audit.created(createRow(entity, permissionEntity, enabled, null))
              created += permissionValue
            }
            created
          }
        } catch (throwable: Throwable) {
          fail(BulkSetPermissionError.Unexpected(throwable))
        }

      if (createdPermissions.isNotEmpty()) {
        audit.emit(
          PermissionsAssignedEvent(
            actor,
            subject,
            createdPermissions.associateWith(permissions::getValue),
          ),
        )
      }
      createdPermissions.forEach { gradeway.messaging.publish(changedPayload(entity, it)) }
    }

  override fun unsetPermission(
    actor: Actor,
    id: UUID,
    permission: String,
  ): GradewayResult<Unit, UnsetPermissionError> =
    resulted<_, UnsetPermissionError>(UnsetPermissionError::Unexpected) {
      val entity = findEntity(id) ?: fail(UnsetPermissionError.EntityNotFound)
      unsetPermission(actor, entity, permission).bind()
    }

  override fun unsetPermission(
    actor: Actor,
    idOrName: String,
    permission: String,
  ): GradewayResult<Unit, UnsetPermissionError> =
    resulted<_, UnsetPermissionError>(UnsetPermissionError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(UnsetPermissionError.EntityNotFound)
      unsetPermission(actor, entity, permission).bind()
    }

  override fun unsetPermission(
    actor: Actor,
    entity: TEntity,
    permission: String,
  ): GradewayResult<Unit, UnsetPermissionError> =
    gradeway.audited<_, UnsetPermissionError>(
      actor = actor,
      onException = UnsetPermissionError::Unexpected,
    ) { audit ->
      removeExpired(actor, entity)

      transaction(gradeway.database) {
        val entityPermission =
          entity.permissions.loaded().firstOrNull { it.permission.value == permission }
        if (entityPermission == null) {
          fail(UnsetPermissionError.PermissionNotFound)
        }
        if (entityPermission !is CommonEntity<*>) {
          val throwable = Throwable("Entity is not a database Entity")
          fail(UnsetPermissionError.Unexpected(throwable))
        }
        val subject = eventSubjectOf(entity)
        fireCancellable(
          gradeway,
          PermissionsUnassignEvent(actor, subject, listOf(permission)),
          UnsetPermissionError.Cancelled,
        )
        try {
          audit.deleted(entityPermission)
          audit.emit(PermissionsUnassignedEvent(actor, subject, listOf(permission)))
          entityPermission.row.delete()

          gradeway.messaging.publish(changedPayload(entity, permission))
        } catch (throwable: Throwable) {
          fail(UnsetPermissionError.Unexpected(throwable))
        }
      }
    }

  override fun unsetPermissions(
    actor: Actor,
    id: UUID,
    permissions: Collection<String>,
  ): GradewayResult<Unit, BulkUnsetPermissionError> =
    resulted<_, BulkUnsetPermissionError>(BulkUnsetPermissionError::Unexpected) {
      val entity = findEntity(id) ?: fail(BulkUnsetPermissionError.EntityNotFound)
      unsetPermissions(actor, entity, permissions).bind()
    }

  override fun unsetPermissions(
    actor: Actor,
    idOrName: String,
    permissions: Collection<String>,
  ): GradewayResult<Unit, BulkUnsetPermissionError> =
    resulted<_, BulkUnsetPermissionError>(BulkUnsetPermissionError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(BulkUnsetPermissionError.EntityNotFound)
      unsetPermissions(actor, entity, permissions).bind()
    }

  override fun unsetPermissions(
    actor: Actor,
    entity: TEntity,
    permissions: Collection<String>,
  ): GradewayResult<Unit, BulkUnsetPermissionError> =
    gradeway.audited<_, BulkUnsetPermissionError>(
      actor = actor,
      onException = BulkUnsetPermissionError::Unexpected,
    ) { audit ->
      removeExpired(actor, entity)

      val subject = eventSubjectOf(entity)
      fireCancellable(
        gradeway,
        PermissionsUnassignEvent(actor, subject, permissions.toList()),
        BulkUnsetPermissionError.Cancelled,
      )
      val deletedPermissions =
        try {
          transaction(gradeway.database) {
            val entityPermissions =
              entity.permissions.loaded().filter { it.permission.value in permissions }
            entityPermissions.forEach { entityPermissionEntity ->
              if (entityPermissionEntity is CommonEntity<*>) {
                audit.deleted(entityPermissionEntity)
                entityPermissionEntity.row.delete()
              }
            }
            entityPermissions.map { it.permission.value }
          }
        } catch (throwable: Throwable) {
          fail(BulkUnsetPermissionError.Unexpected(throwable))
        }

      if (deletedPermissions.isNotEmpty()) {
        audit.emit(PermissionsUnassignedEvent(actor, subject, deletedPermissions))
      }
      deletedPermissions.forEach { gradeway.messaging.publish(changedPayload(entity, it)) }
    }

  override fun clearPermissions(
    actor: Actor,
    id: UUID,
  ): GradewayResult<Unit, ClearPermissionsError> =
    resulted<_, ClearPermissionsError>(ClearPermissionsError::Unexpected) {
      val entity = findEntity(id) ?: fail(ClearPermissionsError.EntityNotFound)
      clearPermissions(actor, entity).bind()
    }

  override fun clearPermissions(
    actor: Actor,
    idOrName: String,
  ): GradewayResult<Unit, ClearPermissionsError> =
    resulted<_, ClearPermissionsError>(ClearPermissionsError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(ClearPermissionsError.EntityNotFound)
      clearPermissions(actor, entity).bind()
    }

  override fun clearPermissions(
    actor: Actor,
    entity: TEntity,
  ): GradewayResult<Unit, ClearPermissionsError> =
    gradeway.audited<_, ClearPermissionsError>(
      actor = actor,
      onException = ClearPermissionsError::Unexpected,
    ) { audit ->
      removeExpired(actor, entity)

      val subject = eventSubjectOf(entity)
      fireCancellable(
        gradeway,
        PermissionsClearEvent(actor, subject),
        ClearPermissionsError.Cancelled,
      )
      transaction(gradeway.database) {
        try {
          audit.emit(
            PermissionsClearedEvent(
              actor,
              subject,
              entity.permissions.loaded().map { it.permission.value },
            ),
          )
          entity.permissions.loaded().forEach { entityPermissionEntity ->
            if (entityPermissionEntity is CommonEntity<*>) {
              audit.deleted(entityPermissionEntity)
              entityPermissionEntity.row.delete()
            }
          }

          gradeway.messaging.publish(clearedPayload(entity))
        } catch (throwable: Throwable) {
          fail(ClearPermissionsError.Unexpected(throwable))
        }
      }
    }

  override fun hasPermission(id: UUID, permission: String): Boolean {
    val entity = findEntity(id) ?: return false
    return hasPermission(entity, permission)
  }

  override fun hasPermission(entity: TEntity, permission: String): Boolean =
    transaction(gradeway.database) { ownPermissions(entity).allows(permission) }

  override fun hasPermission(idOrName: String, permission: String): Boolean {
    val entity = findEntity(idOrName) ?: return false
    return hasPermission(entity, permission)
  }

  override fun hasAnyPermissions(id: UUID, permissions: Collection<String>): Boolean {
    val entity = findEntity(id) ?: return false
    return hasAnyPermissions(entity, permissions)
  }

  override fun hasAnyPermissions(entity: TEntity, permissions: Collection<String>): Boolean {
    return transaction(gradeway.database) {
      val ownPermissions = ownPermissions(entity)
      permissions.any { ownPermissions.allows(it) }
    }
  }

  override fun hasAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean {
    val entity = findEntity(idOrName) ?: return false
    return hasAnyPermissions(entity, permissions)
  }

  override fun hasAllPermissions(id: UUID, permissions: Collection<String>): Boolean {
    val entity = findEntity(id) ?: return false
    return hasAllPermissions(entity, permissions)
  }

  override fun hasAllPermissions(entity: TEntity, permissions: Collection<String>): Boolean {
    return transaction(gradeway.database) {
      val ownPermissions = ownPermissions(entity)
      permissions.all { ownPermissions.allows(it) }
    }
  }

  override fun hasAllPermissions(idOrName: String, permissions: Collection<String>): Boolean {
    val entity = findEntity(idOrName) ?: return false
    return hasAllPermissions(entity, permissions)
  }

  override fun getPermissions(id: UUID): Set<TPermissionEntity> {
    val entity = findEntity(id) ?: return emptySet()
    return getPermissions(entity)
  }

  override fun getPermissions(entity: TEntity): Set<TPermissionEntity> {
    return transaction(gradeway.database) { entity.permissions.loaded().toSet() }
  }

  override fun getPermissions(idOrName: String): Set<TPermissionEntity> {
    val entity = findEntity(idOrName) ?: return emptySet()
    return getPermissions(entity)
  }

  override fun getEffectivePermissions(id: UUID): Set<PermissionEntity> =
    effectivePermissions.get(id).allowed

  override fun getEffectivePermissions(entity: TEntity): Set<PermissionEntity> =
    getEffectivePermissions(idOf(entity))

  override fun getEffectivePermissions(idOrName: String): Set<PermissionEntity> {
    val entity = findEntity(idOrName) ?: return emptySet()
    return getEffectivePermissions(entity)
  }

  override fun hasEffectivePermission(id: UUID, permission: String): Boolean =
    getEffectivePermissionState(id, permission) == PermissionState.ALLOWED

  override fun hasEffectivePermission(entity: TEntity, permission: String): Boolean =
    hasEffectivePermission(idOf(entity), permission)

  override fun hasEffectivePermission(idOrName: String, permission: String): Boolean {
    val entity = findEntity(idOrName) ?: return false
    return hasEffectivePermission(entity, permission)
  }

  override fun getEffectivePermissionState(id: UUID, permission: String): PermissionState =
    effectivePermissions.get(id).getState(permission)

  override fun getEffectivePermissionState(entity: TEntity, permission: String): PermissionState =
    getEffectivePermissionState(idOf(entity), permission)

  override fun getEffectivePermissionState(idOrName: String, permission: String): PermissionState {
    val entity = findEntity(idOrName) ?: return PermissionState.NOT_SET
    return getEffectivePermissionState(entity, permission)
  }

  private fun ownPermissions(entity: TEntity): EffectivePermissions.Level {
    val now = gradeway.now()
    val (allowed, denied) =
      entity.permissions.loaded().filter { it.isActive(now) }.partition { it.isEnabled }
    return EffectivePermissions.Level(
      allowed = allowed.map { it.permission }.toSet(),
      denied = denied.map { it.permission }.toSet(),
    )
  }

  private fun EffectivePermissions.Level.allows(permission: String): Boolean =
    getState(permission) == PermissionState.ALLOWED

  private fun findOrCreatePermission(
    actor: Actor,
    audit: AuditRecorder,
    permission: String,
  ): PermissionEntity {
    return gradeway.permissions.findPermissionByValue(permission)
      ?: PermissionRow.new {
          this.value = permission
          this.type = PermissionEntity.Type.EQUALS
        }
        .toApi(gradeway)
        .also {
          audit.created(it)
          audit.emit(PermissionNodeCreatedEvent(actor, it.id, it.value, it.type))
        }
  }
}
