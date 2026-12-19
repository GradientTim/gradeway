/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [PermissionEntity].
 */
object PermissionFields : Fields<PermissionEntity>() {
    /** The unique identifier of the permission. */
    @JvmField
    val id: Field.Value<PermissionEntity, UUID> = field("id")

    /** The value of the permission. */
    @JvmField
    val value: Field.Text<PermissionEntity> = textField("value")

    /** The way the value is matched. */
    @JvmField
    val type: Field.Value<PermissionEntity, PermissionEntity.Type> = field("type")
}
