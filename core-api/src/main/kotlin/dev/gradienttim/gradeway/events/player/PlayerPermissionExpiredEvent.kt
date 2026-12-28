/*
MIT License
Copyright (c) 2026 GradientTim
*/
@file:UseSerializers(InstantSerializer::class, UUIDSerializer::class)

package dev.gradienttim.gradeway.events.player

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.PostEvent
import dev.gradienttim.gradeway.serialization.InstantSerializer
import dev.gradienttim.gradeway.serialization.UUIDSerializer
import java.time.Instant
import java.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Fired after a temporary permission of a player expired and was removed.
 *
 * @property isEnabled Whether the permission was allowed (`true`) or denied (`false`).
 */
@Serializable
class PlayerPermissionExpiredEvent(
  val actor: Actor,
  val playerId: UUID,
  val permission: String,
  val isEnabled: Boolean,
  val expiredAt: Instant,
) : PostEvent()
