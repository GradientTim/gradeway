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

/** Fired after a stage was removed from a track. */
@Serializable
class TrackStageRemovedEvent(
  val actor: Actor,
  val trackId: UUID,
  val stageId: UUID,
  val roleId: UUID,
) : PostEvent()
