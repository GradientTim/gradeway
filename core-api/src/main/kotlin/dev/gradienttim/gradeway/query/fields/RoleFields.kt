/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [RoleEntity].
 */
object RoleFields : Fields<RoleEntity>() {
    /** The unique identifier of the role. */
    @JvmField
    val id: Field.Value<RoleEntity, UUID> = field("id")

    /** The name of the role. */
    @JvmField
    val name: Field.Text<RoleEntity> = textField("name")

    /** The configured weight of the role, `-1` if it is derived from the role's groups. */
    @JvmField
    val weight: Field.Comparable<RoleEntity, Int> = comparableField("weight")

    /** Whether the role is a default role. */
    @JvmField
    val isDefault: Field.Value<RoleEntity, Boolean> = field("isDefault")

    /** The time at which the role was created. */
    @JvmField
    val createdAt: Field.Comparable<RoleEntity, Instant> = comparableField("createdAt")

    /** The time at which the role was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<RoleEntity, Instant> = comparableField("updatedAt")
}
