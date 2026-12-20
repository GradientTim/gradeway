/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.track

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.track.TrackStageRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonTrackStageEntity(
  gradeway: CommonGradeway<*>,
  row: TrackStageRow,
) : CommonEntity<TrackStageRow>(gradeway, row), TrackStageEntity {
  override val target: Target
    get() = Target.trackStage(id)

  override val id: UUID
    get() = row.id.value

  override val trackId: UUID
    get() = row.trackId.value

  override val roleId: UUID
    get() = row.roleId.value

  override val position: Int
    get() = row.position

  override val track: TrackEntity
    get() = load { track.toApi(gradeway) }

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override fun snapshot(): JsonObject = TrackStageRow.serialize(row)
}

fun TrackStageRow.toApi(gradeway: CommonGradeway<*>): CommonTrackStageEntity =
  CommonTrackStageEntity(gradeway, this)
