/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity

import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import java.util.*

/**
 * Represents a shared permission entity that associates a specific permission with its state of
 * being allowed or denied. This interface defines the structure for entities that manage
 * permissions in a shared or distributed system context.
 */
interface SharedPermissionEntity {
  /**
   * Represents the unique identifier for a permission in the context of a shared permission entity.
   *
   * This identifier is of type `UUID`, which ensures global uniqueness and serves as a reference to
   * specific permissions within the system. It is a key element in managing permission associations
   * and facilitates integration with the database for querying, updating, or managing
   * permission-related data.
   */
  val permissionId: UUID

  /**
   * Whether the permission is allowed (`true`) or denied (`false`).
   *
   * A denied permission also blocks what is inherited from further away. Remove the entry to leave
   * the permission unset instead.
   */
  var isEnabled: Boolean

  /**
   * Represents the permission entity associated with a shared permission entity.
   *
   * This property provides access to the `PermissionEntity` instance linked to the shared
   * permission entity. It encapsulates details about the permission, including its unique
   * identifier, value, matching strategy, and validation mechanisms. This association enables
   * interaction with the specific permission managed by the shared entity.
   */
  val permission: PermissionEntity
}
