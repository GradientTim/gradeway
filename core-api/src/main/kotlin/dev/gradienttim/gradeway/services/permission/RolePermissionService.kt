/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.services.shared.SharedPermissionService

/**
 * Manages the permissions of roles.
 *
 * The effective permissions of a role are its own enabled permissions plus those of its templates,
 * the groups it belongs to, and its parent roles (recursively).
 */
interface RolePermissionService : SharedPermissionService<RoleEntity, RolePermissionEntity>
