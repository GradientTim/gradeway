/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.track.TrackStageEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [TrackStageEntity].
 */
object TrackStageFields : Fields<TrackStageEntity>() {
    /** The unique identifier of the stage. */
    @JvmField
    val id: Field.Value<TrackStageEntity, UUID> = field("id")

    /** The identifier of the track. */
    @JvmField
    val trackId: Field.Value<TrackStageEntity, UUID> = field("trackId")

    /** The identifier of the stage's role. */
    @JvmField
    val roleId: Field.Value<TrackStageEntity, UUID> = field("roleId")

    /** The zero-based position of the stage on its track. */
    @JvmField
    val position: Field.Comparable<TrackStageEntity, Int> = comparableField("position")
}
