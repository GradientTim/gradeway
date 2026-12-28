/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.database.models.role.RoleParentRow
import dev.gradienttim.gradeway.database.models.role.RoleParentsTable
import dev.gradienttim.gradeway.database.models.role.RoleRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.role.*
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.role.*
import dev.gradienttim.gradeway.extensions.eqUuidStr
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.extensions.isNameValid
import dev.gradienttim.gradeway.internal.RoleCopier
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.query.roleQuery
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.PermissionEntries
import dev.gradienttim.gradeway.spec.RoleCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import java.util.*
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

@Suppress("LargeClass", "TooManyFunctions")
class CommonRoleService(
  val gradeway: CommonGradeway<*>,
) : RoleService {
  init {
    gradeway.messaging.subscribe { payload -> invalidateWeightFor(payload) }
  }

  override fun query(): Query<RoleEntity> = gradeway.roleQuery()

  override fun create(
    actor: Actor,
    name: String,
    builder: RoleCreateSpec.() -> Unit,
  ): GradewayResult<CommonRoleEntity, RoleService.CreateRoleError> =
    gradeway.audited<_, RoleService.CreateRoleError>(
      actor = actor,
      onException = { throwable ->
        if (throwable.isIntegrityConstraintViolation()) {
          RoleService.CreateRoleError.EntityAlreadyExists
        } else {
          RoleService.CreateRoleError.Unexpected(throwable)
        }
      },
    ) { audit ->
      val spec = RoleCreateSpec(name).apply(builder)
      fireCancellable(gradeway, RoleCreateEvent(actor, spec), RoleService.CreateRoleError.Cancelled)
      if (!spec.name.isNameValid(TableConstants.ROLES_TABLE_MAX_NAME_LENGTH)) {
        fail(RoleService.CreateRoleError.InvalidName)
      }
      transaction(gradeway.database) {
        RoleRow.new {
            this.name = spec.name
            this.weight = spec.weight
            this.isDefault = spec.isDefault
          }
          .toApi(gradeway)
          .also {
            audit.created(it)
            audit.emit(RoleCreatedEvent(actor, it.id, it.name, it.weight, it.isDefault))
          }
      }
    }

  override fun clone(
    actor: Actor,
    source: RoleEntity,
    name: String,
  ): GradewayResult<CommonRoleEntity, RoleService.CloneRoleError> {
    var isRoleInserted = false
    return gradeway.audited<_, RoleService.CloneRoleError>(
      actor = actor,
      onException = { throwable ->
        if (!isRoleInserted && throwable.isIntegrityConstraintViolation()) {
          RoleService.CloneRoleError.EntityAlreadyExists
        } else {
          RoleService.CloneRoleError.Unexpected(throwable)
        }
      },
    ) { audit ->
      val current = findById(source.id) ?: fail(RoleService.CloneRoleError.EntityNotFound)
      val spec = RoleCreateSpec(name).apply { weight = current.weight }
      fireCancellable(gradeway, RoleCreateEvent(actor, spec), RoleService.CloneRoleError.Cancelled)
      if (!spec.name.isNameValid(TableConstants.ROLES_TABLE_MAX_NAME_LENGTH)) {
        fail(RoleService.CloneRoleError.InvalidName)
      }
      transaction(gradeway.database) {
        // Another attempt would fire the events and record the audit entries again.
        maxAttempts = 1

        val row = RoleRow.new {
          this.name = spec.name
          this.weight = spec.weight
          this.isDefault = spec.isDefault
        }
        row.flush()
        isRoleInserted = true

        row.toApi(gradeway).also { role ->
          audit.created(role)
          audit.emit(RoleCreatedEvent(actor, role.id, role.name, role.weight, role.isDefault))
          RoleCopier(gradeway, actor, audit, current, role).copy(this@audited)
        }
      }
    }
  }

  override fun clone(
    actor: Actor,
    sourceId: UUID,
    name: String,
  ): GradewayResult<CommonRoleEntity, RoleService.CloneRoleError> =
    resulted<_, RoleService.CloneRoleError>(RoleService.CloneRoleError::Unexpected) {
      val source = findById(sourceId) ?: fail(RoleService.CloneRoleError.EntityNotFound)
      clone(actor, source, name).bind()
    }

  override fun clone(
    actor: Actor,
    sourceIdOrName: String,
    name: String,
  ): GradewayResult<CommonRoleEntity, RoleService.CloneRoleError> =
    resulted<_, RoleService.CloneRoleError>(RoleService.CloneRoleError::Unexpected) {
      val source = findByIdOrName(sourceIdOrName) ?: fail(RoleService.CloneRoleError.EntityNotFound)
      clone(actor, source, name).bind()
    }

  override fun diff(firstId: UUID, secondId: UUID): RoleService.RoleDiff? {
    val first = findById(firstId) ?: return null
    val second = findById(secondId) ?: return null
    return diff(first, second)
  }

  override fun diff(first: RoleEntity, second: RoleEntity): RoleService.RoleDiff =
    transaction(gradeway.database) {
      val permissions = gradeway.permissions.diffRolePermissions(first, second)
      RoleService.RoleDiff(
        first = diffSide(first, second, permissions.onlyInFirst),
        second = diffSide(second, first, permissions.onlyInSecond),
      )
    }

  private fun diffSide(role: RoleEntity, other: RoleEntity, permissions: PermissionEntries) =
    RoleService.RoleDiffSide(
      weight = getEffectiveWeight(role),
      permissions = permissions,
      attributes = attributesMissingIn(role, other),
      parents = (parentsOf(role) - parentsOf(other)).sortedBy { it.name },
      groups = (groupsOf(role) - groupsOf(other)).sortedBy { it.name },
      templates = (templatesOf(role) - templatesOf(other)).sortedBy { it.name },
    )

  private fun attributesMissingIn(role: RoleEntity, other: RoleEntity): List<RoleAttributeEntity> {
    val otherAttributes = gradeway.caches.roleEffectiveAttributes.get(other.id)
    return gradeway.caches.roleEffectiveAttributes
      .get(role.id)
      .values
      .filter { attribute ->
        val otherAttribute = otherAttributes[attribute.key]
        attribute.type != otherAttribute?.type || attribute.value != otherAttribute.value
      }
      .sortedBy { it.key.asString() }
  }

  private fun parentsOf(role: RoleEntity) = role.parents.loaded().map { it.parent }.toSet()

  private fun groupsOf(role: RoleEntity) = role.groups.loaded().map { it.group }.toSet()

  private fun templatesOf(role: RoleEntity) =
    role.permissionTemplates.loaded().map { it.permissionTemplate }.toSet()

  override fun delete(
    actor: Actor,
    id: UUID,
  ): GradewayResult<Unit, RoleService.DeleteRoleError> =
    gradeway.audited<_, RoleService.DeleteRoleError>(
      actor,
      RoleService.DeleteRoleError::Unexpected,
    ) { audit ->
      val entity = findById(id) ?: fail(RoleService.DeleteRoleError.EntityNotFound)
      fireCancellable(
        gradeway,
        RoleDeleteEvent(actor, entity),
        RoleService.DeleteRoleError.Cancelled,
      )
      transaction(gradeway.database) {
        audit.deleted(entity)
        audit.emit(RoleDeletedEvent(actor, entity.id, entity.name))
        // Not left to ON DELETE actions: SQL Server rejects them here (multiple cascade paths to
        // player_roles, and two cascading self-references from role_parents).
        PlayersTable.update({ PlayersTable.primaryRoleId eq entity.id }) {
          it[primaryRoleId] = null
        }
        RoleParentsTable.deleteWhere { parentId eq entity.id }
        entity.row.delete()
      }
    }

  override fun setName(
    actor: Actor,
    id: UUID,
    name: String,
  ): GradewayResult<Boolean, RoleService.SetNameError> =
    resulted<_, RoleService.SetNameError>(RoleService.SetNameError::Unexpected) {
      val entity = findById(id) ?: fail(RoleService.SetNameError.EntityNotFound)
      setName(actor, entity, name).bind()
    }

  override fun setName(
    actor: Actor,
    entity: RoleEntity,
    name: String,
  ): GradewayResult<Boolean, RoleService.SetNameError> =
    gradeway.audited<_, RoleService.SetNameError>(
      actor = actor,
      onException = { throwable ->
        if (throwable.isIntegrityConstraintViolation()) {
          RoleService.SetNameError.NameAlreadyExists
        } else {
          RoleService.SetNameError.Unexpected(throwable)
        }
      },
    ) { audit ->
      if (!name.isNameValid(TableConstants.ROLES_TABLE_MAX_NAME_LENGTH)) {
        fail(RoleService.SetNameError.InvalidName)
      }
      if (entity.name == name) {
        fail(RoleService.SetNameError.NameAlreadySet)
      }
      if (entity !is CommonRoleEntity) {
        val throwable = Throwable("Entity is not a type of CommonRoleEntity")
        fail(RoleService.SetNameError.Unexpected(throwable))
      }
      fireCancellable(
        gradeway,
        RoleRenameEvent(actor, entity, name),
        RoleService.SetNameError.Cancelled,
      )
      transaction(gradeway.database) {
        val before = entity.snapshot()
        audit.emit(RoleRenamedEvent(actor, entity.id, entity.name, name))
        entity.row.name = name
        val flushed = entity.row.flush()
        audit.updated(entity, before)
        flushed
      }
    }

  override fun setName(
    actor: Actor,
    idOrName: String,
    name: String,
  ): GradewayResult<Boolean, RoleService.SetNameError> =
    resulted<_, RoleService.SetNameError>(RoleService.SetNameError::Unexpected) {
      val entity = findByIdOrName(idOrName) ?: fail(RoleService.SetNameError.EntityNotFound)
      setName(actor, entity, name).bind()
    }

  override fun setWeight(
    actor: Actor,
    id: UUID,
    weight: Int,
  ): GradewayResult<Boolean, RoleService.SetWeightError> =
    resulted<_, RoleService.SetWeightError>(RoleService.SetWeightError::Unexpected) {
      val entity = findById(id) ?: fail(RoleService.SetWeightError.EntityNotFound)
      setWeight(actor, entity, weight).bind()
    }

  override fun setWeight(
    actor: Actor,
    entity: RoleEntity,
    weight: Int,
  ): GradewayResult<Boolean, RoleService.SetWeightError> =
    gradeway.audited<_, RoleService.SetWeightError>(
      actor,
      RoleService.SetWeightError::Unexpected,
    ) { audit ->
      if (entity !is CommonRoleEntity) {
        val throwable = Throwable("Entity is not a type of CommonRoleEntity")
        fail(RoleService.SetWeightError.Unexpected(throwable))
      }
      fireCancellable(
        gradeway,
        RoleWeightChangeEvent(actor, entity, weight),
        RoleService.SetWeightError.Cancelled,
      )
      transaction(gradeway.database) {
        val before = entity.snapshot()
        audit.emit(RoleWeightChangedEvent(actor, entity.id, entity.weight, weight))
        entity.row.weight = weight
        val flushed = entity.row.flush()
        audit.updated(entity, before)
        flushed
      }
    }

  override fun setWeight(
    actor: Actor,
    idOrName: String,
    weight: Int,
  ): GradewayResult<Boolean, RoleService.SetWeightError> =
    resulted<_, RoleService.SetWeightError>(RoleService.SetWeightError::Unexpected) {
      val entity = findByIdOrName(idOrName) ?: fail(RoleService.SetWeightError.EntityNotFound)
      setWeight(actor, entity, weight).bind()
    }

  override fun getEffectiveWeight(id: UUID): Int {
    return gradeway.caches.roleEffectiveWeights.get(id)
  }

  override fun getEffectiveWeight(entity: RoleEntity): Int {
    return getEffectiveWeight(entity.id)
  }

  override fun getEffectiveWeight(idOrName: String): Int {
    val entity = findByIdOrName(idOrName) ?: return -1
    return getEffectiveWeight(entity)
  }

  private fun invalidateWeightFor(payload: MessagingPayload) {
    when (payload) {
      is RoleChangedPayload -> invalidateRoleWeight(payload.roleId)
      is GroupRoleChangedPayload -> invalidateRoleWeight(payload.roleId)
      is GroupChangedPayload,
      is CacheFlushPayload -> {
        gradeway.caches.roles.invalidateAll()
        gradeway.caches.roleEffectiveWeights.invalidateAll()
      }

      else -> {}
    }
  }

  /**
   * Invalidates both the effective-weight cache and the underlying raw role-entity cache that feeds
   * it: [dev.gradienttim.gradeway.platform.CommonCaches.resolveEffectiveRoleWeight] reads the
   * role's own `weight` field off the cached [RoleEntity], so leaving that entity cached would let
   * a weight change keep resolving to its stale pre-change value until the entity cache's own TTL
   * separately expires.
   */
  private fun invalidateRoleWeight(rawRoleId: String) {
    val roleId = runCatching { UUID.fromString(rawRoleId) }.getOrNull() ?: return
    gradeway.caches.roles.invalidate(roleId)
    gradeway.caches.roleEffectiveWeights.invalidate(roleId)
  }

  override fun findById(id: UUID): CommonRoleEntity? {
    return transaction {
      RoleRow.findById(id)?.toApi(gradeway)
    }
  }

  override fun findByName(name: String): CommonRoleEntity? {
    if (!name.isNameValid(TableConstants.ROLES_TABLE_MAX_NAME_LENGTH)) {
      return null
    }
    return transaction(gradeway.database) {
      RoleRow.find { RolesTable.name eq name }.limit(1).firstOrNull()?.toApi(gradeway)
    }
  }

  override fun findByIdOrName(value: String): CommonRoleEntity? {
    if (
      value.length <= TableConstants.ROLES_TABLE_MAX_NAME_LENGTH &&
        !value.isNameValid(TableConstants.ROLES_TABLE_MAX_NAME_LENGTH)
    ) {
      return null
    }
    return transaction(gradeway.database) {
      RoleRow.find {
          (RolesTable.id eqUuidStr value) or (RolesTable.name eq value)
        }
        .limit(1)
        .firstOrNull()
        ?.toApi(gradeway)
    }
  }

  override fun existsById(id: UUID): Boolean = findById(id) != null

  override fun existsByName(name: String): Boolean = findByName(name) != null

  override fun existsByIdOrName(value: String): Boolean = findByIdOrName(value) != null

  override fun getDefaultRole(): CommonRoleEntity? {
    return transaction(gradeway.database) {
      RoleRow.find { RolesTable.isDefault eq true }
        .orderBy(RolesTable.weight to SortOrder.DESC, RolesTable.name to SortOrder.ASC)
        .limit(1)
        .firstOrNull()
        ?.toApi(gradeway)
    }
  }

  override fun getDefaultRoles(): List<CommonRoleEntity> {
    return transaction(gradeway.database) {
      RoleRow.find { RolesTable.isDefault eq true }
        .orderBy(RolesTable.weight to SortOrder.DESC, RolesTable.name to SortOrder.ASC)
        .map { it.toApi(gradeway) }
    }
  }

  override fun setDefaultFlag(
    actor: Actor,
    role: RoleEntity,
    isDefault: Boolean,
  ): GradewayResult<Unit, RoleService.SetDefaultFlagError> =
    gradeway.audited<_, RoleService.SetDefaultFlagError>(
      actor = actor,
      onException = RoleService.SetDefaultFlagError::Unexpected,
    ) { audit ->
      transaction(gradeway.database) {
        val current =
          RolesTable.select(RolesTable.isDefault)
            .where { RolesTable.id eq role.id }
            .firstOrNull()
            ?.get(RolesTable.isDefault) ?: fail(RoleService.SetDefaultFlagError.EntityNotFound)
        if (current == isDefault) {
          fail(RoleService.SetDefaultFlagError.FlagAlreadySet)
        }
        fireCancellable(
          gradeway,
          RoleDefaultChangeEvent(actor, role, isDefault, exclusive = false),
          RoleService.SetDefaultFlagError.Cancelled,
        )

        auditDefaultChanges(gradeway, actor, audit, RolesTable.id eq role.id) {
          RolesTable.update({ RolesTable.id eq role.id }) { it[this.isDefault] = isDefault }
        }
      }
    }

  override fun setDefaultFlag(
    actor: Actor,
    idOrName: String,
    isDefault: Boolean,
  ): GradewayResult<Unit, RoleService.SetDefaultFlagError> =
    resulted<_, RoleService.SetDefaultFlagError>(RoleService.SetDefaultFlagError::Unexpected) {
      val entity = findByIdOrName(idOrName) ?: fail(RoleService.SetDefaultFlagError.EntityNotFound)
      setDefaultFlag(actor, entity, isDefault).bind()
    }

  override fun setDefault(
    actor: Actor,
    role: RoleEntity,
  ): GradewayResult<Unit, RoleService.SetDefaultError> =
    gradeway.audited<_, RoleService.SetDefaultError>(
      actor,
      RoleService.SetDefaultError::Unexpected,
    ) { audit ->
      transaction(gradeway.database) {
        val defaultRoleIds =
          RolesTable.select(RolesTable.id)
            .where { RolesTable.isDefault eq true }
            .map { it[RolesTable.id].value }
        if (defaultRoleIds == listOf(role.id)) {
          fail(RoleService.SetDefaultError.AlreadyDefault)
        }
        fireCancellable(
          gradeway,
          RoleDefaultChangeEvent(actor, role, isDefault = true, exclusive = true),
          RoleService.SetDefaultError.Cancelled,
        )

        val affected = (RolesTable.isDefault eq true) or (RolesTable.id eq role.id)
        auditDefaultChanges(gradeway, actor, audit, affected) {
          RolesTable.update({ RolesTable.isDefault eq true }) { it[isDefault] = false }
          val updated = RolesTable.update({ RolesTable.id eq role.id }) { it[isDefault] = true }
          if (updated == 0) {
            fail(RoleService.SetDefaultError.EntityNotFound)
          }
        }
      }
    }

  override fun setDefault(
    actor: Actor,
    idOrName: String,
  ): GradewayResult<Unit, RoleService.SetDefaultError> =
    resulted<_, RoleService.SetDefaultError>(RoleService.SetDefaultError::Unexpected) {
      val entity = findByIdOrName(idOrName) ?: fail(RoleService.SetDefaultError.EntityNotFound)
      setDefault(actor, entity).bind()
    }

  override fun clearDefault(
    actor: Actor,
  ): GradewayResult<Unit, RoleService.ClearDefaultError> =
    gradeway.audited<_, RoleService.ClearDefaultError>(
      actor,
      RoleService.ClearDefaultError::Unexpected,
    ) { audit ->
      transaction(gradeway.database) {
        if (RolesTable.select(RolesTable.id).where { RolesTable.isDefault eq true }.empty()) {
          fail(RoleService.ClearDefaultError.NoDefaultRole)
        }
        fireCancellable(
          gradeway,
          RoleDefaultChangeEvent(actor, null, isDefault = false, exclusive = true),
          RoleService.ClearDefaultError.Cancelled,
        )

        auditDefaultChanges(gradeway, actor, audit, RolesTable.isDefault eq true) {
          val cleared =
            RolesTable.update({ RolesTable.isDefault eq true }) { it[isDefault] = false }
          if (cleared == 0) {
            fail(RoleService.ClearDefaultError.NoDefaultRole)
          }
        }
      }
    }

  /**
   * Returns whether [candidateAncestor] is reachable by walking [role]'s parent chain transitively,
   * i.e., whether [candidateAncestor] is (directly or indirectly) a parent of [role].
   */
  private fun isAncestorOf(
    candidateAncestor: RoleEntity,
    role: RoleEntity,
    visitedRoleIds: MutableSet<UUID> = mutableSetOf(),
  ): Boolean {
    if (!visitedRoleIds.add(role.id)) {
      return false
    }
    return role.parents.loaded().any { roleParentEntity ->
      roleParentEntity.parentId == candidateAncestor.id ||
        isAncestorOf(candidateAncestor, roleParentEntity.parent, visitedRoleIds)
    }
  }

  override fun addParent(
    actor: Actor,
    role: RoleEntity,
    parentId: UUID,
  ): GradewayResult<RoleParentEntity, RoleService.AddParentError> =
    resulted<_, RoleService.AddParentError>(RoleService.AddParentError::Unexpected) {
      val parent = findById(parentId) ?: fail(RoleService.AddParentError.TargetNotFound)
      addParent(actor, role, parent).bind()
    }

  override fun addParent(
    actor: Actor,
    role: RoleEntity,
    parent: RoleEntity,
  ): GradewayResult<RoleParentEntity, RoleService.AddParentError> =
    gradeway
      .audited<_, RoleService.AddParentError>(
        actor = actor,
        onException = { throwable ->
          if (throwable.isIntegrityConstraintViolation()) {
            RoleService.AddParentError.AlreadyParent
          } else {
            RoleService.AddParentError.Unexpected(throwable)
          }
        },
      ) { audit ->
        if (role.id == parent.id) {
          fail(RoleService.AddParentError.SelfReference)
        }

        transaction(gradeway.database) {
          if (isAncestorOf(role, parent)) {
            fail(RoleService.AddParentError.CyclicRelation)
          }
          fireCancellable(
            gradeway,
            RoleParentAddEvent(actor, role, parent),
            RoleService.AddParentError.Cancelled,
          )

          RoleParentRow.new {
              this.parentId = EntityID(parent.id, RolesTable)
              this.childId = EntityID(role.id, RolesTable)
            }
            .toApi(gradeway)
            .also {
              audit.created(it)
              audit.emit(RoleParentAddedEvent(actor, role.id, parent.id))
            }
        }
      }
      .onSuccess {
        gradeway.messaging.publish(
          RoleParentChangedPayload(
            role.id.toString(),
            parent.id.toString(),
            MessagingAction.CREATED,
          ),
        )
      }

  override fun addParent(
    actor: Actor,
    roleIdOrName: String,
    parentId: UUID,
  ): GradewayResult<RoleParentEntity, RoleService.AddParentError> =
    resulted<_, RoleService.AddParentError>(RoleService.AddParentError::Unexpected) {
      val role = findByIdOrName(roleIdOrName) ?: fail(RoleService.AddParentError.EntityNotFound)
      val parent = findById(parentId) ?: fail(RoleService.AddParentError.TargetNotFound)
      addParent(actor, role, parent).bind()
    }

  override fun addParent(
    actor: Actor,
    roleIdOrName: String,
    parent: RoleEntity,
  ): GradewayResult<RoleParentEntity, RoleService.AddParentError> =
    resulted<_, RoleService.AddParentError>(RoleService.AddParentError::Unexpected) {
      val role = findByIdOrName(roleIdOrName) ?: fail(RoleService.AddParentError.EntityNotFound)
      addParent(actor, role, parent).bind()
    }

  override fun addChild(
    actor: Actor,
    parentIdOrName: String,
    childId: UUID,
  ): GradewayResult<RoleParentEntity, RoleService.AddParentError> =
    resulted<_, RoleService.AddParentError>(RoleService.AddParentError::Unexpected) {
      val parent = findByIdOrName(parentIdOrName) ?: fail(RoleService.AddParentError.EntityNotFound)
      val child = findById(childId) ?: fail(RoleService.AddParentError.TargetNotFound)
      addParent(actor, child, parent).bind()
    }

  override fun removeParent(
    actor: Actor,
    role: RoleEntity,
    parentId: UUID,
  ): GradewayResult<Unit, RoleService.RemoveParentError> =
    resulted<_, RoleService.RemoveParentError>(RoleService.RemoveParentError::Unexpected) {
      val parent = findById(parentId) ?: fail(RoleService.RemoveParentError.TargetNotFound)
      removeParent(actor, role, parent).bind()
    }

  override fun removeParent(
    actor: Actor,
    role: RoleEntity,
    parent: RoleEntity,
  ): GradewayResult<Unit, RoleService.RemoveParentError> =
    gradeway
      .audited<_, RoleService.RemoveParentError>(
        actor,
        RoleService.RemoveParentError::Unexpected,
      ) { audit ->
        transaction(gradeway.database) {
          val roleParentEntity = role.parents.loaded().find { it.parentId == parent.id }
          if (roleParentEntity == null) {
            fail(RoleService.RemoveParentError.NotParent)
          }
          if (roleParentEntity !is CommonRoleParentEntity) {
            val throwable = Throwable("Entity is not a type of CommonRoleParentEntity")
            fail(RoleService.RemoveParentError.Unexpected(throwable))
          }
          fireCancellable(
            gradeway,
            RoleParentRemoveEvent(actor, role, parent),
            RoleService.RemoveParentError.Cancelled,
          )
          try {
            audit.deleted(roleParentEntity)
            audit.emit(RoleParentRemovedEvent(actor, role.id, parent.id))
            roleParentEntity.row.delete()
          } catch (throwable: Throwable) {
            fail(RoleService.RemoveParentError.Unexpected(throwable))
          }
        }
      }
      .onSuccess {
        gradeway.messaging.publish(
          RoleParentChangedPayload(
            role.id.toString(),
            parent.id.toString(),
            MessagingAction.DELETED,
          ),
        )
      }

  override fun removeParent(
    actor: Actor,
    roleIdOrName: String,
    parentId: UUID,
  ): GradewayResult<Unit, RoleService.RemoveParentError> =
    resulted<_, RoleService.RemoveParentError>(RoleService.RemoveParentError::Unexpected) {
      val role = findByIdOrName(roleIdOrName) ?: fail(RoleService.RemoveParentError.EntityNotFound)
      val parent = findById(parentId) ?: fail(RoleService.RemoveParentError.TargetNotFound)
      removeParent(actor, role, parent).bind()
    }

  override fun removeParent(
    actor: Actor,
    roleIdOrName: String,
    parent: RoleEntity,
  ): GradewayResult<Unit, RoleService.RemoveParentError> =
    resulted<_, RoleService.RemoveParentError>(RoleService.RemoveParentError::Unexpected) {
      val role = findByIdOrName(roleIdOrName) ?: fail(RoleService.RemoveParentError.EntityNotFound)
      removeParent(actor, role, parent).bind()
    }

  override fun removeChild(
    actor: Actor,
    parentIdOrName: String,
    childId: UUID,
  ): GradewayResult<Unit, RoleService.RemoveParentError> =
    resulted<_, RoleService.RemoveParentError>(RoleService.RemoveParentError::Unexpected) {
      val parent =
        findByIdOrName(parentIdOrName) ?: fail(RoleService.RemoveParentError.EntityNotFound)
      val child = findById(childId) ?: fail(RoleService.RemoveParentError.TargetNotFound)
      removeParent(actor, child, parent).bind()
    }
}

/**
 * Records an update for every role matching [where] whose state [block] changed, and emits a
 * [RoleDefaultChangedEvent] for every role whose default flag flipped.
 *
 * The default flag is changed through DSL updates that bypass the DAO cache, so the matching roles
 * are loaded and snapshotted first, then refreshed from the database after [block] ran.
 */
private inline fun <T> auditDefaultChanges(
  gradeway: CommonGradeway<*>,
  actor: Actor,
  audit: AuditRecorder,
  where: Op<Boolean>,
  block: () -> T,
): T {
  val roles = RoleRow.find(where).map { it.toApi(gradeway) }
  val before = roles.associateWith { it.snapshot() }
  val wasDefault = roles.associateWith { it.isDefault }
  val result = block()
  roles.forEach { role ->
    role.row.refresh()
    audit.updated(role, before.getValue(role))
    if (wasDefault.getValue(role) != role.isDefault) {
      audit.emit(RoleDefaultChangedEvent(actor, role.id, role.isDefault))
    }
  }
  return result
}
