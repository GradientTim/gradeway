/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [GroupPermissionEntity].
 */
object GroupPermissionFields : Fields<GroupPermissionEntity>() {
    /** The identifier of the group. */
    @JvmField
    val groupId: Field.Value<GroupPermissionEntity, UUID> = field("groupId")

    /** The identifier of the permission. */
    @JvmField
    val permissionId: Field.Value<GroupPermissionEntity, UUID> = field("permissionId")

    /** Whether the permission is enabled. */
    @JvmField
    val isEnabled: Field.Value<GroupPermissionEntity, Boolean> = field("isEnabled")
}
