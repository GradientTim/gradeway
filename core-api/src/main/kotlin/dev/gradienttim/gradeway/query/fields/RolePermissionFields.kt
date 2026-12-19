/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [RolePermissionEntity].
 */
object RolePermissionFields : Fields<RolePermissionEntity>() {
    /** The identifier of the role. */
    @JvmField
    val roleId: Field.Value<RolePermissionEntity, UUID> = field("roleId")

    /** The identifier of the permission. */
    @JvmField
    val permissionId: Field.Value<RolePermissionEntity, UUID> = field("permissionId")

    /** Whether the permission is enabled. */
    @JvmField
    val isEnabled: Field.Value<RolePermissionEntity, Boolean> = field("isEnabled")
}
