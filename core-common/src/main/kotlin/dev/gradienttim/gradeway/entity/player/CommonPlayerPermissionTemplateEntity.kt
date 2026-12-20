/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.player

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionTemplateRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPlayerPermissionTemplateEntity(
  gradeway: CommonGradeway<*>,
  row: PlayerPermissionTemplateRow,
) : CommonEntity<PlayerPermissionTemplateRow>(gradeway, row), PlayerPermissionTemplateEntity {
  override val target: Target
    get() = Target.playerPermissionTemplate(playerId, permissionTemplateId)

  override val playerId: UUID
    get() = row.playerId.value

  override val permissionTemplateId: UUID
    get() = row.permissionTemplateId.value

  override val player: PlayerEntity
    get() = load { player.toApi(gradeway) }

  override val permissionTemplate: PermissionTemplateEntity
    get() = load { permissionTemplate.toApi(gradeway) }

  override fun snapshot(): JsonObject = PlayerPermissionTemplateRow.serialize(row)
}

fun PlayerPermissionTemplateRow.toApi(
  gradeway: CommonGradeway<*>,
): CommonPlayerPermissionTemplateEntity = CommonPlayerPermissionTemplateEntity(gradeway, this)
