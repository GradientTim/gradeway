/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.player

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPlayerPermissionEntity(
  gradeway: CommonGradeway<*>,
  row: PlayerPermissionRow,
) : CommonEntity<PlayerPermissionRow>(gradeway, row), PlayerPermissionEntity {
  override val target: Target
    get() = Target.playerPermission(playerId, permissionId)

  override val playerId: UUID
    get() = row.playerId.value

  override val permissionId: UUID
    get() = row.permissionId.value

  override var isEnabled: Boolean by row::isEnabled

  override val untilAt: Instant?
    get() = row.untilAt

  override val player: PlayerEntity
    get() = load { player.toApi(gradeway) }

  override val permission: PermissionEntity
    get() = load { permission.toApi(gradeway) }

  override fun snapshot(): JsonObject = PlayerPermissionRow.serialize(row)
}

fun PlayerPermissionRow.toApi(gradeway: CommonGradeway<*>): CommonPlayerPermissionEntity =
  CommonPlayerPermissionEntity(gradeway, this)
