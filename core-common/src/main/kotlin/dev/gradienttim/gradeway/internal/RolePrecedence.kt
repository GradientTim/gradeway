/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.query.loaded
import java.util.*

/** The roles of a player that are neither paused nor expired. */
internal fun PlayerEntity.activeRoles(gradeway: CommonGradeway<*>): List<RoleEntity> {
  val now = gradeway.now()
  return roles
    .loaded()
    .filter { playerRole ->
      playerRole.pausedAt == null && playerRole.untilAt.let { it == null || it > now }
    }
    .map { it.role }
}

/**
 * Orders [roots] and their ancestors breadth-first: every role of one generation comes before any
 * of its parents, and each generation is split by effective weight (highest first), so roles in the
 * same level are equally important. Roles within a level are sorted by name.
 *
 * A role reachable through several paths keeps only its earliest position, which also stops parent
 * cycles.
 */
internal fun CommonGradeway<*>.roleLevels(roots: List<RoleEntity>): List<List<RoleEntity>> {
  val visited = mutableSetOf<UUID>()
  val levels = mutableListOf<List<RoleEntity>>()
  var generation = roots
  while (generation.isNotEmpty()) {
    val current = generation.filter { visited.add(it.id) }
    levels +=
      current
        .sortedBy { it.name }
        .groupBy { caches.roleEffectiveWeights.get(it.id) }
        .toSortedMap(reverseOrder())
        .values
    generation = current.flatMap { role -> role.parents.loaded().map { it.parent } }
  }
  return levels
}
