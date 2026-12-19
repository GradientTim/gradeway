/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.group.GroupPermissionTemplateEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [GroupPermissionTemplateEntity].
 */
object GroupPermissionTemplateFields : Fields<GroupPermissionTemplateEntity>() {
    /** The identifier of the group. */
    @JvmField
    val groupId: Field.Value<GroupPermissionTemplateEntity, UUID> = field("groupId")

    /** The identifier of the permission template. */
    @JvmField
    val permissionTemplateId: Field.Value<GroupPermissionTemplateEntity, UUID> = field("permissionTemplateId")
}
