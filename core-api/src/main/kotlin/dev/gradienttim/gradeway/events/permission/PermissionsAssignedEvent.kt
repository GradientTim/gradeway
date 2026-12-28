/*
MIT License
Copyright (c) 2026 GradientTim
*/
@file:UseSerializers(InstantSerializer::class)

package dev.gradienttim.gradeway.events.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.EventSubject
import dev.gradienttim.gradeway.event.PostEvent
import dev.gradienttim.gradeway.serialization.InstantSerializer
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Fired after permissions were set on a role, group, or player.
 *
 * @property until When the permissions expire, null if they are permanent.
 */
@Serializable
class PermissionsAssignedEvent(
  val actor: Actor,
  val subject: EventSubject,
  val permissions: Map<String, Boolean>,
  val until: Instant? = null,
) : PostEvent()
