/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.group.DatabaseGroupEntity
import dev.gradienttim.gradeway.database.models.group.GroupsTable
import dev.gradienttim.gradeway.database.models.role.DatabaseRoleGroupEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RoleGroupEntity
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.group.*
import dev.gradienttim.gradeway.extensions.eqUuidStr
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.extensions.isNameValid
import dev.gradienttim.gradeway.extensions.isUuid
import dev.gradienttim.gradeway.messaging.payloads.GroupRoleChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.services.GroupService.*
import dev.gradienttim.gradeway.spec.GroupCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import org.jetbrains.exposed.v1.jdbc.emptySized
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*

class CommonGroupService(
    val gradeway: CommonGradeway<*>
) : GroupService {
    override fun create(
        actor: Actor,
        name: String,
        builder: GroupCreateSpec.() -> Unit,
    ): GradewayResult<GroupEntity, CreateGroupError> =
        gradeway.audited<_, CreateGroupError>(actor, CreateGroupError::Unexpected) { audit ->
            val spec = GroupCreateSpec(name).apply(builder)
            fireCancellable(gradeway, GroupCreateEvent(actor, spec), CreateGroupError.Cancelled)
            if (!spec.name.isNameValid(TableConstants.GROUPS_TABLE_MAX_NAME_LENGTH)) {
                fail(CreateGroupError.InvalidName)
            }

            transaction(gradeway.database) {
                try {
                    DatabaseGroupEntity.new {
                        this.name = spec.name
                        this.defaultWeight = spec.defaultWeight
                    }.also {
                        audit.created(it)
                        audit.emit(GroupCreatedEvent(actor, it.id.value, it.name, it.defaultWeight))
                    }
                } catch (throwable: Throwable) {
                    fail(CreateGroupError.Unexpected(throwable))
                }
            }
        }

    override fun delete(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, DeleteGroupError> = resulted<_, DeleteGroupError>(DeleteGroupError::Unexpected) {
        val entity = findById(id) ?: fail(DeleteGroupError.EntityNotFound)
        delete(actor, entity).bind()
    }

    override fun delete(
        actor: Actor,
        entity: GroupEntity,
    ): GradewayResult<Unit, DeleteGroupError> =
        gradeway.audited<_, DeleteGroupError>(actor, DeleteGroupError::Unexpected) { audit ->
            if (entity !is DatabaseGroupEntity) {
                val throwable = Throwable("Entity is not a type of DatabaseGroupEntity")
                fail(DeleteGroupError.Unexpected(throwable))
            }
            fireCancellable(gradeway, GroupDeleteEvent(actor, entity), DeleteGroupError.Cancelled)

            transaction(gradeway.database) {
                audit.deleted(entity)
                audit.emit(GroupDeletedEvent(actor, entity.id.value, entity.name))
                entity.delete()
            }
        }

    override fun delete(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, DeleteGroupError> = resulted<_, DeleteGroupError>(DeleteGroupError::Unexpected) {
        val entity = findByIdOrName(idOrName) ?: fail(DeleteGroupError.EntityNotFound)
        delete(actor, entity).bind()
    }

    override fun setName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Unit, SetNameError> = resulted<_, SetNameError>(SetNameError::Unexpected) {
        val entity = findById(id) ?: fail(SetNameError.EntityNotFound)
        setName(actor, entity, name).bind()
    }

    override fun setName(
        actor: Actor,
        entity: GroupEntity,
        name: String,
    ): GradewayResult<Unit, SetNameError> =
        gradeway.audited<_, SetNameError>(actor, SetNameError::Unexpected) { audit ->
            if (!name.isNameValid(TableConstants.GROUPS_TABLE_MAX_NAME_LENGTH)) {
                fail(SetNameError.InvalidName)
            }

            if (entity.name == name) {
                fail(SetNameError.NameAlreadySet)
            }

            if (entity !is DatabaseGroupEntity) {
                val throwable = Throwable("Entity is not a type of DatabaseGroupEntity")
                fail(SetNameError.Unexpected(throwable))
            }
            fireCancellable(gradeway, GroupRenameEvent(actor, entity, name), SetNameError.Cancelled)

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(GroupRenamedEvent(actor, entity.id.value, entity.name, name))
                entity.name = name
                entity.flush()
                audit.updated(entity, before)
            }
        }

    override fun setName(
        actor: Actor,
        idOrName: String,
        name: String,
    ): GradewayResult<Unit, SetNameError> = resulted<_, SetNameError>(SetNameError::Unexpected) {
        val entity = findByIdOrName(idOrName) ?: fail(SetNameError.EntityNotFound)
        setName(actor, entity, name).bind()
    }

    override fun setDefaultWeight(
        actor: Actor,
        id: UUID,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError> =
        resulted<_, SetDefaultWeightError>(SetDefaultWeightError::Unexpected) {
            val entity = findById(id) ?: fail(SetDefaultWeightError.EntityNotFound)
            setDefaultWeight(actor, entity, defaultWeight).bind()
        }

    override fun setDefaultWeight(
        actor: Actor,
        entity: GroupEntity,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError> =
        gradeway.audited<_, SetDefaultWeightError>(actor, SetDefaultWeightError::Unexpected) { audit ->
            if (entity.defaultWeight == defaultWeight) {
                fail(SetDefaultWeightError.WeightAlreadySet)
            }

            if (entity !is DatabaseGroupEntity) {
                val throwable = Throwable("Entity is not a type of DatabaseGroupEntity")
                fail(SetDefaultWeightError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                GroupDefaultWeightChangeEvent(actor, entity, defaultWeight),
                SetDefaultWeightError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(GroupDefaultWeightChangedEvent(actor, entity.id.value, entity.defaultWeight, defaultWeight))
                entity.defaultWeight = defaultWeight
                entity.flush()
                audit.updated(entity, before)
            }
        }

    override fun setDefaultWeight(
        actor: Actor,
        idOrName: String,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError> =
        resulted<_, SetDefaultWeightError>(SetDefaultWeightError::Unexpected) {
            val entity = findByIdOrName(idOrName) ?: fail(SetDefaultWeightError.EntityNotFound)
            setDefaultWeight(actor, entity, defaultWeight).bind()
        }

    override fun findById(id: UUID): GroupEntity? {
        return try {
            transaction(gradeway.database) {
                DatabaseGroupEntity.findById(id)
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find group by id '$id': ${throwable.localizedMessage}")
            null
        }
    }

    override fun findByIdOrName(value: String): GroupEntity? {
        if (!value.isUuid() && !value.isNameValid(TableConstants.GROUPS_TABLE_MAX_NAME_LENGTH)) {
            return null
        }
        return try {
            transaction(gradeway.database) {
                DatabaseGroupEntity.find {
                    (GroupsTable.id eqUuidStr value) or (GroupsTable.name eq value)
                }.limit(1).firstOrNull()
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find group by id or name '$value': ${throwable.localizedMessage}")
            null
        }
    }

    override fun list(
        where: (() -> Op<Boolean>)?,
        orderBy: Set<Pair<Expression<*>, SortOrder>>,
        limit: Int
    ): SizedIterable<GroupEntity> {
        return try {
            transaction(gradeway.database) {
                var iterable = if (where == null)
                    DatabaseGroupEntity.all() else DatabaseGroupEntity.find(where)

                iterable = if (orderBy.isNotEmpty()) {
                    iterable.orderBy(*orderBy.toTypedArray())
                } else {
                    iterable.orderBy(GroupsTable.createdAt to SortOrder.DESC)
                }

                iterable.limit(limit)
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to list groups: ${throwable.localizedMessage}")
            emptySized()
        }
    }

    override fun addRoleToGroup(
        actor: Actor,
        groupId: UUID,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError> = resulted<_, AddTargetError>(AddTargetError::Unexpected) {
        val group = findById(groupId) ?: fail(AddTargetError.EntityNotFound)
        val role = gradeway.roles.findById(roleId) ?: fail(AddTargetError.TargetNotFound)
        addRoleToGroup(actor, group, role).bind()
    }

    override fun addRoleToGroup(
        actor: Actor,
        groupId: UUID,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError> = resulted<_, AddTargetError>(AddTargetError::Unexpected) {
        val group = findById(groupId) ?: fail(AddTargetError.EntityNotFound)
        addRoleToGroup(actor, group, role).bind()
    }

    override fun addRoleToGroup(
        actor: Actor,
        groupIdOrName: String,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError> = resulted<_, AddTargetError>(AddTargetError::Unexpected) {
        val group = findByIdOrName(groupIdOrName) ?: fail(AddTargetError.EntityNotFound)
        addRoleToGroup(actor, group, roleId).bind()
    }

    override fun addRoleToGroup(
        actor: Actor,
        groupIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError> = resulted<_, AddTargetError>(AddTargetError::Unexpected) {
        val group = findByIdOrName(groupIdOrName) ?: fail(AddTargetError.EntityNotFound)
        addRoleToGroup(actor, group, role).bind()
    }

    override fun addRoleToGroup(
        actor: Actor,
        group: GroupEntity,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError> = resulted<_, AddTargetError>(AddTargetError::Unexpected) {
        val role = gradeway.roles.findById(roleId) ?: fail(AddTargetError.TargetNotFound)
        addRoleToGroup(actor, group, role).bind()
    }

    override fun addRoleToGroup(
        actor: Actor,
        group: GroupEntity,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError> =
        gradeway.audited<_, AddTargetError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    AddTargetError.AlreadyInGroup
                } else {
                    AddTargetError.Unexpected(throwable)
                }
            },
        ) { audit ->
            fireCancellable(gradeway, GroupRoleAddEvent(actor, group, role), AddTargetError.Cancelled)
            transaction(gradeway.database) {
                DatabaseRoleGroupEntity.new {
                    this.roleId = role.id
                    this.groupId = group.id
                }.also {
                    audit.created(it)
                    audit.emit(GroupRoleAddedEvent(actor, group.id.value, role.id.value))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                GroupRoleChangedPayload(group.id.value.toString(), role.id.value.toString(), MessagingAction.CREATED)
            )
        }

    override fun removeRoleFromGroup(
        actor: Actor,
        groupId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError> = resulted<_, RemoveTargetError>(RemoveTargetError::Unexpected) {
        val group = findById(groupId) ?: fail(RemoveTargetError.EntityNotFound)
        val role = gradeway.roles.findById(roleId) ?: fail(RemoveTargetError.TargetNotFound)
        removeRoleFromGroup(actor, group, role).bind()
    }

    override fun removeRoleFromGroup(
        actor: Actor,
        groupId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError> = resulted<_, RemoveTargetError>(RemoveTargetError::Unexpected) {
        val group = findById(groupId) ?: fail(RemoveTargetError.EntityNotFound)
        removeRoleFromGroup(actor, group, role).bind()
    }

    override fun removeRoleFromGroup(
        actor: Actor,
        groupIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError> = resulted<_, RemoveTargetError>(RemoveTargetError::Unexpected) {
        val group = findByIdOrName(groupIdOrName) ?: fail(RemoveTargetError.EntityNotFound)
        removeRoleFromGroup(actor, group, roleId).bind()
    }

    override fun removeRoleFromGroup(
        actor: Actor,
        groupIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError> = resulted<_, RemoveTargetError>(RemoveTargetError::Unexpected) {
        val group = findByIdOrName(groupIdOrName) ?: fail(RemoveTargetError.EntityNotFound)
        removeRoleFromGroup(actor, group, role).bind()
    }

    override fun removeRoleFromGroup(
        actor: Actor,
        group: GroupEntity,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError> = resulted<_, RemoveTargetError>(RemoveTargetError::Unexpected) {
        val role = gradeway.roles.findById(roleId) ?: fail(RemoveTargetError.TargetNotFound)
        removeRoleFromGroup(actor, group, role).bind()
    }

    override fun removeRoleFromGroup(
        actor: Actor,
        group: GroupEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError> =
        gradeway.audited<_, RemoveTargetError>(actor, RemoveTargetError::Unexpected) { audit ->
            transaction(gradeway.database) {
                val roleGroupEntity = role.groups.find { it.groupId == group.id }
                if (roleGroupEntity == null) {
                    fail(RemoveTargetError.NotInGroup)
                }

                if (roleGroupEntity !is DatabaseRoleGroupEntity) {
                    val throwable = Throwable("Entity is not a type of DatabaseRoleGroupEntity")
                    fail(RemoveTargetError.Unexpected(throwable))
                }

                fireCancellable(gradeway, GroupRoleRemoveEvent(actor, group, role), RemoveTargetError.Cancelled)
                try {
                    audit.deleted(roleGroupEntity)
                    audit.emit(GroupRoleRemovedEvent(actor, group.id.value, role.id.value))
                    roleGroupEntity.delete()
                } catch (throwable: Throwable) {
                    fail(RemoveTargetError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                GroupRoleChangedPayload(group.id.value.toString(), role.id.value.toString(), MessagingAction.DELETED)
            )
        }

    override fun setPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setGroupPermission(actor, id, permission, enabled)

    override fun setPermission(
        actor: Actor,
        entity: GroupEntity,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setGroupPermission(actor, entity, permission, enabled)

    override fun setPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setGroupPermission(actor, idOrName, permission, enabled)

    override fun setPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setGroupPermissions(actor, id, permissions)

    override fun setPermissions(
        actor: Actor,
        entity: GroupEntity,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setGroupPermissions(actor, entity, permissions)

    override fun setPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setGroupPermissions(actor, idOrName, permissions)

    override fun unsetPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ) = gradeway.permissions.unsetGroupPermission(actor, id, permission)

    override fun unsetPermission(
        actor: Actor,
        entity: GroupEntity,
        permission: String,
    ) = gradeway.permissions.unsetGroupPermission(actor, entity, permission)

    override fun unsetPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ) = gradeway.permissions.unsetGroupPermission(actor, idOrName, permission)

    override fun unsetPermissions(
        actor: Actor,
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.unsetGroupPermissions(actor, id, permissions)

    override fun unsetPermissions(
        actor: Actor,
        entity: GroupEntity,
        permissions: List<String>,
    ) = gradeway.permissions.unsetGroupPermissions(actor, entity, permissions)

    override fun unsetPermissions(
        actor: Actor,
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.unsetGroupPermissions(actor, idOrName, permissions)

    override fun clearPermissions(
        actor: Actor,
        id: UUID,
    ) = gradeway.permissions.clearGroupPermissions(actor, id)

    override fun clearPermissions(
        actor: Actor,
        entity: GroupEntity,
    ) = gradeway.permissions.clearGroupPermissions(actor, entity)

    override fun clearPermissions(
        actor: Actor,
        idOrName: String,
    ) = gradeway.permissions.clearGroupPermissions(actor, idOrName)

    override fun hasPermission(
        id: UUID,
        permission: String,
    ) = gradeway.permissions.hasGroupPermission(id, permission)

    override fun hasPermission(
        entity: GroupEntity,
        permission: String,
    ) = gradeway.permissions.hasGroupPermission(entity, permission)

    override fun hasPermission(
        idOrName: String,
        permission: String,
    ) = gradeway.permissions.hasGroupPermission(idOrName, permission)

    override fun hasAnyPermissions(
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAnyPermissions(id, permissions)

    override fun hasAnyPermissions(
        entity: GroupEntity,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAnyPermissions(entity, permissions)

    override fun hasAnyPermissions(
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAnyPermissions(idOrName, permissions)

    override fun hasAllPermissions(
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAllPermissions(id, permissions)

    override fun hasAllPermissions(
        entity: GroupEntity,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAllPermissions(entity, permissions)

    override fun hasAllPermissions(
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.hasGroupAllPermissions(idOrName, permissions)

    override fun getPermissions(
        id: UUID,
    ) = gradeway.permissions.getGroupPermissions(id)

    override fun getPermissions(
        entity: GroupEntity,
    ) = gradeway.permissions.getGroupPermissions(entity)

    override fun getPermissions(
        idOrName: String,
    ) = gradeway.permissions.getGroupPermissions(idOrName)
}
