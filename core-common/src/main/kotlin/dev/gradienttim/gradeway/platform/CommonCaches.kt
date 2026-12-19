/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.platform

import com.github.benmanes.caffeine.cache.Caffeine
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.constants.CacheConstants
import dev.gradienttim.gradeway.database.models.group.GroupRow
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.database.models.player.PlayerRow
import dev.gradienttim.gradeway.database.models.role.RoleRow
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.entity.group.toApi
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.AttributeReference
import dev.gradienttim.gradeway.utilities.result.onFailure
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*
import java.util.concurrent.TimeUnit

class CommonCaches(val gradeway: CommonGradeway<*>) : Caches {
    override val suggestions = CommonSuggestionIndex(gradeway)

    override val roles = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, RoleEntity> { id ->
            transaction(gradeway.database) {
                RoleRow.findById(id)?.toApi(gradeway) as RoleEntity
            }
        }

    override val groups = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, GroupEntity> { id ->
            transaction(gradeway.database) {
                GroupRow.findById(id)?.toApi(gradeway) as GroupEntity
            }
        }

    override val players = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, PlayerEntity> { id ->
            transaction(gradeway.database) {
                PlayerRow.findById(id)?.toApi(gradeway) as PlayerEntity
            }
        }

    override val permissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, PermissionEntity> { id ->
            transaction(gradeway.database) {
                PermissionRow.findById(id)?.toApi(gradeway) as PermissionEntity
            }
        }

    override val rolePermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<RolePermissionEntity>> { id ->
            gradeway.permissions.getRolePermissions(id)
        }

    override val groupPermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<GroupPermissionEntity>> { id ->
            gradeway.permissions.getGroupPermissions(id)
        }

    override val playerPermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<PlayerPermissionEntity>> { id ->
            gradeway.permissions.getPlayerPermissions(id)
        }

    override val roleEffectiveWeights = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Int> { id ->
            transaction(gradeway.database) {
                resolveEffectiveRoleWeight(roles.get(id))
            }
        }

    override val playerEffectiveWeights = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Int> { id ->
            transaction(gradeway.database) {
                resolveEffectivePlayerWeight(players.get(id))
            }
        }

    override val roleEffectivePermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<PermissionEntity>> { id ->
            transaction(gradeway.database) {
                resolveEffectiveRolePermissions(roles.get(id))
            }
        }

    override val groupEffectivePermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<PermissionEntity>> { id ->
            transaction(gradeway.database) {
                resolveEffectiveGroupPermissions(groups.get(id))
            }
        }

    override val playerEffectivePermissions = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Set<PermissionEntity>> { id ->
            transaction(gradeway.database) {
                resolveEffectivePlayerPermissions(players.get(id))
            }
        }

    override val roleEffectiveAttributes = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Map<Key, RoleAttributeEntity>> { id ->
            transaction(gradeway.database) {
                resolveEffectiveAttributes(rolesInPrecedenceOrder(listOf(roles.get(id))))
            }
        }

    override val playerEffectiveAttributes = Caffeine.newBuilder()
        .maximumSize(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_MAX_SIZE)
        .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_WRITE_DURATION, TimeUnit.MINUTES)
        .build<UUID, Map<Key, SharedAttributeEntity>> { id ->
            transaction(gradeway.database) {
                val player = players.get(id)
                val activeRoles = player.roles.loaded()
                    .filter { it.pausedAt == null && (it.untilAt == null || it.untilAt!! > gradeway.now()) }
                    .map { it.role }
                resolveEffectiveAttributes(listOf(player) + rolesInPrecedenceOrder(activeRoles))
            }
        }

    private fun resolveEffectiveRoleWeight(role: RoleEntity): Int {
        if (role.weight != UNSET_WEIGHT) {
            return role.weight
        }

        val groupWeight = role.groups.loaded()
            .mapNotNull { roleGroupEntity ->
                roleGroupEntity.group.defaultWeight.takeIf { it != UNSET_WEIGHT }
            }
            .maxOrNull()

        return groupWeight ?: DEFAULT_WEIGHT
    }

    private fun resolveEffectivePlayerWeight(player: PlayerEntity): Int {
        if (player.weight != UNSET_WEIGHT) {
            return player.weight
        }

        val activeRoleWeight = player.roles.loaded()
            .filter { it.pausedAt == null && (it.untilAt == null || it.untilAt!! > gradeway.now()) }
            .maxOfOrNull { playerRoleEntity -> resolveEffectiveRoleWeight(playerRoleEntity.role) }

        return activeRoleWeight ?: DEFAULT_WEIGHT
    }

    private fun resolveEffectiveGroupPermissions(group: GroupEntity): Set<PermissionEntity> {
        val ownPermissions = group.permissions.loaded().filter { it.isEnabled }.map { it.permission }
        val templatePermissions = group.permissionTemplates.loaded().flatMap { groupPermissionTemplate ->
            groupPermissionTemplate.permissionTemplate.permissions.loaded().map { templatePermission ->
                templatePermission.permission
            }
        }
        return (ownPermissions + templatePermissions).toSet()
    }

    private fun resolveEffectiveRolePermissions(
        role: RoleEntity,
        visitedRoleIds: MutableSet<UUID> = mutableSetOf()
    ): Set<PermissionEntity> {
        if (!visitedRoleIds.add(role.id)) {
            return emptySet()
        }

        val ownPermissions = role.permissions.loaded().filter { it.isEnabled }.map { it.permission }
        val templatePermissions = role.permissionTemplates.loaded().flatMap { rolePermissionTemplate ->
            rolePermissionTemplate.permissionTemplate.permissions.loaded().map { templatePermission ->
                templatePermission.permission
            }
        }
        val groupPermissions = role.groups.loaded().flatMap { roleGroupEntity ->
            resolveEffectiveGroupPermissions(roleGroupEntity.group)
        }
        val parentPermissions = role.parents.loaded().flatMap { roleParentEntity ->
            resolveEffectiveRolePermissions(roleParentEntity.parent, visitedRoleIds)
        }

        return (ownPermissions + templatePermissions + groupPermissions + parentPermissions).toSet()
    }

    private fun resolveEffectivePlayerPermissions(player: PlayerEntity): Set<PermissionEntity> {
        val ownPermissions = player.permissions.loaded().filter { it.isEnabled }.map { it.permission }
        val templatePermissions = player.permissionTemplates.loaded().flatMap { playerPermissionTemplate ->
            playerPermissionTemplate.permissionTemplate.permissions.loaded().map { templatePermission ->
                templatePermission.permission
            }
        }

        val hasExpiredRoles = player.roles.loaded().any {
            it.pausedAt == null && it.untilAt != null && it.untilAt!! <= gradeway.now()
        }
        if (hasExpiredRoles) {
            scheduleExpiredRoleCleanup(player)
        }

        val activeRolePermissions = player.roles.loaded()
            .filter { it.pausedAt == null && (it.untilAt == null || it.untilAt!! > gradeway.now()) }
            .flatMap { playerRoleEntity -> resolveEffectiveRolePermissions(playerRoleEntity.role) }

        return (ownPermissions + templatePermissions + activeRolePermissions).toSet()
    }

    /**
     * Merges the attributes of [sources] into one map, where the first source defining a key wins.
     */
    private fun <TAttributeEntity : SharedAttributeEntity> resolveEffectiveAttributes(
        sources: List<AttributeReference<out TAttributeEntity>>,
    ): Map<Key, TAttributeEntity> = buildMap {
        sources.forEach { source -> source.attributes.loaded().forEach { putIfAbsent(it.key, it) } }
    }

    /**
     * Orders [roots] and their ancestors breadth-first: every role of one level comes before any of
     * its parents, and each level is sorted by effective weight (highest first, ties by name). A role
     * reachable through several paths keeps only its earliest position, which also stops parent cycles.
     */
    private fun rolesInPrecedenceOrder(roots: List<RoleEntity>): List<RoleEntity> {
        val visited = mutableSetOf<UUID>()
        val ordered = mutableListOf<RoleEntity>()
        var level = roots
        while (level.isNotEmpty()) {
            val current = level
                .filter { visited.add(it.id) }
                .sortedWith(
                    compareByDescending<RoleEntity> { roleEffectiveWeights.get(it.id) }.thenBy { it.name },
                )
            ordered += current
            level = current.flatMap { role -> role.parents.loaded().map { it.parent } }
        }
        return ordered
    }

    /**
     * Fires off the actual removal of a player's expired roles on a background dispatcher instead of
     * inline, since this runs from inside permission resolution — one of the hottest, most
     * latency-sensitive paths in the plugin. (Called on nearly every player action.) Deleting a
     * database row synchronously there risks stalling the calling thread (e.g., the server main thread
     * on Bukkit); permission resolution itself already excludes expired roles live, so the physical
     * delete here is pure housekeeping and can safely happen a moment later.
     */
    private fun scheduleExpiredRoleCleanup(player: PlayerEntity) {
        gradeway.scheduler.runTaskLater {
            gradeway.players.removeExpiredRoles(Actor.System, player)
                .onFailure { error ->
                    gradeway.logger.error("Failed to remove expired roles for ${player.id}: $error")
                }
        }
    }

    companion object {
        const val UNSET_WEIGHT = -1
        const val DEFAULT_WEIGHT = 0
    }
}
