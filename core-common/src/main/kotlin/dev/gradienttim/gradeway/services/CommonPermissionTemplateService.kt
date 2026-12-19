/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplateRow
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.group.GroupsTable
import dev.gradienttim.gradeway.database.models.permission.*
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.database.models.role.RolePermissionTemplateRow
import dev.gradienttim.gradeway.database.models.role.RolePermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.toApi
import dev.gradienttim.gradeway.entity.permission.*
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionTemplateEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.template.*
import dev.gradienttim.gradeway.extensions.*
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.query.permissionTemplateQuery
import dev.gradienttim.gradeway.services.PermissionTemplateService.*
import dev.gradienttim.gradeway.spec.TemplateCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*

@Suppress("LargeClass", "TooManyFunctions")
class CommonPermissionTemplateService(
    private val gradeway: CommonGradeway<*>,
) : PermissionTemplateService {
    override fun query(): Query<PermissionTemplateEntity> = gradeway.permissionTemplateQuery()

    override fun createTemplate(
        actor: Actor,
        name: String,
        builder: TemplateCreateSpec.() -> Unit,
    ): GradewayResult<PermissionTemplateEntity, CreateTemplateError> =
        gradeway.audited<_, CreateTemplateError>(
            actor = actor,
            onException = CreateTemplateError::Unexpected,
        ) { audit ->
            val spec = TemplateCreateSpec(name).apply(builder)
            fireCancellable(gradeway, TemplateCreateEvent(actor, spec), CreateTemplateError.Cancelled)
            if (!spec.name.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
                fail(CreateTemplateError.InvalidName)
            }

            transaction(gradeway.database) {
                PermissionTemplateRow.new {
                    this.name = spec.name
                    this.assignedTo = spec.assignedTo
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(TemplateCreatedEvent(actor, it.id, it.name, it.assignedTo))
                }
            }
        }

    override fun deleteTemplate(
        actor: Actor,
        id: UUID,
    ): GradewayResult<PermissionTemplateEntity, DeleteTemplateError> =
        gradeway.audited<_, DeleteTemplateError>(
            actor = actor,
            onException = DeleteTemplateError::Unexpected,
        ) { audit ->
            val entity = findTemplateById(id) as? CommonPermissionTemplateEntity
                ?: fail(DeleteTemplateError.EntityNotFound)
            fireCancellable(
                gradeway,
                TemplateDeleteEvent(actor, entity),
                DeleteTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entity)
                audit.emit(TemplateDeletedEvent(actor, entity.id, entity.name))
                entity.row.delete()
                entity
            }
        }

    override fun setTemplateName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Boolean, SetNameTemplateError> =
        resulted<_, SetNameTemplateError>(SetNameTemplateError::Unexpected) {
            val entity = findTemplateById(id) ?: fail(SetNameTemplateError.EntityNotFound)
            setTemplateName(actor, entity, name).bind()
        }

    override fun setTemplateName(
        actor: Actor,
        entity: PermissionTemplateEntity,
        name: String,
    ): GradewayResult<Boolean, SetNameTemplateError> =
        gradeway.audited<_, SetNameTemplateError>(
            actor = actor,
            onException = SetNameTemplateError::Unexpected,
        ) { audit ->
            if (entity !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(SetNameTemplateError.Unexpected(throwable))
            }

            if (!name.isNameValid(TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH)) {
                fail(SetNameTemplateError.InvalidName)
            }

            if (entity.name == name) {
                fail(SetNameTemplateError.NameAlreadySet)
            }
            fireCancellable(
                gradeway,
                TemplateRenameEvent(actor, entity, name),
                SetNameTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(TemplateRenamedEvent(actor, entity.id, entity.name, name))
                entity.row.name = name
                val flushed = entity.row.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setTemplateName(
        actor: Actor,
        idOrName: String,
        name: String,
    ): GradewayResult<Boolean, SetNameTemplateError> =
        resulted<_, SetNameTemplateError>(SetNameTemplateError::Unexpected) {
            val entity = findTemplateByIdOrName(idOrName) ?: fail(SetNameTemplateError.EntityNotFound)
            setTemplateName(actor, entity, name).bind()
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        id: UUID,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, SetAssignedToTemplateError> =
        resulted<_, SetAssignedToTemplateError>(
            onException = SetAssignedToTemplateError::Unexpected,
        ) {
            val entity = findTemplateById(id) ?: fail(SetAssignedToTemplateError.EntityNotFound)
            setTemplateAssignedTo(actor, entity, assignedTo).bind()
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        entity: PermissionTemplateEntity,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, SetAssignedToTemplateError> =
        gradeway.audited<_, SetAssignedToTemplateError>(
            actor = actor,
            onException = SetAssignedToTemplateError::Unexpected,
        ) { audit ->
            if (entity !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(SetAssignedToTemplateError.Unexpected(throwable))
            }

            if (entity.assignedTo == assignedTo) {
                fail(SetAssignedToTemplateError.AlreadyAssignedTo)
            }
            fireCancellable(
                gradeway,
                TemplateAssignedToChangeEvent(actor, entity, assignedTo),
                SetAssignedToTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(TemplateAssignedToChangedEvent(actor, entity.id, entity.assignedTo, assignedTo))
                entity.row.assignedTo = assignedTo
                val flushed = entity.row.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setTemplateAssignedTo(
        actor: Actor,
        idOrName: String,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, SetAssignedToTemplateError> =
        resulted<_, SetAssignedToTemplateError>(
            onException = SetAssignedToTemplateError::Unexpected,
        ) {
            val entity = findTemplateByIdOrName(idOrName)
                ?: fail(SetAssignedToTemplateError.EntityNotFound)
            setTemplateAssignedTo(actor, entity, assignedTo).bind()
        }

    override fun findTemplateById(id: UUID): PermissionTemplateEntity? {
        return try {
            transaction(gradeway.database) {
                PermissionTemplateRow.findById(id)?.toApi(gradeway)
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
                PermissionTemplateRow.find { PermissionTemplatesTable.name eq name }
                    .limit(1)
                    .firstOrNull()
                    ?.toApi(gradeway)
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
                PermissionTemplateRow.find {
                    (PermissionTemplatesTable.id eqUuidStr value) or (PermissionTemplatesTable.name eq value)
                }.limit(1).firstOrNull()?.toApi(gradeway)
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
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        resulted<_, AddPermissionToTemplateError>(
            onException = AddPermissionToTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(AddPermissionToTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(AddPermissionToTemplateError.TargetNotFound)
            addPermissionToTemplate(actor, template, permission).bind()
        }

    override fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, AddPermissionToTemplateError> =
        gradeway.audited<_, AddPermissionToTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    AddPermissionToTemplateError.PermissionAlreadyExists
                } else {
                    AddPermissionToTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            fireCancellable(
                gradeway,
                TemplatePermissionAddEvent(actor, template, permission),
                AddPermissionToTemplateError.Cancelled,
            )
            transaction(gradeway.database) {
                PermissionTemplatePermissionRow.new {
                    this.templateId = EntityID(template.id, PermissionTemplatesTable)
                    this.permissionId = EntityID(permission.id, PermissionsTable)
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(
                        TemplatePermissionAddedEvent(
                            actor,
                            template.id,
                            permission.id,
                            permission.value,
                        )
                    )
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePermissionChangedPayload(
                    template.id.toString(),
                    permission.id.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionId: UUID,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionById(permissionId)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template =
                findTemplateById(templateId) ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        resulted<_, RemovePermissionFromTemplateError>(
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RemovePermissionFromTemplateError.EntityNotFound)
            val permission = gradeway.permissions.findPermissionByIdOrValue(permissionIdOrValue)
                ?: fail(RemovePermissionFromTemplateError.TargetNotFound)
            removePermissionFromTemplate(actor, template, permission).bind()
        }

    override fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<Unit, RemovePermissionFromTemplateError> =
        gradeway.audited<_, RemovePermissionFromTemplateError>(
            actor = actor,
            onException = RemovePermissionFromTemplateError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val templatePermission = template.permissions.loaded().find { it.permissionId == permission.id }
                if (templatePermission == null) {
                    fail(RemovePermissionFromTemplateError.PermissionNotExists)
                }

                if (templatePermission !is CommonPermissionTemplatePermissionEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPermissionTemplatePermissionEntity")
                    fail(RemovePermissionFromTemplateError.Unexpected(throwable))
                }

                fireCancellable(
                    gradeway,
                    TemplatePermissionRemoveEvent(actor, template, permission),
                    RemovePermissionFromTemplateError.Cancelled,
                )
                try {
                    audit.deleted(templatePermission)
                    audit.emit(
                        TemplatePermissionRemovedEvent(actor, template.id, permission.id, permission.value)
                    )
                    templatePermission.row.delete()
                } catch (throwable: Throwable) {
                    fail(RemovePermissionFromTemplateError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePermissionChangedPayload(
                    template.id.toString(),
                    permission.id.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        templateId: UUID,
    ): GradewayResult<Unit, ClearPermissionsFromTemplateError> =
        resulted<_, ClearPermissionsFromTemplateError>(
            onException = ClearPermissionsFromTemplateError::Unexpected,
        ) {
            val template = findTemplateById(templateId)
                ?: fail(ClearPermissionsFromTemplateError.EntityNotFound)
            clearPermissionsFromTemplate(actor, template).bind()
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
    ): GradewayResult<Unit, ClearPermissionsFromTemplateError> =
        gradeway.audited<_, ClearPermissionsFromTemplateError>(
            actor = actor,
            onException = ClearPermissionsFromTemplateError::Unexpected,
        ) { audit ->
            fireCancellable(
                gradeway,
                TemplatePermissionsClearEvent(actor, template),
                ClearPermissionsFromTemplateError.Cancelled,
            )
            transaction(gradeway.database) {
                try {
                    audit.emit(TemplatePermissionsClearedEvent(actor, template.id))
                    template.permissions.loaded().filterIsInstance<CommonPermissionTemplatePermissionEntity>().forEach {
                        audit.deleted(it)
                        it.row.delete()
                    }

                    gradeway.messaging.publish(
                        PermissionTemplatePermissionsClearedPayload(template.id.toString())
                    )
                } catch (throwable: Throwable) {
                    fail(ClearPermissionsFromTemplateError.Unexpected(throwable))
                }
            }
        }

    override fun clearPermissionsFromTemplate(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, ClearPermissionsFromTemplateError> =
        resulted<_, ClearPermissionsFromTemplateError>(
            onException = ClearPermissionsFromTemplateError::Unexpected,
        ) {
            val template = findTemplateByIdOrName(idOrName)
                ?: fail(ClearPermissionsFromTemplateError.EntityNotFound)
            clearPermissionsFromTemplate(actor, template).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId) ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId) ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        gradeway.audited<_, LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    LinkTemplateError.AlreadyLinked
                } else {
                    LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForRole) {
                fail(LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                RolePermissionTemplateRow.new {
                    this.roleId = EntityID(role.id, RolesTable)
                    this.permissionTemplateId = EntityID(template.id, PermissionTemplatesTable)
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateRoleLinkChangedPayload(
                    template.id.toString(),
                    role.id.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, roleId).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateId, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        gradeway.audited<_, UnlinkTemplateError>(
            actor = actor,
            onException = UnlinkTemplateError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val entityTemplateEntity = RolePermissionTemplateRow.find {
                    (RolePermissionTemplatesTable.roleId eq role.id) and
                            (RolePermissionTemplatesTable.permissionTemplateId eq template.id)
                }.limit(1).firstOrNull()?.toApi(gradeway)

                if (entityTemplateEntity == null) {
                    fail(UnlinkTemplateError.NotLinked)
                }
                val subject = eventSubjectOf(role)
                fireCancellable(
                    gradeway,
                    TemplateUnlinkEvent(actor, template, subject),
                    UnlinkTemplateError.Cancelled,
                )

                try {
                    audit.deleted(entityTemplateEntity)
                    audit.emit(TemplateUnlinkedEvent(actor, template.id, subject))
                    entityTemplateEntity.row.delete()

                    gradeway.messaging.publish(
                        PermissionTemplateRoleLinkChangedPayload(
                            template.id.toString(),
                            role.id.toString(),
                            MessagingAction.DELETED
                        )
                    )
                } catch (throwable: Throwable) {
                    fail(UnlinkTemplateError.Unexpected(throwable))
                }
            }
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleId).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateId, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        gradeway.audited<_, ApplyTemplateError>(
            actor = actor,
            onException = ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForRole) {
                fail(ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .associate { it.value to true }

                gradeway.rolePermissions.setPermissions(actor, role, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, roleId).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToRole(actor, templateEntity, role).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateId, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, template, roleEntity).bind()
        }

    override fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToRole(actor, templateEntity, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findById(roleId)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        gradeway.audited<_, RevokeTemplateError>(
            actor = actor,
            onException = RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(role)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .map { it.value }

                gradeway.rolePermissions.unsetPermissions(actor, role, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleId).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromRole(actor, templateEntity, role).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateId, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, template, roleEntity).bind()
        }

    override fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            val roleEntity = gradeway.roles.findByIdOrName(roleIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromRole(actor, templateEntity, roleEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findById(playerId)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findById(playerId)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        gradeway.audited<_, LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    LinkTemplateError.AlreadyLinked
                } else {
                    LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForPlayer) {
                fail(LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                PlayerPermissionTemplateRow.new {
                    this.playerId = EntityID(player.id, PlayersTable)
                    this.permissionTemplateId = EntityID(template.id, PermissionTemplatesTable)
                }.toApi(gradeway).let {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePlayerLinkChangedPayload(
                    template.id.toString(),
                    player.id.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerId).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateId, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(UnlinkTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        gradeway.audited<_, UnlinkTemplateError>(
            actor = actor,
            onException = UnlinkTemplateError::Unexpected,
        ) { audit ->
            val entityTemplateEntity = PlayerPermissionTemplateRow.find {
                (PlayerPermissionTemplatesTable.playerId eq player.id) and
                        (PlayerPermissionTemplatesTable.permissionTemplateId eq template.id)
            }.limit(1).firstOrNull()?.toApi(gradeway)

            if (entityTemplateEntity == null) {
                fail(UnlinkTemplateError.NotLinked)
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateUnlinkEvent(actor, template, subject),
                UnlinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entityTemplateEntity)
                audit.emit(TemplateUnlinkedEvent(actor, template.id, subject))
                entityTemplateEntity.row.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplatePlayerLinkChangedPayload(
                    template.id.toString(),
                    player.id.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, playerId).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, player).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, templateId, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, template, playerEntity).bind()
        }

    override fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(ApplyTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        gradeway.audited<_, ApplyTemplateError>(
            actor = actor,
            onException = ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForPlayer) {
                fail(ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .associate { it.value to true }

                gradeway.playerPermissions.setPermissions(actor, player, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, templateEntity, playerId).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToPlayer(actor, templateEntity, player).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, templateId, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, template, playerEntity).bind()
        }

    override fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            val player = gradeway.players.findById(playerId)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        gradeway.audited<_, RevokeTemplateError>(
            actor = actor,
            onException = RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(player)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .map { it.value }

                gradeway.playerPermissions.unsetPermissions(actor, player, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, playerId).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, player).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, templateId, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, template, playerEntity).bind()
        }

    override fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            val playerEntity = gradeway.players.findByIdOrName(playerIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromPlayer(actor, templateEntity, playerEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findById(groupId)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateById(templateId)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findById(groupId)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        gradeway.audited<_, LinkTemplateError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    LinkTemplateError.AlreadyLinked
                } else {
                    LinkTemplateError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!template.assignedTo.allowForGroup) {
                fail(LinkTemplateError.WrongAssignedTo)
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateLinkEvent(actor, template, subject),
                LinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                GroupPermissionTemplateRow.new {
                    this.groupId = EntityID(group.id, GroupsTable)
                    this.permissionTemplateId = EntityID(template.id, PermissionTemplatesTable)
                }.toApi(gradeway).let {
                    audit.created(it)
                    audit.emit(TemplateLinkedEvent(actor, template.id, subject))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateGroupLinkChangedPayload(
                    template.id.toString(),
                    group.id.toString(),
                    MessagingAction.CREATED
                )
            )
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, groupId).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            linkTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateId, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, LinkTemplateError> =
        resulted<_, LinkTemplateError>(LinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(LinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(LinkTemplateError.TargetNotFound)
            linkTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(UnlinkTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        gradeway.audited<_, UnlinkTemplateError>(
            actor = actor,
            onException = UnlinkTemplateError::Unexpected,
        ) { audit ->
            val entityTemplateEntity = GroupPermissionTemplateRow.find {
                (GroupPermissionTemplatesTable.groupId eq group.id) and
                        (GroupPermissionTemplatesTable.permissionTemplateId eq template.id)
            }.limit(1).firstOrNull()?.toApi(gradeway)

            if (entityTemplateEntity == null) {
                fail(UnlinkTemplateError.NotLinked)
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateUnlinkEvent(actor, template, subject),
                UnlinkTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                audit.deleted(entityTemplateEntity)
                audit.emit(TemplateUnlinkedEvent(actor, template.id, subject))
                entityTemplateEntity.row.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PermissionTemplateGroupLinkChangedPayload(
                    template.id.toString(),
                    group.id.toString(),
                    MessagingAction.DELETED
                )
            )
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, groupId).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, group).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, templateId, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, template, groupEntity).bind()
        }

    override fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, UnlinkTemplateError> =
        resulted<_, UnlinkTemplateError>(UnlinkTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(UnlinkTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(UnlinkTemplateError.TargetNotFound)
            unlinkTemplateFromGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(ApplyTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        gradeway.audited<_, ApplyTemplateError>(
            actor = actor,
            onException = ApplyTemplateError::Unexpected,
        ) { audit ->
            if (!template.assignedTo.allowForGroup) {
                fail(ApplyTemplateError.WrongAssignedTo)
            }

            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(ApplyTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateApplyEvent(actor, template, subject),
                ApplyTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .associate { it.value to true }

                gradeway.groupPermissions.setPermissions(actor, group, permissions).isSuccess.also { applied ->
                    if (applied) {
                        audit.emit(TemplateAppliedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, templateEntity, groupId).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            applyTemplateToGroup(actor, templateEntity, group).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, templateId, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, template, groupEntity).bind()
        }

    override fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, ApplyTemplateError> =
        resulted<_, ApplyTemplateError>(ApplyTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(ApplyTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(ApplyTemplateError.TargetNotFound)
            applyTemplateToGroup(actor, templateEntity, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            val group = gradeway.groups.findById(groupId) ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val template = findTemplateById(templateId) ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val group = gradeway.groups.findById(groupId) ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        gradeway.audited<_, RevokeTemplateError>(
            actor = actor,
            onException = RevokeTemplateError::Unexpected,
        ) { audit ->
            if (template !is CommonPermissionTemplateEntity) {
                val throwable = Throwable("Entity is not a type of CommonPermissionTemplateEntity")
                fail(RevokeTemplateError.Unexpected(throwable))
            }
            val subject = eventSubjectOf(group)
            fireCancellable(
                gradeway,
                TemplateRevokeEvent(actor, template, subject),
                RevokeTemplateError.Cancelled,
            )

            transaction(gradeway.database) {
                val permissions = template.permissions.loaded()
                    .map { it.permission }
                    .map { it.value }

                gradeway.groupPermissions.unsetPermissions(actor, group, permissions).isSuccess.also { revoked ->
                    if (revoked) {
                        audit.emit(TemplateRevokedEvent(actor, template.id, subject))
                    }
                }
            }
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateByIdOrName(templateIdOrName) ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, templateEntity, groupId).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity =
                findTemplateByIdOrName(templateIdOrName) ?: fail(RevokeTemplateError.TemplateNotFound)
            revokeTemplateFromGroup(actor, templateEntity, group).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val groupEntity =
                gradeway.groups.findByIdOrName(groupIdOrName)
                    ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, templateId, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val groupEntity =
                gradeway.groups.findByIdOrName(groupIdOrName)
                    ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, template, groupEntity).bind()
        }

    override fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, RevokeTemplateError> =
        resulted<_, RevokeTemplateError>(RevokeTemplateError::Unexpected) {
            val templateEntity = findTemplateByIdOrName(templateIdOrName)
                ?: fail(RevokeTemplateError.TemplateNotFound)
            val groupEntity = gradeway.groups.findByIdOrName(groupIdOrName)
                ?: fail(RevokeTemplateError.TargetNotFound)
            revokeTemplateFromGroup(actor, templateEntity, groupEntity).bind()
        }
}
