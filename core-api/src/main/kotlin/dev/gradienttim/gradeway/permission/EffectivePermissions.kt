/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.permission

import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import java.time.Instant
import java.util.*

/**
 * Everything that allows or denies permissions for an entity, including what it inherits.
 *
 * @property levels The entries grouped by how close they are to the entity, closest first. The
 *   first level with an entry matching a permission decides about it.
 * @property validUntil When the first temporary permission in [levels] expires, null if there is
 *   none. The permissions have to be resolved again after that.
 */
class EffectivePermissions
@JvmOverloads
constructor(val levels: List<Level>, val validUntil: Instant? = null) {
  /**
   * The allowed permission nodes that aren't overridden by a denied one.
   *
   * A node matching several permissions stays in here even if some of them are denied, so use
   * [getState] to check a permission.
   */
  val allowed: Set<PermissionEntity> by lazy {
    val deniedIds = mutableSetOf<UUID>()
    levels
      .flatMap { level ->
        deniedIds += level.denied.map { it.id }
        level.allowed.filter { it.id !in deniedIds }
      }
      .filter {
        it.type != PermissionEntity.Type.EQUALS || getState(it.value) == PermissionState.ALLOWED
      }
      .toSet()
  }

  /**
   * The denied permission nodes that aren't overridden by an allowed one.
   *
   * Like with [allowed], a node matching several permissions stays in here even if some of them are
   * allowed.
   */
  val denied: Set<PermissionEntity> by lazy {
    val allowedIds = mutableSetOf<UUID>()
    levels
      .flatMap { level ->
        val remaining = level.denied.filter { it.id !in allowedIds }
        allowedIds += level.allowed.map { it.id }
        remaining
      }
      .filter {
        it.type != PermissionEntity.Type.EQUALS || getState(it.value) == PermissionState.DENIED
      }
      .toSet()
  }

  fun getState(permission: String): PermissionState =
    levels.firstNotNullOfOrNull { level ->
      level.getState(permission).takeIf { it != PermissionState.NOT_SET }
    } ?: PermissionState.NOT_SET

  /** Entries that are equally close to the entity. A denied entry wins over an allowed one. */
  class Level(val allowed: Set<PermissionEntity>, val denied: Set<PermissionEntity>) {
    fun getState(permission: String): PermissionState =
      when {
        denied.any { it.validatePermission(permission) } -> PermissionState.DENIED
        allowed.any { it.validatePermission(permission) } -> PermissionState.ALLOWED
        else -> PermissionState.NOT_SET
      }
  }
}
