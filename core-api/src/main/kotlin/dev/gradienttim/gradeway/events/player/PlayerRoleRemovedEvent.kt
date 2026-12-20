/*
MIT License
Copyright (c) 2026 GradientTim
*/
@file:UseSerializers(UUIDSerializer::class)

package dev.gradienttim.gradeway.events.player

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.PostEvent
import dev.gradienttim.gradeway.serialization.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** Fired after a role was removed from a player. */
@Serializable
class PlayerRoleRemovedEvent(
  val actor: Actor,
  val playerId: UUID,
  val roleId: UUID,
) : PostEvent()
