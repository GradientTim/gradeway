/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.audit.Auditable
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.group.DatabaseGroupPermissionEntity
import dev.gradienttim.gradeway.database.models.group.DatabaseGroupPermissionTemplateEntity
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.permission.*
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.database.models.role.DatabaseRolePermissionEntity
import dev.gradienttim.gradeway.database.models.role.DatabaseRolePermissionTemplateEntity
import dev.gradienttim.gradeway.database.models.role.RolePermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.SharedPermissionTemplateEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplatePermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionTemplateEntity
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.permission.*
import dev.gradienttim.gradeway.events.template.*
import dev.gradienttim.gradeway.extensions.eqUuidStr
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.extensions.isNameValid
import dev.gradienttim.gradeway.extensions.isPermissionValueValid
import dev.gradienttim.gradeway.extensions.isUuid
import dev.gradienttim.gradeway.internal.PermissionGrantCollector
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.reference.PermissionReference
import dev.gradienttim.gradeway.reference.PermissionTemplateReference
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.*
import dev.gradienttim.gradeway.spec.PermissionCreateSpec
import dev.gradienttim.gradeway.spec.TemplateCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.isSuccess
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.dao.Entity
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import org.jetbrains.exposed.v1.jdbc.emptySized
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*

@Suppress("LargeClass", "TooManyFunctions")
class CommonPermissionService(
    val gradeway: CommonGradeway<*>
) : PermissionService {
    init {
        gradeway.messaging.subscribe { payload -> invalidateFor(payload) }
    }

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
                DatabasePermissionEntity.new {
                    this.value = spec.value
                    this.type = spec.type
                }.also {
                    audit.created(it)
                    audit.emit(PermissionNodeCreatedEvent(actor, it.id.value, it.value, it.type))
                }
            }
        }

    override fun deletePermission(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.DeletePermissionError> =
        resulted<_, PermissionService.DeletePermissionError>(PermissionService.DeletePermissionError::Unexpected) {
            val entity = findPermissionById(id) ?: fail(PermissionService.DeletePermissionError.EntityNotFound)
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
            if (entity !is DatabasePermissionEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionEntity")
                fail(PermissionService.DeletePermissionError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PermissionNodeDeleteEvent(actor, entity),
                PermissionService.DeletePermissionError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entity)
                audit.emit(PermissionNodeDeletedEvent(actor, entity.id.value, entity.value))
                entity.delete()
            }
        }

    override fun deletePermission(
        actor: Actor,
        idOrValue: String,
    ): GradewayResult<Unit, PermissionService.DeletePermissionError> =
        resulted<_, PermissionService.DeletePermissionError>(PermissionService.DeletePermissionError::Unexpected) {
            val entity = findPermissionByIdOrValue(idOrValue)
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
            val entity = findPermissionById(id) ?: fail(PermissionService.UpdatePermissionValueError.EntityNotFound)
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

            if (entity !is DatabasePermissionEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionEntity")
                fail(PermissionService.UpdatePermissionValueError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PermissionNodeValueChangeEvent(actor, entity, value),
                PermissionService.UpdatePermissionValueError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(PermissionNodeValueChangedEvent(actor, entity.id.value, entity.value, value))
                entity.value = value
                val flushed = entity.flush()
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
            val entity = findPermissionByIdOrValue(idOrValue)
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
            val entity = findPermissionById(id) ?: fail(PermissionService.UpdatePermissionTypeError.EntityNotFound)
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

            if (entity !is DatabasePermissionEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionEntity")
                fail(PermissionService.UpdatePermissionTypeError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PermissionNodeTypeChangeEvent(actor, entity, type),
                PermissionService.UpdatePermissionTypeError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(PermissionNodeTypeChangedEvent(actor, entity.id.value, entity.type, type))
                entity.type = type
                val flushed = entity.flush()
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
            val entity = findPermissionByIdOrValue(idOrValue)
                ?: fail(PermissionService.UpdatePermissionTypeError.EntityNotFound)
            updatePermissionType(actor, entity, type).bind()
        }

    override fun findPermissionById(id: UUID): PermissionEntity? {
        return try {
            transaction(gradeway.database) {
                DatabasePermissionEntity.findById(id)
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find permission by id '$id': ${throwable.localizedMessage}")
            null
        }
    }

    override fun findPermissionByValue(value: String): PermissionEntity? {
        return try {
            transaction(gradeway.database) {
                DatabasePermissionEntity.find { PermissionsTable.value eq value }.firstOrNull()
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find permission by value '$value': ${throwable.localizedMessage}")
            null
        }
    }

    override fun findPermissionByIdOrValue(value: String): PermissionEntity? {
        return try {
            transaction(gradeway.database) {
                DatabasePermissionEntity.find {
                    (PermissionsTable.id eqUuidStr value) or (PermissionsTable.value eq value)
                }.limit(1).firstOrNull()
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find permission by id or name '$value': ${throwable.localizedMessage}")
            null
        }
    }

    override fun createTemplate(
        actor: Actor,
        name: String,
        builder: TemplateCreateSpec.() -> Unit,
    ): GradewayResult<PermissionTemplateEntity, PermissionService.CreateTemplateError> =
        gradeway.audited<_, PermissionService.CreateTemplateError>(
            actor = actor,
            onException = PermissionService.CreateTemplateError::Unexpected,
        ) { audit ->
            val spec = TemplateCreateSpec(name).apply(builder)
            fireCancellable(gradeway, TemplateCreateEvent(actor, spec), PermissionService.CreateTemplateError.Cancelled)
            if (!spec.name.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
                fail(PermissionService.CreateTemplateError.InvalidName)
            }

            transaction(gradeway.database) {
                DatabasePermissionTemplateEntity.new {
                    this.name = spec.name
                    this.assignedTo = spec.assignedTo
                }.also {
                    audit.created(it)
                    audit.emit(TemplateCreatedEvent(actor, it.id.value, it.name, it.assignedTo))
                }
            }
        }

    override fun deleteTemplate(
        actor: Actor,
        id: UUID,
    ): GradewayResult<PermissionTemplateEntity, PermissionService.DeleteTemplateError> =
        gradeway.audited<_, PermissionService.DeleteTemplateError>(
            actor = actor,
            onException = PermissionService.DeleteTemplateError::Unexpected,
        ) { audit ->
            val entity = findTemplateById(id) as? DatabasePermissionTemplateEntity
                ?: fail(PermissionService.DeleteTemplateError.EntityNotFound)
            fireCancellable(
                gradeway,
                TemplateDeleteEvent(actor, entity),
                PermissionService.DeleteTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entity)
                audit.emit(TemplateDeletedEvent(actor, entity.id.value, entity.name))
                entity.delete()
                entity
            }
        }

    override fun setTemplateName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError> =
        resulted<_, PermissionService.SetNameTemplateError>(PermissionService.SetNameTemplateError::Unexpected) {
            val entity = findTemplateById(id) ?: fail(PermissionService.SetNameTemplateError.EntityNotFound)
            setTemplateName(actor, entity, name).bind()
        }

    override fun setTemplateName(
        actor: Actor,
        entity: PermissionTemplateEntity,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError> =
        gradeway.audited<_, PermissionService.SetNameTemplateError>(
            actor = actor,
            onException = PermissionService.SetNameTemplateError::Unexpected,
        ) { audit ->
            if (entity !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.SetNameTemplateError.Unexpected(throwable))
            }

            if (!name.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
                fail(PermissionService.SetNameTemplateError.InvalidName)
            }

            if (entity.name == name) {
                fail(PermissionService.SetNameTemplateError.NameAlreadySet)
            }
            fireCancellable(
                gradeway,
                TemplateRenameEvent(actor, entity, name),
                PermissionService.SetNameTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(TemplateRenamedEvent(actor, entity.id.value, entity.name, name))
                entity.name = name
                val flushed = entity.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setTemplateName(
        actor: Actor,
        idOrName: String,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError> =
        resulted<_, PermissionService.SetNameTemplateError>(PermissionService.SetNameTemplateError::Unexpected) {
            val entity = findTemplateByIdOrName(idOrName) ?: fail(PermissionService.SetNameTemplateError.EntityNotFound)
            setTemplateName(actor, entity, name).bind()
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        id: UUID,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError> =
        resulted<_, PermissionService.SetAssignedToTemplateError>(
            onException = PermissionService.SetAssignedToTemplateError::Unexpected,
        ) {
            val entity = findTemplateById(id) ?: fail(PermissionService.SetAssignedToTemplateError.EntityNotFound)
            setTemplateAssignedTo(actor, entity, assignedTo).bind()
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        entity: PermissionTemplateEntity,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError> =
        gradeway.audited<_, PermissionService.SetAssignedToTemplateError>(
            actor = actor,
            onException = PermissionService.SetAssignedToTemplateError::Unexpected,
        ) { audit ->
            if (entity !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.SetAssignedToTemplateError.Unexpected(throwable))
            }

            if (entity.assignedTo == assignedTo) {
                fail(PermissionService.SetAssignedToTemplateError.AlreadyAssignedTo)
            }
            fireCancellable(
                gradeway,
                TemplateAssignedToChangeEvent(actor, entity, assignedTo),
                PermissionService.SetAssignedToTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(TemplateAssignedToChangedEvent(actor, entity.id.value, entity.assignedTo, assignedTo))
                entity.assignedTo = assignedTo
                val flushed = entity.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        idOrName: String,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError> =
        resulted<_, PermissionService.SetAssignedToTemplateError>(
            onException = PermissionService.SetAssignedToTemplateError::Unexpected,
        ) {
            val entity = findTemplateByIdOrName(idOrName)
                ?: fail(PermissionService.SetAssignedToTemplateError.EntityNotFound)
            setTemplateAssignedTo(actor, entity, assignedTo).bind()
        }

    override fun findTemplateById(id: UUID): PermissionTemplateEntity? {
        return try {
            transaction(gradeway.database) {
                DatabasePermissionTemplateEntity.findById(id)
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find template by id '$id': ${throwable.localizedMessage}")
            null
        }
    }

    override fun findTemplateByName(name: String): PermissionTemplateEntity? {
        if (!name.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
            return null
        }
        return try {
            transaction(gradeway.database) {
                DatabasePermissionTemplateEntity.find { PermissionTemplatesTable.name eq name }.limit(1).firstOrNull()
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find template by name '$name': ${throwable.localizedMessage}")
            null
        }
    }

    override fun findTemplateByIdOrName(value: String): PermissionTemplateEntity? {
        if (!value.isUuid() && !value.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
            return null
        }
        return try {
            transaction(gradeway.database) {
                DatabasePermissionTemplateEntity.find {
                    (PermissionTemplatesTable.id eqUuidStr value) or (PermissionTemplatesTable.name eq value)
                }.limit(1).firstOrNull()
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to find template by id or name '$value': ${throwable.localizedMessage}")
            null
        }
    }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        resulted<_, PermissionService.AddPermissionToTemplateError>(
            onException = PermissionService.AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.AddPermissionToTemplateError.EntityNotFound)
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError> =
        gradeway.audited<_, PermissionService.AddPermissionToTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PermissionService.AddPermissionToTemplateError.PermissionAlreadyExists
                } else {
                    PermissionService.AddPermissionToTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            fireCancellable(
                gradeway,
                TemplatePermissionAddEvent(actor, template, permission),
                PermissionService.AddPermissionToTemplateError.Cancelled,
            )
            transaction(gradeway.database) {
                DatabasePermissionTemplatePermissionEntity.new {
                    this.templateId = template.id
                    this.permissionId = permission.id
                }.also {
                    audit.created(it)
                    audit.emit(
                        TemplatePermissionAddedEvent(
                            actor,
                            template.id.value,
                            permission.id.value,
                            permission.value,
                        )
                    )
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePermissionChangedPayload(
                    template.id.value.toString(),
                    permission.id.value.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            val permission = findPermissionById(permissionId)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template =
                findTemplateById(templateId) ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        resulted<_, PermissionService.RemovePermissionFromTemplateError>(
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.EntityNotFound)
            val permission = findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(PermissionService.RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError> =
        gradeway.audited<_, PermissionService.RemovePermissionFromTemplateError>(
            actor = actor,
            onException = PermissionService.RemovePermissionFromTemplateError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val templatePermission = template.permissions.find { it.permissionId == permission.id }
                if (templatePermission == null) {
                    fail(PermissionService.RemovePermissionFromTemplateError.PermissionNotExists)
                }

                if (templatePermission !is DatabasePermissionTemplatePermissionEntity) {
                    val throwable = Throwable("Entity is not a type of DatabasePermissionTemplatePermissionEntity")
                    fail(PermissionService.RemovePermissionFromTemplateError.Unexpected(throwable))
                }

                fireCancellable(
                    gradeway,
                    TemplatePermissionRemoveEvent(actor, template, permission),
                    PermissionService.RemovePermissionFromTemplateError.Cancelled,
                )
                try {
                    audit.deleted(templatePermission)
                    audit.emit(
                        TemplatePermissionRemovedEvent(actor, template.id.value, permission.id.value, permission.value)
                    )
                    templatePermission.delete()
                } catch (throwable: Throwable) {
                    fail(PermissionService.RemovePermissionFromTemplateError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePermissionChangedPayload(
                    template.id.value.toString(),
                    permission.id.value.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        templateId: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError> =
        resulted<_, PermissionService.ClearPermissionsFromTemplateError>(
            onException = PermissionService.ClearPermissionsFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(PermissionService.ClearPermissionsFromTemplateError.EntityNotFound)
            clearPermissionsFromTemplate(actor, template).bind()
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError> =
        gradeway.audited<_, PermissionService.ClearPermissionsFromTemplateError>(
            actor = actor,
            onException = PermissionService.ClearPermissionsFromTemplateError::Unexpected,
        ) { audit ->
            fireCancellable(
                gradeway,
                TemplatePermissionsClearEvent(actor, template),
                PermissionService.ClearPermissionsFromTemplateError.Cancelled,
            )
            transaction(gradeway.database) {
                try {
                    audit.emit(TemplatePermissionsClearedEvent(actor, template.id.value))
                    template.permissions.filterIsInstance<DatabasePermissionTemplatePermissionEntity>().forEach {
                        audit.deleted(it)
                        it.delete()
                    }

                    gradeway.messaging.publish(
                        PermissionTemplatePermissionsClearedPayload(template.id.value.toString())
                    )
                } catch (throwable: Throwable) {
                    fail(PermissionService.ClearPermissionsFromTemplateError.Unexpected(throwable))
                }
            }
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError> =
        resulted<_, PermissionService.ClearPermissionsFromTemplateError>(
            onException = PermissionService.ClearPermissionsFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(idOrName)
                ?: fail(PermissionService.ClearPermissionsFromTemplateError.EntityNotFound)
            clearPermissionsFromTemplate(actor, template).bind()
        }

    override fun listTemplates(
        where: (() -> Op<Boolean>)?,
        orderBy: Set<Pair<Expression<*>, SortOrder>>,
        limit: Int
    ): SizedIterable<PermissionTemplateEntity> {
        return try {
            transaction(gradeway.database) {
                var iterable = if (where == null)
                    DatabasePermissionTemplateEntity.all() else DatabasePermissionTemplateEntity.find(where)

                iterable = if (orderBy.isNotEmpty()) {
                    iterable.orderBy(*orderBy.toTypedArray())
                } else {
                    iterable.orderBy(PermissionTemplatesTable.createdAt to SortOrder.DESC)
                }

                iterable.limit(limit)
            }
        } catch (throwable: Throwable) {
            gradeway.logger.error("Failed to list templates: ${throwable.localizedMessage}")
            emptySized()
        }
    }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId) ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId) ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        gradeway.audited<_, PermissionService.LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PermissionService.LinkTemplateError.AlreadyLinked
                } else {
                    PermissionService.LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForRole) {
                fail(PermissionService.LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                PermissionService.LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                DatabaseRolePermissionTemplateEntity.new {
                    this.roleId = role.id
                    this.permissionTemplateId = template.id
                }.also {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id.value, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateRoleLinkChangedPayload(
                    template.id.value.toString(),
                    role.id.value.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, roleId).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateId, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        gradeway.audited<_, PermissionService.UnlinkTemplateError>(
            actor = actor,
            onException = PermissionService.UnlinkTemplateError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val entityTemplateEntity = DatabaseRolePermissionTemplateEntity.find {
                    (RolePermissionTemplatesTable.roleId eq role.id) and
                            (RolePermissionTemplatesTable.permissionTemplateId eq template.id)
                }.limit(1).firstOrNull()

                if (entityTemplateEntity == null) {
                    fail(PermissionService.UnlinkTemplateError.NotLinked)
                }
                val subject = eventSubjectOf(role)
                fireCancellable(
                    gradeway,
                    TemplateUnlinkEvent(actor, template, subject),
                    PermissionService.UnlinkTemplateError.Cancelled,
                )

                try {
                    audit.deleted(entityTemplateEntity)
                    audit.emit(TemplateUnlinkedEvent(actor, template.id.value, subject))
                    entityTemplateEntity.delete()

                    gradeway.messaging.publish(
                        PermissionTemplateRoleLinkChangedPayload(
                            template.id.value.toString(),
                            role.id.value.toString(),
                            MessagingAction.DELETED
                        )
                    )
                } catch (throwable: Throwable) {
                    fail(PermissionService.UnlinkTemplateError.Unexpected(throwable))
                }
            }
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleId).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateId, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        gradeway.audited<_, PermissionService.ApplyTemplateError>(
            actor = actor,
            onException = PermissionService.ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForRole) {
                fail(PermissionService.ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                PermissionService.ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .associate { it.value to true }

                setRolePermissions(actor, role, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, roleId).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateId, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        gradeway.audited<_, PermissionService.RevokeTemplateError>(
            actor = actor,
            onException = PermissionService.RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                PermissionService.RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .map { it.value }

                unsetRolePermissions(actor, role, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleId).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateId, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findById(playerId)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findById(playerId)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        gradeway.audited<_, PermissionService.LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PermissionService.LinkTemplateError.AlreadyLinked
                } else {
                    PermissionService.LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForPlayer) {
                fail(PermissionService.LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                PermissionService.LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                DatabasePlayerPermissionTemplateEntity.new {
                    this.playerId = player.id
                    this.permissionTemplateId = template.id
                }.let {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id.value, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePlayerLinkChangedPayload(
                    template.id.value.toString(),
                    player.id.value.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerId).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateId, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        gradeway.audited<_, PermissionService.UnlinkTemplateError>(
            actor = actor,
            onException = PermissionService.UnlinkTemplateError::Unexpected,
        ) { audit ->
            val entityTemplateEntity = DatabasePlayerPermissionTemplateEntity.find {
                (PlayerPermissionTemplatesTable.playerId eq player.id) and
                        (PlayerPermissionTemplatesTable.permissionTemplateId eq template.id)
            }.limit(1).firstOrNull()

            if (entityTemplateEntity == null) {
                fail(PermissionService.UnlinkTemplateError.NotLinked)
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateUnlinkEvent(actor, template, subject),
                PermissionService.UnlinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entityTemplateEntity)
                audit.emit(TemplateUnlinkedEvent(actor, template.id.value, subject))
                entityTemplateEntity.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePlayerLinkChangedPayload(
                    template.id.value.toString(),
                    player.id.value.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, playerId).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, templateId, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        gradeway.audited<_, PermissionService.ApplyTemplateError>(
            actor = actor,
            onException = PermissionService.ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForPlayer) {
                fail(PermissionService.ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                PermissionService.ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .associate { it.value to true }

                setPlayerPermissions(actor, player, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, templateEntity, playerId).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, templateId, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        gradeway.audited<_, PermissionService.RevokeTemplateError>(
            actor = actor,
            onException = PermissionService.RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                PermissionService.RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .map { it.value }

                unsetPlayerPermissions(actor, player, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, playerId).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, templateId, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findById(groupId)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findById(groupId)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        gradeway.audited<_, PermissionService.LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PermissionService.LinkTemplateError.AlreadyLinked
                } else {
                    PermissionService.LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForGroup) {
                fail(PermissionService.LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                PermissionService.LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                DatabaseGroupPermissionTemplateEntity.new {
                    this.groupId = group.id
                    this.permissionTemplateId = template.id
                }.let {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id.value, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateGroupLinkChangedPayload(
                    template.id.value.toString(),
                    group.id.value.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, groupId).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateId, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError> =
        resulted<_, PermissionService.LinkTemplateError>(PermissionService.LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        gradeway.audited<_, PermissionService.UnlinkTemplateError>(
            actor = actor,
            onException = PermissionService.UnlinkTemplateError::Unexpected,
        ) { audit ->
            val entityTemplateEntity = DatabaseGroupPermissionTemplateEntity.find {
                (GroupPermissionTemplatesTable.groupId eq group.id) and
                        (GroupPermissionTemplatesTable.permissionTemplateId eq template.id)
            }.limit(1).firstOrNull()

            if (entityTemplateEntity == null) {
                fail(PermissionService.UnlinkTemplateError.NotLinked)
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateUnlinkEvent(actor, template, subject),
                PermissionService.UnlinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entityTemplateEntity)
                audit.emit(TemplateUnlinkedEvent(actor, template.id.value, subject))
                entityTemplateEntity.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateGroupLinkChangedPayload(
                    template.id.value.toString(),
                    group.id.value.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, groupId).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, templateId, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError> =
        resulted<_, PermissionService.UnlinkTemplateError>(PermissionService.UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        gradeway.audited<_, PermissionService.ApplyTemplateError>(
            actor = actor,
            onException = PermissionService.ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForGroup) {
                fail(PermissionService.ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                PermissionService.ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .associate { it.value to true }

                setGroupPermissions(actor, group, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, templateEntity, groupId).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, templateId, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError> =
        resulted<_, PermissionService.ApplyTemplateError>(PermissionService.ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        gradeway.audited<_, PermissionService.RevokeTemplateError>(
            actor = actor,
            onException = PermissionService.RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is DatabasePermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of DatabasePermissionTemplateEntity")
                fail(PermissionService.RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                PermissionService.RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions
                    .map { it.permission }
                    .map { it.value }

                unsetGroupPermissions(actor, group, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id.value, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateByIdOrName(templateIdOrName) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, templateEntity, groupId).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateByIdOrName(templateIdOrName) ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, templateEntity, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val groupEntity =
                gradeway.groups.findByIdOrName(groupIdOrName)
                    ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, templateId, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val groupEntity =
                gradeway.groups.findByIdOrName(groupIdOrName)
                    ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError> =
        resulted<_, PermissionService.RevokeTemplateError>(PermissionService.RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(PermissionService.RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun setRolePermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setRolePermission(actor, entity, permission, enabled).bind()
        }

    override fun setRolePermission(
        actor: Actor,
        entity: RoleEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setEntityPermission(actor, entity, permission, enabled) { permissionEntity ->
            DatabaseRolePermissionEntity.new {
                this.roleId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setRolePermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setRolePermission(actor, entity, permission, enabled).bind()
        }

    override fun setRolePermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setRolePermissions(actor, entity, permissions).bind()
        }

    override fun setRolePermissions(
        actor: Actor,
        entity: RoleEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        setEntityPermissions(actor, entity, permissions) { permissionEntity, enabled ->
            DatabaseRolePermissionEntity.new {
                this.roleId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setRolePermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setRolePermissions(actor, entity, permissions).bind()
        }

    override fun unsetRolePermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetRolePermission(actor, entity, permission).bind()
        }

    override fun unsetRolePermission(
        actor: Actor,
        entity: RoleEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> = unsetEntityPermission(actor, entity, permission)

    override fun unsetRolePermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetRolePermission(actor, entity, permission).bind()
        }

    override fun unsetRolePermissions(
        actor: Actor,
        id: UUID,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.roles.findById(id) ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetRolePermissions(actor, entity, permissions).bind()
        }

    override fun unsetRolePermissions(
        actor: Actor,
        entity: RoleEntity,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        unsetEntityPermissions(actor, entity, permissions)

    override fun unsetRolePermissions(
        actor: Actor,
        idOrName: String,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetRolePermissions(actor, entity, permissions).bind()
        }

    override fun clearRolePermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearRolePermissions(actor, entity).bind()
        }

    override fun clearRolePermissions(
        actor: Actor,
        entity: RoleEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> = clearEntityPermissions(actor, entity)

    override fun clearRolePermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearRolePermissions(actor, entity).bind()
        }

    override fun hasRolePermission(id: UUID, permission: String): Boolean {
        val entity = gradeway.roles.findById(id) ?: return false
        return hasRolePermission(entity, permission)
    }

    override fun hasRolePermission(
        entity: RoleEntity,
        permission: String
    ): Boolean = hasEntityPermission(entity, permission)

    override fun hasRolePermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return false
        return hasRolePermission(entity, permission)
    }

    override fun hasRoleAnyPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.roles.findById(id) ?: return false
        return hasRoleAnyPermissions(entity, permissions)
    }

    override fun hasRoleAnyPermissions(
        entity: RoleEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAnyPermissions(entity, permissions)

    override fun hasRoleAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return false
        return hasRoleAnyPermissions(entity, permissions)
    }

    override fun hasRoleAllPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.roles.findById(id) ?: return false
        return hasRoleAllPermissions(entity, permissions)
    }

    override fun hasRoleAllPermissions(
        entity: RoleEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAllPermissions(entity, permissions)

    override fun hasRoleAllPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return false
        return hasRoleAllPermissions(entity, permissions)
    }

    override fun getRolePermissions(id: UUID): Set<RolePermissionEntity> {
        val entity = gradeway.roles.findById(id) ?: return emptySet()
        return getRolePermissions(entity)
    }

    override fun getRolePermissions(entity: RoleEntity): Set<RolePermissionEntity> {
        return transaction(gradeway.database) {
            entity.permissions.toSet()
        }
    }

    override fun getRolePermissions(idOrName: String): Set<RolePermissionEntity> {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return emptySet()
        return getRolePermissions(entity)
    }

    override fun setPlayerPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setPlayerPermission(actor, entity, permission, enabled).bind()
        }

    override fun setPlayerPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setEntityPermission(actor, entity, permission, enabled) { permissionEntity ->
            DatabasePlayerPermissionEntity.new {
                this.playerId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setPlayerPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setPlayerPermission(actor, entity, permission, enabled).bind()
        }

    override fun setPlayerPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setPlayerPermissions(actor, entity, permissions).bind()
        }

    override fun setPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        setEntityPermissions(actor, entity, permissions) { permissionEntity, enabled ->
            DatabasePlayerPermissionEntity.new {
                this.playerId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setPlayerPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setPlayerPermissions(actor, entity, permissions).bind()
        }

    override fun unsetPlayerPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetPlayerPermission(actor, entity, permission).bind()
        }

    override fun unsetPlayerPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> = unsetEntityPermission(actor, entity, permission)

    override fun unsetPlayerPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetPlayerPermission(actor, entity, permission).bind()
        }

    override fun unsetPlayerPermissions(
        actor: Actor,
        id: UUID,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.players.findById(id)
                ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetPlayerPermissions(actor, entity, permissions).bind()
        }

    override fun unsetPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        unsetEntityPermissions(actor, entity, permissions)

    override fun unsetPlayerPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetPlayerPermissions(actor, entity, permissions).bind()
        }

    override fun clearPlayerPermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearPlayerPermissions(actor, entity).bind()
        }

    override fun clearPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> = clearEntityPermissions(actor, entity)

    override fun clearPlayerPermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearPlayerPermissions(actor, entity).bind()
        }

    override fun hasPlayerPermission(id: UUID, permission: String): Boolean {
        val entity = gradeway.players.findById(id) ?: return false
        return hasPlayerPermission(entity, permission)
    }

    override fun hasPlayerPermission(
        entity: PlayerEntity,
        permission: String
    ): Boolean = hasEntityPermission(entity, permission)

    override fun hasPlayerPermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return false
        return hasPlayerPermission(entity, permission)
    }

    override fun hasPlayerAnyPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.players.findById(id) ?: return false
        return hasPlayerAnyPermissions(entity, permissions)
    }

    override fun hasPlayerAnyPermissions(
        entity: PlayerEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAnyPermissions(entity, permissions)

    override fun hasPlayerAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return false
        return hasPlayerAnyPermissions(entity, permissions)
    }

    override fun hasPlayerAllPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.players.findById(id) ?: return false
        return hasPlayerAllPermissions(entity, permissions)
    }

    override fun hasPlayerAllPermissions(
        entity: PlayerEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAllPermissions(entity, permissions)

    override fun hasPlayerAllPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return false
        return hasPlayerAllPermissions(entity, permissions)
    }

    override fun getPlayerPermissions(id: UUID): Set<PlayerPermissionEntity> {
        val entity = gradeway.players.findById(id) ?: return emptySet()
        return getPlayerPermissions(entity)
    }

    override fun getPlayerPermissions(entity: PlayerEntity): Set<PlayerPermissionEntity> {
        return transaction(gradeway.database) {
            entity.permissions.toSet()
        }
    }

    override fun getPlayerPermissions(idOrName: String): Set<PlayerPermissionEntity> {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return emptySet()
        return getPlayerPermissions(entity)
    }

    override fun setGroupPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.groups.findById(id) ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setGroupPermission(actor, entity, permission, enabled).bind()
        }

    override fun setGroupPermission(
        actor: Actor,
        entity: GroupEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setEntityPermission(actor, entity, permission, enabled) { permissionEntity ->
            DatabaseGroupPermissionEntity.new {
                this.groupId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setGroupPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        resulted<_, PermissionService.SetPermissionError>(PermissionService.SetPermissionError::Unexpected) {
            val entity = gradeway.groups.findByIdOrName(idOrName)
                ?: fail(PermissionService.SetPermissionError.EntityNotFound)
            setGroupPermission(actor, entity, permission, enabled).bind()
        }

    override fun setGroupPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.groups.findById(id) ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setGroupPermissions(actor, entity, permissions).bind()
        }

    override fun setGroupPermissions(
        actor: Actor,
        entity: GroupEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        setEntityPermissions(actor, entity, permissions) { permissionEntity, enabled ->
            DatabaseGroupPermissionEntity.new {
                this.groupId = entity.id
                this.permissionId = permissionEntity.id
                this.isEnabled = enabled
            }
        }

    override fun setGroupPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        resulted<_, PermissionService.BulkSetPermissionError>(PermissionService.BulkSetPermissionError::Unexpected) {
            val entity = gradeway.groups.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkSetPermissionError.EntityNotFound)
            setGroupPermissions(actor, entity, permissions).bind()
        }

    override fun unsetGroupPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.groups.findById(id) ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetGroupPermission(actor, entity, permission).bind()
        }

    override fun unsetGroupPermission(
        actor: Actor,
        entity: GroupEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> = unsetEntityPermission(actor, entity, permission)

    override fun unsetGroupPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        resulted<_, PermissionService.UnsetPermissionError>(PermissionService.UnsetPermissionError::Unexpected) {
            val entity = gradeway.groups.findByIdOrName(idOrName)
                ?: fail(PermissionService.UnsetPermissionError.EntityNotFound)
            unsetGroupPermission(actor, entity, permission).bind()
        }

    override fun unsetGroupPermissions(
        actor: Actor,
        id: UUID,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.groups.findById(id) ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetGroupPermissions(actor, entity, permissions).bind()
        }

    override fun unsetGroupPermissions(
        actor: Actor,
        entity: GroupEntity,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        unsetEntityPermissions(actor, entity, permissions)

    override fun unsetGroupPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        resulted<_, PermissionService.BulkUnsetPermissionError>(
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) {
            val entity = gradeway.groups.findByIdOrName(idOrName)
                ?: fail(PermissionService.BulkUnsetPermissionError.EntityNotFound)
            unsetGroupPermissions(actor, entity, permissions).bind()
        }

    override fun clearGroupPermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.groups.findById(id) ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearGroupPermissions(actor, entity).bind()
        }

    override fun clearGroupPermissions(
        actor: Actor,
        entity: GroupEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> = clearEntityPermissions(actor, entity)

    override fun clearGroupPermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        resulted<_, PermissionService.ClearPermissionsError>(PermissionService.ClearPermissionsError::Unexpected) {
            val entity = gradeway.groups.findByIdOrName(idOrName)
                ?: fail(PermissionService.ClearPermissionsError.EntityNotFound)
            clearGroupPermissions(actor, entity).bind()
        }

    override fun hasGroupPermission(id: UUID, permission: String): Boolean {
        val entity = gradeway.groups.findById(id) ?: return false
        return hasGroupPermission(entity, permission)
    }

    override fun hasGroupPermission(
        entity: GroupEntity,
        permission: String
    ): Boolean = hasEntityPermission(entity, permission)

    override fun hasGroupPermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return false
        return hasGroupPermission(entity, permission)
    }

    override fun hasGroupAnyPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.groups.findById(id) ?: return false
        return hasGroupAnyPermissions(entity, permissions)
    }

    override fun hasGroupAnyPermissions(
        entity: GroupEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAnyPermissions(entity, permissions)

    override fun hasGroupAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return false
        return hasGroupAnyPermissions(entity, permissions)
    }

    override fun hasGroupAllPermissions(id: UUID, permissions: Collection<String>): Boolean {
        val entity = gradeway.groups.findById(id) ?: return false
        return hasGroupAllPermissions(entity, permissions)
    }

    override fun hasGroupAllPermissions(
        entity: GroupEntity,
        permissions: Collection<String>
    ): Boolean = hasEntityAllPermissions(entity, permissions)

    override fun hasGroupAllPermissions(idOrName: String, permissions: Collection<String>): Boolean {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return false
        return hasGroupAllPermissions(entity, permissions)
    }

    override fun getGroupPermissions(id: UUID): Set<GroupPermissionEntity> {
        val entity = gradeway.groups.findById(id) ?: return emptySet()
        return getGroupPermissions(entity)
    }

    override fun getGroupPermissions(entity: GroupEntity): Set<GroupPermissionEntity> {
        return transaction(gradeway.database) {
            entity.permissions.toSet()
        }
    }

    override fun getGroupPermissions(idOrName: String): Set<GroupPermissionEntity> {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return emptySet()
        return getGroupPermissions(entity)
    }

    private fun findOrCreatePermissionEntity(actor: Actor, audit: AuditRecorder, permission: String): PermissionEntity {
        return findPermissionByValue(permission) ?: DatabasePermissionEntity.new {
            this.value = permission
            this.type = PermissionEntity.Type.EQUALS
        }.also {
            audit.created(it)
            audit.emit(PermissionNodeCreatedEvent(actor, it.id.value, it.value, it.type))
        }
    }

    private fun hasEntityPermission(
        entity: PermissionReference<out SharedPermissionEntity>,
        permission: String
    ): Boolean {
        return transaction(gradeway.database) {
            val entityPermissions = entity.permissions.filter { it.isEnabled }
            for (entityPermission in entityPermissions) {
                if (entityPermission.permission.validatePermission(permission)) {
                    return@transaction true
                }
            }
            false
        }
    }

    private fun hasEntityAllPermissions(
        entity: PermissionReference<out SharedPermissionEntity>,
        permissions: Collection<String>
    ): Boolean {
        return transaction(gradeway.database) {
            val entityPermissions = entity.permissions.filter { it.isEnabled }
            permissions.all { permission -> entityPermissions.any { it.permission.validatePermission(permission) } }
        }
    }

    private fun hasEntityAnyPermissions(
        entity: PermissionReference<out SharedPermissionEntity>,
        permissions: Collection<String>
    ): Boolean {
        return transaction(gradeway.database) {
            val entityPermissions = entity.permissions.filter { it.isEnabled }
            permissions.any { permission -> entityPermissions.any { it.permission.validatePermission(permission) } }
        }
    }

    /**
     * Reacts to a [MessagingPayload] (whether it originated locally or on another server) by
     * invalidating the effective-permission caches it affects.
     *
     * Anything that isn't specific to a single player (a role, group, permission, or permission
     * template changing) clears all three caches in full rather than tracing which players are
     * actually affected through arbitrary role/group inheritance chains — edits are rare relative
     * to permission checks, and a full clear only costs a lazy recomputing on next access, not eager
     * work. Player-specific payloads only remove that one player's cached entry.
     */
    private fun invalidateFor(payload: MessagingPayload) {
        when (payload) {
            is PlayerChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerRoleChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerPermissionChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerAttributeChangedPayload -> invalidatePlayer(payload.playerId)

            is PlayerPermissionsClearedPayload -> invalidatePlayer(payload.playerId)
            is PlayerAttributesClearedPayload -> invalidatePlayer(payload.playerId)

            is RoleChangedPayload,
            is RolePermissionChangedPayload,
            is RolePermissionsClearedPayload,
            is RoleParentChangedPayload,
            is RoleAttributeChangedPayload,
            is RoleAttributesClearedPayload,
            is GroupChangedPayload,
            is GroupRoleChangedPayload,
            is GroupPermissionChangedPayload,
            is GroupPermissionsClearedPayload,
            is PermissionChangedPayload,
            is PermissionValueChangedPayload,
            is PermissionTypeChangedPayload,
            is PermissionTemplateChangedPayload,
            is PermissionTemplatePermissionChangedPayload,
            is PermissionTemplatePermissionsClearedPayload,
            is PermissionTemplateRoleLinkChangedPayload,
            is PermissionTemplateGroupLinkChangedPayload,
            is PermissionTemplatePlayerLinkChangedPayload,
            is CacheFlushPayload -> gradeway.caches.invalidateEntityEffectivePermissions()

            is TrackChangedPayload, is TrackStageChangedPayload, is EventPayload -> Unit
        }
    }

    private fun invalidatePlayer(playerId: String) {
        val uuid = runCatching { UUID.fromString(playerId) }.getOrNull() ?: return
        gradeway.caches.playerPermissions.invalidate(uuid)
        gradeway.caches.playerEffectivePermissions.invalidate(uuid)
    }

    override fun getEffectiveRolePermissions(id: UUID): Set<PermissionEntity> {
        return gradeway.caches.roleEffectivePermissions.get(id)
    }

    override fun getEffectiveRolePermissions(entity: RoleEntity): Set<PermissionEntity> {
        return getEffectiveRolePermissions(entity.id.value)
    }

    override fun getEffectiveRolePermissions(idOrName: String): Set<PermissionEntity> {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return emptySet()
        return getEffectiveRolePermissions(entity)
    }

    override fun hasEffectiveRolePermission(id: UUID, permission: String): Boolean {
        return getEffectiveRolePermissions(id).any { it.validatePermission(permission) }
    }

    override fun hasEffectiveRolePermission(entity: RoleEntity, permission: String): Boolean {
        return hasEffectiveRolePermission(entity.id.value, permission)
    }

    override fun hasEffectiveRolePermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return false
        return hasEffectiveRolePermission(entity, permission)
    }

    override fun getEffectiveGroupPermissions(id: UUID): Set<PermissionEntity> {
        return gradeway.caches.groupEffectivePermissions.get(id)
    }

    override fun getEffectiveGroupPermissions(entity: GroupEntity): Set<PermissionEntity> {
        return getEffectiveGroupPermissions(entity.id.value)
    }

    override fun getEffectiveGroupPermissions(idOrName: String): Set<PermissionEntity> {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return emptySet()
        return getEffectiveGroupPermissions(entity)
    }

    override fun hasEffectiveGroupPermission(id: UUID, permission: String): Boolean {
        return getEffectiveGroupPermissions(id).any { it.validatePermission(permission) }
    }

    override fun hasEffectiveGroupPermission(entity: GroupEntity, permission: String): Boolean {
        return hasEffectiveGroupPermission(entity.id.value, permission)
    }

    override fun hasEffectiveGroupPermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.groups.findByIdOrName(idOrName) ?: return false
        return hasEffectiveGroupPermission(entity, permission)
    }

    override fun getEffectivePlayerPermissions(id: UUID): Set<PermissionEntity> {
        return gradeway.caches.playerEffectivePermissions.get(id)
    }

    override fun getEffectivePlayerPermissions(entity: PlayerEntity): Set<PermissionEntity> {
        return getEffectivePlayerPermissions(entity.id.value)
    }

    override fun getEffectivePlayerPermissions(idOrName: String): Set<PermissionEntity> {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return emptySet()
        return getEffectivePlayerPermissions(entity)
    }

    override fun hasEffectivePlayerPermission(id: UUID, permission: String): Boolean {
        return getEffectivePlayerPermissions(id).any { it.validatePermission(permission) }
    }

    override fun hasEffectivePlayerPermission(entity: PlayerEntity, permission: String): Boolean {
        return hasEffectivePlayerPermission(entity.id.value, permission)
    }

    override fun hasEffectivePlayerPermission(idOrName: String, permission: String): Boolean {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return false
        return hasEffectivePlayerPermission(entity, permission)
    }

    override fun explainPlayerPermission(id: UUID, permission: String): List<PermissionGrant> {
        val entity = gradeway.players.findById(id) ?: return emptyList()
        return explainPlayerPermission(entity, permission)
    }

    override fun explainPlayerPermission(entity: PlayerEntity, permission: String): List<PermissionGrant> {
        if (!gradeway.permissions.hasEffectivePlayerPermission(entity.id.value, permission)) {
            return emptyList()
        }

        return transaction(gradeway.database) {
            val collector = PermissionGrantCollector(permission, gradeway)
            val path = listOf(GrantSource.Player(entity.id.value, entity.name))

            collector.collectOwn(path, entity)
            collector.collectTemplates(path, entity)

            entity.roles
                .filter { it.pausedAt == null && (it.untilAt == null || it.untilAt!! > gradeway.now()) }
                .forEach { playerRole -> collector.collectRole(path, playerRole.role, emptySet()) }

            collector.result()
        }
    }

    override fun explainRolePermission(id: UUID, permission: String): List<PermissionGrant> {
        val entity = gradeway.roles.findById(id) ?: return emptyList()
        return explainRolePermission(entity, permission)
    }

    override fun explainRolePermission(entity: RoleEntity, permission: String): List<PermissionGrant> {
        return transaction(gradeway.database) {
            val collector = PermissionGrantCollector(permission, gradeway)
            collector.collectRole(emptyList(), entity, emptySet())
            collector.result()
        }
    }

    override fun findPermissionHolders(permission: String): PermissionHolders {
        return transaction(gradeway.database) {
            val matchingPermissionIds = DatabasePermissionEntity.all()
                .filter { it.validatePermission(permission) }
                .map { it.id }
            val matchingTemplateIds = if (matchingPermissionIds.isEmpty()) {
                emptyList()
            } else {
                PermissionTemplatePermissionsTable
                    .select(PermissionTemplatePermissionsTable.templateId)
                    .where { PermissionTemplatePermissionsTable.permissionId inList matchingPermissionIds }
                    .map { it[PermissionTemplatePermissionsTable.templateId] }
                    .distinct()
            }

            val roles = findRoleHolders(permission)
            val players = findPlayerHolders(
                matchingPermissionIds = matchingPermissionIds.map { it.value },
                matchingTemplateIds = matchingTemplateIds.map { it.value },
                holderRoleIds = roles.map { it.id },
            )

            PermissionHolders(roles = roles, players = players)
        }
    }

    private fun findRoleHolders(permission: String): List<PermissionHolder> {
        return RolesTable
            .select(RolesTable.id)
            .map { it[RolesTable.id].value }
            .filter { roleId -> gradeway.permissions.hasEffectiveRolePermission(roleId, permission) }
            .mapNotNull { roleId -> gradeway.roles.findById(roleId) }
            .map { role ->
                PermissionHolder(
                    id = role.id.value,
                    name = role.name,
                    direct = holdsDirectly(role, permission),
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun findPlayerHolders(
        matchingPermissionIds: List<UUID>,
        matchingTemplateIds: List<UUID>,
        holderRoleIds: List<UUID>,
    ): List<PermissionHolder> {
        val directIds = mutableSetOf<UUID>()

        if (matchingPermissionIds.isNotEmpty()) {
            directIds += PlayerPermissionsTable
                .select(PlayerPermissionsTable.playerId)
                .where {
                    (PlayerPermissionsTable.permissionId inList matchingPermissionIds) and
                            (PlayerPermissionsTable.isEnabled eq true)
                }
                .map { it[PlayerPermissionsTable.playerId].value }
        }

        if (matchingTemplateIds.isNotEmpty()) {
            directIds += PlayerPermissionTemplatesTable
                .select(PlayerPermissionTemplatesTable.playerId)
                .where { PlayerPermissionTemplatesTable.permissionTemplateId inList matchingTemplateIds }
                .map { it[PlayerPermissionTemplatesTable.playerId].value }
        }

        val roleHolderIds = if (holderRoleIds.isEmpty()) {
            emptySet()
        } else {
            val now = gradeway.now()
            PlayerRolesTable
                .select(PlayerRolesTable.playerId)
                .where {
                    (PlayerRolesTable.roleId inList holderRoleIds) and
                            PlayerRolesTable.pausedAt.isNull() and
                            (PlayerRolesTable.untilAt.isNull() or (PlayerRolesTable.untilAt greater now))
                }
                .map { it[PlayerRolesTable.playerId].value }
                .toSet()
        }

        val holderIds = directIds + roleHolderIds
        if (holderIds.isEmpty()) {
            return emptyList()
        }

        return PlayersTable
            .select(PlayersTable.id, PlayersTable.name)
            .where { PlayersTable.id inList holderIds }
            .map { row ->
                val id = row[PlayersTable.id].value
                PermissionHolder(id = id, name = row[PlayersTable.name], direct = id in directIds)
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun <TEntity> holdsDirectly(entity: TEntity, permission: String): Boolean
            where TEntity : PermissionReference<out SharedPermissionEntity>,
                  TEntity : PermissionTemplateReference<out SharedPermissionTemplateEntity> {
        val ownMatch = entity.permissions.any { it.isEnabled && it.permission.validatePermission(permission) }
        return ownMatch || entity.permissionTemplates.any { link ->
            link.permissionTemplate.permissions.any { it.permission.validatePermission(permission) }
        }
    }

    /**
     * Publishes the [MessagingPayload] matching the concrete kind of [entity] (role, group, or
     * player) for a single permission change. Shared by every set/unset/bulk/clear code path
     * below, since they all ultimately operate on a [PermissionReference] without otherwise
     * knowing which concrete entity kind they were called for.
     */
    private fun publishPermissionChanged(entity: PermissionReference<out SharedPermissionEntity>, permission: String) {
        val payload: MessagingPayload = when (entity) {
            is RoleEntity -> RolePermissionChangedPayload(entity.id.value.toString(), permission)
            is GroupEntity -> GroupPermissionChangedPayload(entity.id.value.toString(), permission)
            is PlayerEntity -> PlayerPermissionChangedPayload(entity.id.value.toString(), permission)
            else -> return
        }
        gradeway.messaging.publish(payload)
    }

    /**
     * Publishes a single general "all permissions cleared" [MessagingPayload] for [entity],
     * matching its concrete kind (role, group, or player). Used by bulk-clear code paths instead
     * of publishing one [publishPermissionChanged] per removed permission, since receivers treat
     * any payload as an invalidation signal and re-read current state rather than apply the
     * payload's fields directly (see [MessagingPayload]).
     */
    private fun publishPermissionsCleared(entity: PermissionReference<out SharedPermissionEntity>) {
        val payload: MessagingPayload = when (entity) {
            is RoleEntity -> RolePermissionsClearedPayload(entity.id.value.toString())
            is GroupEntity -> GroupPermissionsClearedPayload(entity.id.value.toString())
            is PlayerEntity -> PlayerPermissionsClearedPayload(entity.id.value.toString())
            else -> return
        }
        gradeway.messaging.publish(payload)
    }

    private fun setEntityPermission(
        actor: Actor,
        entity: PermissionReference<out SharedPermissionEntity>,
        permission: String,
        enabled: Boolean,
        createNewPermission: (PermissionEntity) -> Auditable,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        gradeway.audited<_, PermissionService.SetPermissionError>(
            actor = actor,
            onException = PermissionService.SetPermissionError::Unexpected,
        ) { audit ->
            if (!permission.isPermissionValueValid()) {
                fail(PermissionService.SetPermissionError.InvalidValue)
            }
            val assignEvent = PermissionsAssignEvent(actor, eventSubjectOf(entity), mapOf(permission to enabled))
            transaction(gradeway.database) {
                val existingPermission = entity.permissions.find { it.permission.value == permission }
                if (existingPermission != null) {
                    if (existingPermission !is Entity<*>) {
                        val throwable = Throwable("Entity is not a database Entity")
                        fail(PermissionService.SetPermissionError.Unexpected(throwable))
                    }

                    val isEnabled = existingPermission.isEnabled
                    if (enabled && isEnabled) {
                        fail(PermissionService.SetPermissionError.PermissionAlreadyEnabled)
                    }
                    if (!enabled && !isEnabled) {
                        fail(PermissionService.SetPermissionError.PermissionAlreadyDisabled)
                    }
                    fireCancellable(gradeway, assignEvent, PermissionService.SetPermissionError.Cancelled)

                    try {
                        val before = (existingPermission as? Auditable)?.snapshot()
                        existingPermission.isEnabled = enabled
                        existingPermission.flush()
                        if (existingPermission is Auditable && before != null) {
                            audit.updated(existingPermission, before)
                        }
                        audit.emit(PermissionsAssignedEvent(actor, assignEvent.subject, assignEvent.permissions))

                        publishPermissionChanged(entity, permission)
                    } catch (throwable: Throwable) {
                        fail(PermissionService.SetPermissionError.Unexpected(throwable))
                    }
                    return@transaction
                }

                fireCancellable(gradeway, assignEvent, PermissionService.SetPermissionError.Cancelled)
                try {
                    val permissionEntity = findOrCreatePermissionEntity(actor, audit, permission)
                    audit.created(createNewPermission(permissionEntity))
                    audit.emit(PermissionsAssignedEvent(actor, assignEvent.subject, assignEvent.permissions))

                    publishPermissionChanged(entity, permission)
                } catch (throwable: Throwable) {
                    fail(PermissionService.SetPermissionError.Unexpected(throwable))
                }
            }
        }

    private fun setEntityPermissions(
        actor: Actor,
        entity: PermissionReference<out SharedPermissionEntity>,
        permissions: Map<String, Boolean>,
        createNewPermission: (PermissionEntity, Boolean) -> Auditable,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError> =
        gradeway.audited<_, PermissionService.BulkSetPermissionError>(
            actor = actor,
            onException = PermissionService.BulkSetPermissionError::Unexpected,
        ) { audit ->
            if (!permissions.keys.all { it.isPermissionValueValid() }) {
                fail(PermissionService.BulkSetPermissionError.InvalidValue)
            }
            val subject = eventSubjectOf(entity)
            fireCancellable(
                gradeway,
                PermissionsAssignEvent(actor, subject, permissions),
                PermissionService.BulkSetPermissionError.Cancelled,
            )
            val createdPermissions = try {
                transaction(gradeway.database) {
                    val existingPermissions = entity.permissions
                    val created = mutableListOf<String>()
                    for ((permissionValue, enabled) in permissions) {
                        if (existingPermissions.any { it.permission.value == permissionValue }) continue
                        val permissionEntity = findOrCreatePermissionEntity(actor, audit, permissionValue)
                        audit.created(createNewPermission(permissionEntity, enabled))
                        created += permissionValue
                    }
                    created
                }
            } catch (throwable: Throwable) {
                fail(PermissionService.BulkSetPermissionError.Unexpected(throwable))
            }

            if (createdPermissions.isNotEmpty()) {
                audit.emit(
                    PermissionsAssignedEvent(actor, subject, createdPermissions.associateWith(permissions::getValue))
                )
            }
            createdPermissions.forEach { publishPermissionChanged(entity, it) }
        }

    private fun unsetEntityPermission(
        actor: Actor,
        entity: PermissionReference<out SharedPermissionEntity>,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError> =
        gradeway.audited<_, PermissionService.UnsetPermissionError>(
            actor = actor,
            onException = PermissionService.UnsetPermissionError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val entityPermission = entity.permissions.firstOrNull { it.permission.value == permission }
                if (entityPermission == null) {
                    fail(PermissionService.UnsetPermissionError.PermissionNotFound)
                }
                if (entityPermission !is Entity<*>) {
                    val throwable = Throwable("Entity is not a database Entity")
                    fail(PermissionService.UnsetPermissionError.Unexpected(throwable))
                }
                val subject = eventSubjectOf(entity)
                fireCancellable(
                    gradeway,
                    PermissionsUnassignEvent(actor, subject, listOf(permission)),
                    PermissionService.UnsetPermissionError.Cancelled,
                )
                try {
                    (entityPermission as? Auditable)?.let { audit.deleted(it) }
                    audit.emit(PermissionsUnassignedEvent(actor, subject, listOf(permission)))
                    entityPermission.delete()

                    publishPermissionChanged(entity, permission)
                } catch (throwable: Throwable) {
                    fail(PermissionService.UnsetPermissionError.Unexpected(throwable))
                }
            }
        }

    private fun unsetEntityPermissions(
        actor: Actor,
        entity: PermissionReference<out SharedPermissionEntity>,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError> =
        gradeway.audited<_, PermissionService.BulkUnsetPermissionError>(
            actor = actor,
            onException = PermissionService.BulkUnsetPermissionError::Unexpected,
        ) { audit ->
            val subject = eventSubjectOf(entity)
            fireCancellable(
                gradeway,
                PermissionsUnassignEvent(actor, subject, permissions.toList()),
                PermissionService.BulkUnsetPermissionError.Cancelled,
            )
            val deletedPermissions = try {
                transaction(gradeway.database) {
                    val entityPermissions = entity.permissions.filter { it.permission.value in permissions }
                    entityPermissions.forEach { entityPermissionEntity ->
                        if (entityPermissionEntity is Entity<*>) {
                            (entityPermissionEntity as? Auditable)?.let { audit.deleted(it) }
                            entityPermissionEntity.delete()
                        }
                    }
                    entityPermissions.map { it.permission.value }
                }
            } catch (throwable: Throwable) {
                fail(PermissionService.BulkUnsetPermissionError.Unexpected(throwable))
            }

            if (deletedPermissions.isNotEmpty()) {
                audit.emit(PermissionsUnassignedEvent(actor, subject, deletedPermissions))
            }
            deletedPermissions.forEach { publishPermissionChanged(entity, it) }
        }

    private fun clearEntityPermissions(
        actor: Actor,
        entity: PermissionReference<out SharedPermissionEntity>,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError> =
        gradeway.audited<_, PermissionService.ClearPermissionsError>(
            actor = actor,
            onException = PermissionService.ClearPermissionsError::Unexpected,
        ) { audit ->
            val subject = eventSubjectOf(entity)
            fireCancellable(
                gradeway,
                PermissionsClearEvent(actor, subject),
                PermissionService.ClearPermissionsError.Cancelled,
            )
            transaction(gradeway.database) {
                try {
                    audit.emit(PermissionsClearedEvent(actor, subject, entity.permissions.map { it.permission.value }))
                    entity.permissions.forEach { entityPermissionEntity ->
                        if (entityPermissionEntity is Entity<*>) {
                            (entityPermissionEntity as? Auditable)?.let { audit.deleted(it) }
                            entityPermissionEntity.delete()
                        }
                    }

                    publishPermissionsCleared(entity)
                } catch (throwable: Throwable) {
                    fail(PermissionService.ClearPermissionsError.Unexpected(throwable))
                }
            }
        }
}
