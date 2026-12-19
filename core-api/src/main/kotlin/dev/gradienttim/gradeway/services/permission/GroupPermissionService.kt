/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.services.shared.SharedPermissionService

/**
 * Manages the permissions of groups.
 *
 * The effective permissions of a group are its own enabled permissions plus those of its templates.
 */
interface GroupPermissionService : SharedPermissionService<GroupEntity, GroupPermissionEntity>
