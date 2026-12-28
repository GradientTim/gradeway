/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.services.shared.SharedPermissionService

/**
 * Manages the permissions of players.
 *
 * The effective permissions of a player are their own permissions plus those of their templates and
 * every active (not paused, not expired) role, including the groups and parents of each role. The
 * player wins over their roles, roles with a higher effective weight win over lower ones, and all
 * roles win over their parents.
 */
interface PlayerPermissionService : SharedPermissionService<PlayerEntity, PlayerPermissionEntity>
