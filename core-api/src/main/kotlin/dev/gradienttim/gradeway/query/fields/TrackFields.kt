/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.track.TrackEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [TrackEntity].
 */
object TrackFields : Fields<TrackEntity>() {
    /** The unique identifier of the track. */
    @JvmField
    val id: Field.Value<TrackEntity, UUID> = field("id")

    /** The slug of the track. */
    @JvmField
    val slug: Field.Text<TrackEntity> = textField("slug")

    /** The time at which the track was created. */
    @JvmField
    val createdAt: Field.Comparable<TrackEntity, Instant> = comparableField("createdAt")

    /** The time at which the track was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<TrackEntity, Instant> = comparableField("updatedAt")
}
