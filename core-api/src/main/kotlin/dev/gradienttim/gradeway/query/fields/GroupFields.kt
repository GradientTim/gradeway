/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [GroupEntity].
 */
object GroupFields : Fields<GroupEntity>() {
    /** The unique identifier of the group. */
    @JvmField
    val id: Field.Value<GroupEntity, UUID> = field("id")

    /** The name of the group. */
    @JvmField
    val name: Field.Text<GroupEntity> = textField("name")

    /** The default weight of the group, `-1` if none is set. */
    @JvmField
    val defaultWeight: Field.Comparable<GroupEntity, Int> = comparableField("defaultWeight")

    /** The time at which the group was created. */
    @JvmField
    val createdAt: Field.Comparable<GroupEntity, Instant> = comparableField("createdAt")

    /** The time at which the group was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<GroupEntity, Instant> = comparableField("updatedAt")
}
