/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.events.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.Event
import dev.gradienttim.gradeway.event.EventSubject
import java.time.Instant

/**
 * Fired before permissions are set on a role, group, or player.
 *
 * @property until When the permissions expire, null if they are permanent.
 */
class PermissionsAssignEvent(
  val actor: Actor,
  val subject: EventSubject,
  val permissions: Map<String, Boolean>,
  val until: Instant? = null,
) : Event<Event.CancelledResult>(CancelledResult.Allow)
