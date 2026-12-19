/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.*
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.query.*
import dev.gradienttim.gradeway.utilities.result.map
import kotlinx.serialization.json.JsonObject
import net.kyori.adventure.key.Key
import java.time.Instant
import java.util.*

class CommonRoleEntity(
    gradeway: CommonGradeway<*>,
    row: RoleRow,
) : CommonEntity<RoleRow>(gradeway, row), RoleEntity {
    override val target: Target get() = Target.role(id)

    override val id: UUID get() = row.id.value
    override val name: String get() = row.name
    override val weight: Int get() = row.weight
    override val isDefault: Boolean get() = row.isDefault
    override val createdAt: Instant get() = row.createdAt
    override val updatedAt: Instant get() = row.updatedAt

    override val groups: Query<RoleGroupEntity>
        get() = gradeway.roleGroupQuery(RoleGroupsTable.roleId eqId id)
    override val attributes: Query<RoleAttributeEntity>
        get() = gradeway.roleAttributeQuery(RoleAttributesTable.roleId eqId id)
    override val permissions: Query<RolePermissionEntity>
        get() = gradeway.rolePermissionQuery(RolePermissionsTable.roleId eqId id)
    override val permissionTemplates: Query<RolePermissionTemplateEntity>
        get() = gradeway.rolePermissionTemplateQuery(RolePermissionTemplatesTable.roleId eqId id)
    override val parents: Query<RoleParentEntity>
        get() = gradeway.roleParentQuery(RoleParentsTable.childId eqId id)
    override val children: Query<RoleParentEntity>
        get() = gradeway.roleParentQuery(RoleParentsTable.parentId eqId id)

    override fun snapshot(): JsonObject = RoleRow.serialize(row)

    override fun setName(actor: Actor, name: String) = gradeway.roles.setName(actor, this, name)
    override fun setWeight(actor: Actor, weight: Int) = gradeway.roles.setWeight(actor, this, weight)

    override fun addGroup(actor: Actor, id: UUID) = gradeway.groups.addRoleToGroup(actor, id, this)
    override fun addGroup(actor: Actor, idOrName: String) = gradeway.groups.addRoleToGroup(actor, idOrName, this)
    override fun addGroup(actor: Actor, entity: GroupEntity) = gradeway.groups.addRoleToGroup(actor, entity, this)

    override fun removeGroup(actor: Actor, id: UUID) = gradeway.groups.removeRoleFromGroup(actor, id, this)
    override fun removeGroup(actor: Actor, idOrName: String) =
        gradeway.groups.removeRoleFromGroup(actor, idOrName, this)

    override fun removeGroup(actor: Actor, entity: GroupEntity) =
        gradeway.groups.removeRoleFromGroup(actor, entity, this)

    override fun <TValue : Any> addAttribute(actor: Actor, attribute: Attribute<TValue>) =
        gradeway.attributes.addRoleAttribute(actor, this, attribute)

    override fun <TValue : Any> updateAttribute(actor: Actor, key: Key, value: TValue) =
        gradeway.attributes.updateRoleAttribute(actor, this, key, value)

    override fun removeAttribute(actor: Actor, key: Key) = gradeway.attributes.removeRoleAttribute(actor, this, key)
    override fun clearAttributes(actor: Actor) = gradeway.attributes.clearRoleAttributes(actor, this)

    override fun hasAttribute(key: Key) = gradeway.attributes.hasRoleAttribute(this, key)
    override fun getAttribute(key: Key) = gradeway.attributes.getRoleAttribute(this, key)

    override fun setPermission(actor: Actor, permission: String, enabled: Boolean) =
        gradeway.permissions.setRolePermission(actor, this, permission, enabled)

    override fun setPermissions(actor: Actor, permissions: Map<String, Boolean>) =
        gradeway.permissions.setRolePermissions(actor, this, permissions)

    override fun unsetPermission(
        actor: Actor,
        permission: String,
    ) = gradeway.permissions.unsetRolePermission(actor, this, permission)

    override fun unsetPermissions(actor: Actor, permissions: Collection<String>) =
        gradeway.permissions.unsetRolePermissions(actor, this, permissions)

    override fun clearPermissions(actor: Actor) = gradeway.permissions.clearRolePermissions(actor, this)

    override fun hasPermission(permission: String) = gradeway.permissions.hasRolePermission(this, permission)
    override fun hasAnyPermissions(permissions: Collection<String>) =
        gradeway.permissions.hasRoleAnyPermissions(this, permissions)

    override fun hasAllPermissions(permissions: Collection<String>) =
        gradeway.permissions.hasRoleAllPermissions(this, permissions)

    override fun linkTemplate(actor: Actor, id: UUID) = gradeway.permissions.linkTemplateToRole(actor, id, this).map { }
    override fun linkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.linkTemplateToRole(actor, entity, this).map { }

    override fun unlinkTemplate(actor: Actor, id: UUID) = gradeway.permissions.unlinkTemplateFromRole(actor, id, this)
    override fun unlinkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.unlinkTemplateFromRole(actor, entity, this)

    override fun applyTemplate(actor: Actor, id: UUID) = gradeway.permissions.applyTemplateToRole(actor, id, this)
    override fun applyTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.applyTemplateToRole(actor, entity, this)

    override fun revokeTemplate(actor: Actor, id: UUID) = gradeway.permissions.revokeTemplateFromRole(actor, id, this)
    override fun revokeTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.revokeTemplateFromRole(actor, entity, this)
}

fun RoleRow.toApi(gradeway: CommonGradeway<*>): CommonRoleEntity = CommonRoleEntity(gradeway, this)
