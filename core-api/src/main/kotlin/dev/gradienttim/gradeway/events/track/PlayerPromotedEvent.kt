/*
MIT License
Copyright (c) 2026 GradientTim
*/
@file:UseSerializers(UUIDSerializer::class)

package dev.gradienttim.gradeway.events.track

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.PostEvent
import dev.gradienttim.gradeway.serialization.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** Fired after a player was promoted on a track. */
@Serializable
class PlayerPromotedEvent(
  val actor: Actor,
  val playerId: UUID,
  val trackId: UUID,
  val fromRoleId: UUID?,
  val toRoleId: UUID,
) : PostEvent()
