/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.attribute

import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.services.shared.SharedAttributeService

/**
 * Manages the attributes of roles.
 *
 * Effective attributes are resolved per key. Sources are checked in order and the first one that
 * defines the key wins:
 * 1. The role's own attributes.
 * 2. Its parents, level by level, each level highest effective weight first.
 */
interface RoleAttributeService :
  SharedAttributeService<RoleEntity, RoleAttributeEntity, RoleAttributeEntity>
