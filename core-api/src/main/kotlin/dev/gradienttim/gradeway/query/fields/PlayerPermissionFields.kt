/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/** The queryable fields of a [PlayerPermissionEntity]. */
object PlayerPermissionFields : Fields<PlayerPermissionEntity>() {
  /** The identifier of the player. */
  @JvmField val playerId: Field.Value<PlayerPermissionEntity, UUID> = field("playerId")

  /** The identifier of the permission. */
  @JvmField val permissionId: Field.Value<PlayerPermissionEntity, UUID> = field("permissionId")

  /** Whether the permission is enabled. */
  @JvmField val isEnabled: Field.Value<PlayerPermissionEntity, Boolean> = field("isEnabled")

  /** The time at which the permission expires, null if it is permanent. */
  @JvmField
  val untilAt: Field.Comparable<PlayerPermissionEntity, Instant> = comparableField("untilAt")
}
