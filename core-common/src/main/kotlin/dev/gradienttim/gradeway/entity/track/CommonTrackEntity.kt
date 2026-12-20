/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.track

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.track.TrackRow
import dev.gradienttim.gradeway.database.models.track.TrackStagesTable
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.trackStageQuery
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonTrackEntity(
  gradeway: CommonGradeway<*>,
  row: TrackRow,
) : CommonEntity<TrackRow>(gradeway, row), TrackEntity {
  override val target: Target
    get() = Target.track(id)

  override val id: UUID
    get() = row.id.value

  override val slug: String
    get() = row.slug

  override val createdAt: Instant
    get() = row.createdAt

  override val updatedAt: Instant
    get() = row.updatedAt

  override val stages: Query<TrackStageEntity>
    get() = gradeway.trackStageQuery(TrackStagesTable.trackId eqId id)

  override fun snapshot(): JsonObject = TrackRow.serialize(row)
}

fun TrackRow.toApi(gradeway: CommonGradeway<*>): CommonTrackEntity =
  CommonTrackEntity(gradeway, this)
