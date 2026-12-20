/*
MIT License
Copyright (c) 2026 GradientTim
*/
@file:UseSerializers(UUIDSerializer::class)

package dev.gradienttim.gradeway.events.role

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.event.PostEvent
import dev.gradienttim.gradeway.serialization.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** Fired after a parent was removed from a role. */
@Serializable
class RoleParentRemovedEvent(
  val actor: Actor,
  val roleId: UUID,
  val parentId: UUID,
) : PostEvent()
