/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import dev.gradienttim.gradeway.entity.SharedPermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import java.time.Instant

/** When this permission expires, null if it is permanent. Only players have temporary ones. */
internal val SharedPermissionEntity.expiresAt: Instant?
  get() = (this as? PlayerPermissionEntity)?.untilAt

internal fun SharedPermissionEntity.isActive(now: Instant): Boolean = expiresAt.let {
  it == null || it > now
}
