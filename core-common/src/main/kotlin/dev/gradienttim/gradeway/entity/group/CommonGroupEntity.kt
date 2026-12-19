/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.group

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.group.GroupPermissionsTable
import dev.gradienttim.gradeway.database.models.group.GroupRow
import dev.gradienttim.gradeway.database.models.role.RoleGroupsTable
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.groupPermissionQuery
import dev.gradienttim.gradeway.query.groupPermissionTemplateQuery
import dev.gradienttim.gradeway.query.roleQuery
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.util.*

class CommonGroupEntity(
    gradeway: CommonGradeway<*>,
    row: GroupRow,
) : CommonEntity<GroupRow>(gradeway, row), GroupEntity {
    override val target: Target get() = Target.group(id)

    override val id: UUID get() = row.id.value
    override val name: String get() = row.name
    override var defaultWeight: Int by row::defaultWeight
    override val createdAt: Instant get() = row.createdAt
    override val updatedAt: Instant get() = row.updatedAt

    override val roles: Query<RoleEntity>
        get() = gradeway.roleQuery(
            RolesTable.id inSubQuery RoleGroupsTable
                .select(RoleGroupsTable.roleId)
                .where { RoleGroupsTable.groupId eqId id }
        )
    override val permissions: Query<GroupPermissionEntity>
        get() = gradeway.groupPermissionQuery(GroupPermissionsTable.groupId eqId id)
    override val permissionTemplates: Query<GroupPermissionTemplateEntity>
        get() = gradeway.groupPermissionTemplateQuery(GroupPermissionTemplatesTable.groupId eqId id)

    override fun snapshot(): JsonObject = GroupRow.serialize(row)

    override fun setPermission(actor: Actor, permission: String, enabled: Boolean) =
        gradeway.groupPermissions.setPermission(actor, this, permission, enabled)

    override fun setPermissions(actor: Actor, permissions: Map<String, Boolean>) =
        gradeway.groupPermissions.setPermissions(actor, this, permissions)

    override fun unsetPermission(
        actor: Actor,
        permission: String,
    ) = gradeway.groupPermissions.unsetPermission(actor, this, permission)

    override fun unsetPermissions(actor: Actor, permissions: Collection<String>) =
        gradeway.groupPermissions.unsetPermissions(actor, this, permissions)

    override fun clearPermissions(actor: Actor) = gradeway.groupPermissions.clearPermissions(actor, this)

    override fun hasPermission(permission: String) = gradeway.groupPermissions.hasPermission(this, permission)
    override fun hasAnyPermissions(permissions: Collection<String>) =
        gradeway.groupPermissions.hasAnyPermissions(this, permissions)

    override fun hasAllPermissions(permissions: Collection<String>) =
        gradeway.groupPermissions.hasAllPermissions(this, permissions)

    override fun linkTemplate(actor: Actor, id: UUID) = gradeway.templates.linkTemplateToGroup(actor, id, this)
    override fun linkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.templates.linkTemplateToGroup(actor, entity, this)

    override fun unlinkTemplate(actor: Actor, id: UUID) = gradeway.templates.unlinkTemplateFromGroup(actor, id, this)
    override fun unlinkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.templates.unlinkTemplateFromGroup(actor, entity, this)

    override fun applyTemplate(actor: Actor, id: UUID) = gradeway.templates.applyTemplateToGroup(actor, id, this)
    override fun applyTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.templates.applyTemplateToGroup(actor, entity, this)

    override fun revokeTemplate(actor: Actor, id: UUID) = gradeway.templates.revokeTemplateFromGroup(actor, id, this)
    override fun revokeTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.templates.revokeTemplateFromGroup(actor, entity, this)
}

fun GroupRow.toApi(gradeway: CommonGradeway<*>): CommonGroupEntity = CommonGroupEntity(gradeway, this)
