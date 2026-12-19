/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [PermissionTemplateEntity].
 */
object PermissionTemplateFields : Fields<PermissionTemplateEntity>() {
    /** The unique identifier of the template. */
    @JvmField
    val id: Field.Value<PermissionTemplateEntity, UUID> = field("id")

    /** The name of the template. */
    @JvmField
    val name: Field.Text<PermissionTemplateEntity> = textField("name")

    /** The kind of entity the template can be assigned to. */
    @JvmField
    val assignedTo: Field.Value<PermissionTemplateEntity, PermissionTemplateEntity.AssignedTo> = field("assignedTo")

    /** The time at which the template was created. */
    @JvmField
    val createdAt: Field.Comparable<PermissionTemplateEntity, Instant> = comparableField("createdAt")

    /** The time at which the template was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<PermissionTemplateEntity, Instant> = comparableField("updatedAt")
}
