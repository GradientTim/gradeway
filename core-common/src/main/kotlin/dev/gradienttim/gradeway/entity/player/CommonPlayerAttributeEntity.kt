/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.player

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.player.PlayerAttributeRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.kyori.adventure.key.Key

class CommonPlayerAttributeEntity(
  gradeway: CommonGradeway<*>,
  row: PlayerAttributeRow,
) : CommonEntity<PlayerAttributeRow>(gradeway, row), PlayerAttributeEntity {
  override val target: Target
    get() = Target.playerAttribute(id)

  override val id: UUID
    get() = row.id.value

  override val playerId: UUID
    get() = row.playerId.value

  override val type: String
    get() = row.type

  override val key: Key
    get() = row.key

  override var value: String by row::value
  override val createdAt: Instant
    get() = row.createdAt

  override val updatedAt: Instant
    get() = row.updatedAt

  override val player: PlayerEntity
    get() = load { player.toApi(gradeway) }

  override val attribute: Attribute<*>
    get() = Attribute.createUnsafe(type, key, value)

  override fun snapshot(): JsonObject = buildJsonObject {
    put("id", id.toString())
    PlayerAttributeRow.serialize(row).forEach { (key, value) -> put(key, value) }
  }
}

fun PlayerAttributeRow.toApi(gradeway: CommonGradeway<*>): CommonPlayerAttributeEntity =
  CommonPlayerAttributeEntity(gradeway, this)
