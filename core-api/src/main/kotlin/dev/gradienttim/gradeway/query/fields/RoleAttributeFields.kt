/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import net.kyori.adventure.key.Key
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [RoleAttributeEntity].
 */
object RoleAttributeFields : Fields<RoleAttributeEntity>() {
    /** The unique identifier of the attribute. */
    @JvmField
    val id: Field.Value<RoleAttributeEntity, UUID> = field("id")

    /** The identifier of the role. */
    @JvmField
    val roleId: Field.Value<RoleAttributeEntity, UUID> = field("roleId")

    /** The key of the attribute. */
    @JvmField
    val key: Field.Value<RoleAttributeEntity, Key> = field("key")

    /** The time at which the attribute was created. */
    @JvmField
    val createdAt: Field.Comparable<RoleAttributeEntity, Instant> = comparableField("createdAt")

    /** The time at which the attribute was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<RoleAttributeEntity, Instant> = comparableField("updatedAt")
}
