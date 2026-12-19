/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RolePermissionTemplateEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [RolePermissionTemplateEntity].
 */
object RolePermissionTemplateFields : Fields<RolePermissionTemplateEntity>() {
    /** The identifier of the role. */
    @JvmField
    val roleId: Field.Value<RolePermissionTemplateEntity, UUID> = field("roleId")

    /** The identifier of the permission template. */
    @JvmField
    val permissionTemplateId: Field.Value<RolePermissionTemplateEntity, UUID> = field("permissionTemplateId")
}
