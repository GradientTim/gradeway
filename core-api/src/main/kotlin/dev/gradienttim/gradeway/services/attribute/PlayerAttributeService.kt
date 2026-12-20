/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.attribute

import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.services.shared.SharedAttributeService

/**
 * Manages the attributes of players.
 *
 * Effective attributes are resolved per key and can be a player's or a role's attribute. Sources
 * are checked in order and the first one that defines the key wins:
 * 1. The player's own attributes.
 * 2. The player's active (not paused, not expired) roles, highest effective weight first.
 * 3. The parents of those roles, level by level, each level highest effective weight first.
 */
interface PlayerAttributeService :
  SharedAttributeService<PlayerEntity, PlayerAttributeEntity, SharedAttributeEntity>
