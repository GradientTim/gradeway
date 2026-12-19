/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RoleGroupEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [RoleGroupEntity].
 */
object RoleGroupFields : Fields<RoleGroupEntity>() {
    /** The identifier of the role. */
    @JvmField
    val roleId: Field.Value<RoleGroupEntity, UUID> = field("roleId")

    /** The identifier of the group. */
    @JvmField
    val groupId: Field.Value<RoleGroupEntity, UUID> = field("groupId")
}
