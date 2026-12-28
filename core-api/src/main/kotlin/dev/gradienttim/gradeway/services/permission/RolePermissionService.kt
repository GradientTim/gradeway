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
 * The effective permissions of a role are its own permissions plus those of its templates, the
 * groups it belongs to, and its parent roles (recursively). The role with its templates and groups
 * wins over its parents, and parents with a higher effective weight win over lower ones.
 */
interface RolePermissionService : SharedPermissionService<RoleEntity, RolePermissionEntity>
