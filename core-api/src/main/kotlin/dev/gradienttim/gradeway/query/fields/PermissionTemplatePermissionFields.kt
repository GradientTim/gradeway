/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.permission.PermissionTemplatePermissionEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [PermissionTemplatePermissionEntity].
 */
object PermissionTemplatePermissionFields : Fields<PermissionTemplatePermissionEntity>() {
    /** The identifier of the template. */
    @JvmField
    val templateId: Field.Value<PermissionTemplatePermissionEntity, UUID> = field("templateId")

    /** The identifier of the permission. */
    @JvmField
    val permissionId: Field.Value<PermissionTemplatePermissionEntity, UUID> = field("permissionId")
}
