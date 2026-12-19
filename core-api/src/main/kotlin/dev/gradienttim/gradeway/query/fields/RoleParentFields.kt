/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RoleParentEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [RoleParentEntity].
 */
object RoleParentFields : Fields<RoleParentEntity>() {
    /** The identifier of the parent role. */
    @JvmField
    val parentId: Field.Value<RoleParentEntity, UUID> = field("parentId")

    /** The identifier of the child role. */
    @JvmField
    val childId: Field.Value<RoleParentEntity, UUID> = field("childId")
}
