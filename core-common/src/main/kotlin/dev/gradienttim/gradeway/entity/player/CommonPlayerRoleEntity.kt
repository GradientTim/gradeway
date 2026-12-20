/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.player

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.player.PlayerRoleRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPlayerRoleEntity(
  gradeway: CommonGradeway<*>,
  row: PlayerRoleRow,
) : CommonEntity<PlayerRoleRow>(gradeway, row), PlayerRoleEntity {
  override val target: Target
    get() = Target.playerRole(playerId, roleId)

  override val playerId: UUID
    get() = row.playerId.value

  override val roleId: UUID
    get() = row.roleId.value

  override val untilAt: Instant?
    get() = row.untilAt

  override val pausedAt: Instant?
    get() = row.pausedAt

  override val createdAt: Instant
    get() = row.createdAt

  override val updatedAt: Instant
    get() = row.updatedAt

  override val player: PlayerEntity
    get() = load { player.toApi(gradeway) }

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override fun snapshot(): JsonObject = PlayerRoleRow.serialize(row)
}

fun PlayerRoleRow.toApi(gradeway: CommonGradeway<*>): CommonPlayerRoleEntity =
  CommonPlayerRoleEntity(gradeway, this)
