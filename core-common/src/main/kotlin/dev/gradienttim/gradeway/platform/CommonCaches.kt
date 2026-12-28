/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.platform

import com.github.benmanes.caffeine.cache.Caffeine
import com.github.benmanes.caffeine.cache.Expiry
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
import dev.gradienttim.gradeway.internal.PermissionResolver
import dev.gradienttim.gradeway.internal.activeRoles
import dev.gradienttim.gradeway.internal.roleLevels
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.AttributeReference
import dev.gradienttim.gradeway.utilities.result.onFailure
import java.time.Duration
import java.time.Instant
import java.util.*
import java.util.concurrent.TimeUnit
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class CommonCaches(val gradeway: CommonGradeway<*>) : Caches {
  private val permissionResolver = PermissionResolver(gradeway)

  override val suggestions = CommonSuggestionIndex(gradeway)

  override val roles =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, RoleEntity> { id ->
        transaction(gradeway.database) {
          RoleRow.findById(id)?.toApi(gradeway) as RoleEntity
        }
      }

  override val groups =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, GroupEntity> { id ->
        transaction(gradeway.database) {
          GroupRow.findById(id)?.toApi(gradeway) as GroupEntity
        }
      }

  override val players =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, PlayerEntity> { id ->
        transaction(gradeway.database) {
          PlayerRow.findById(id)?.toApi(gradeway) as PlayerEntity
        }
      }

  override val permissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, PermissionEntity> { id ->
        transaction(gradeway.database) {
          PermissionRow.findById(id)?.toApi(gradeway) as PermissionEntity
        }
      }

  override val rolePermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, Set<RolePermissionEntity>> { id ->
        gradeway.rolePermissions.getPermissions(id)
      }

  override val groupPermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, Set<GroupPermissionEntity>> { id ->
        gradeway.groupPermissions.getPermissions(id)
      }

  override val playerPermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_PERMISSIONS_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_PERMISSIONS_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, Set<PlayerPermissionEntity>> { id ->
        gradeway.playerPermissions.getPermissions(id)
      }

  override val roleEffectiveWeights =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, Int> { id ->
        transaction(gradeway.database) {
          resolveEffectiveRoleWeight(roles.get(id))
        }
      }

  override val playerEffectiveWeights =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_WEIGHT_MAX_SIZE)
      .expireAfter(
        Expiry.writing<UUID, Int> { playerId, _ ->
          cacheDuration(
            CacheConstants.ENTITY_EFFECTIVE_WEIGHT_WRITE_DURATION,
            nextRoleExpiry(playerId),
          )
        },
      )
      .build<UUID, Int> { id ->
        transaction(gradeway.database) {
          resolveEffectivePlayerWeight(players.get(id))
        }
      }

  override val roleEffectivePermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
      .expireAfterWrite(
        CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION,
        TimeUnit.MINUTES,
      )
      .build<UUID, EffectivePermissions> { id ->
        transaction(gradeway.database) {
          permissionResolver.resolve(roles.get(id))
        }
      }

  override val groupEffectivePermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
      .expireAfterWrite(
        CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION,
        TimeUnit.MINUTES,
      )
      .build<UUID, EffectivePermissions> { id ->
        transaction(gradeway.database) {
          permissionResolver.resolve(groups.get(id))
        }
      }

  override val playerEffectivePermissions =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_MAX_SIZE)
      .expireAfter(
        Expiry.writing<UUID, EffectivePermissions> { playerId, permissions ->
          cacheDuration(
            CacheConstants.ENTITY_EFFECTIVE_PERMISSIONS_WRITE_DURATION,
            permissions.validUntil,
            nextRoleExpiry(playerId),
          )
        },
      )
      .build<UUID, EffectivePermissions> { id ->
        transaction(gradeway.database) {
          resolveEffectivePlayerPermissions(players.get(id))
        }
      }

  override val roleEffectiveAttributes =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_MAX_SIZE)
      .expireAfterWrite(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_WRITE_DURATION, TimeUnit.MINUTES)
      .build<UUID, Map<Key, RoleAttributeEntity>> { id ->
        transaction(gradeway.database) {
          resolveEffectiveAttributes(gradeway.roleLevels(listOf(roles.get(id))).flatten())
        }
      }

  override val playerEffectiveAttributes =
    Caffeine.newBuilder()
      .maximumSize(CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_MAX_SIZE)
      .expireAfter(
        Expiry.writing<UUID, Map<Key, SharedAttributeEntity>> { playerId, _ ->
          cacheDuration(
            CacheConstants.ENTITY_EFFECTIVE_ATTRIBUTES_WRITE_DURATION,
            nextRoleExpiry(playerId),
          )
        },
      )
      .build<UUID, Map<Key, SharedAttributeEntity>> { id ->
        transaction(gradeway.database) {
          val player = players.get(id)
          resolveEffectiveAttributes(
            listOf(player) + gradeway.roleLevels(player.activeRoles(gradeway)).flatten(),
          )
        }
      }

  // Subscribed here rather than in the services, so a cache can't be filled before anything
  // invalidates it.
  init {
    gradeway.messaging.subscribe { payload ->
      invalidateRoleWeightsFor(payload)
      invalidatePermissionsFor(payload)
      invalidateAttributesFor(payload)
    }
  }

  /**
   * Weights decide which role wins, so they have to be gone before the caches built from them.
   * Otherwise a permission check in between would cache the old order again.
   */
  private fun invalidateRoleWeightsFor(payload: MessagingPayload) {
    when (payload) {
      is RoleChangedPayload,
      is GroupChangedPayload,
      is GroupRoleChangedPayload,
      is CacheFlushPayload -> {
        roles.invalidateAll()
        roleEffectiveWeights.invalidateAll()
      }

      else -> Unit
    }
  }

  /**
   * Reacts to a [MessagingPayload] (whether it originated locally or on another server) by
   * invalidating the effective-permission caches it affects.
   *
   * Anything that isn't specific to a single player (a role, group, permission, or permission
   * template changing) clears all three caches in full rather than tracing which players are
   * actually affected through arbitrary role/group inheritance chains — edits are rare relative to
   * permission checks, and a full clear only costs a lazy recomputing on next access, not eager
   * work. Player-specific payloads only remove that one player's cached entry.
   */
  private fun invalidatePermissionsFor(payload: MessagingPayload) {
    when (payload) {
      is PlayerChangedPayload -> invalidatePlayerPermissions(payload.playerId)
      is PlayerRoleChangedPayload -> invalidatePlayerPermissions(payload.playerId)
      is PlayerPermissionChangedPayload -> invalidatePlayerPermissions(payload.playerId)
      is PlayerAttributeChangedPayload -> invalidatePlayerPermissions(payload.playerId)

      is PlayerPermissionsClearedPayload -> invalidatePlayerPermissions(payload.playerId)
      is PlayerAttributesClearedPayload -> invalidatePlayerPermissions(payload.playerId)

      is RoleChangedPayload,
      is RolePermissionChangedPayload,
      is RolePermissionsClearedPayload,
      is RoleParentChangedPayload,
      is RoleAttributeChangedPayload,
      is RoleAttributesClearedPayload,
      is GroupChangedPayload,
      is GroupRoleChangedPayload,
      is GroupPermissionChangedPayload,
      is GroupPermissionsClearedPayload,
      is PermissionChangedPayload,
      is PermissionValueChangedPayload,
      is PermissionTypeChangedPayload,
      is PermissionTemplateChangedPayload,
      is PermissionTemplatePermissionChangedPayload,
      is PermissionTemplatePermissionsClearedPayload,
      is PermissionTemplateRoleLinkChangedPayload,
      is PermissionTemplateGroupLinkChangedPayload,
      is PermissionTemplatePlayerLinkChangedPayload,
      is CacheFlushPayload -> invalidateEntityEffectivePermissions()

      is TrackChangedPayload,
      is TrackStageChangedPayload,
      is EventPayload -> Unit
    }
  }

  private fun invalidatePlayerPermissions(playerId: String) {
    val uuid = runCatching { UUID.fromString(playerId) }.getOrNull() ?: return
    playerPermissions.invalidate(uuid)
    playerEffectivePermissions.invalidate(uuid)
  }

  /**
   * Reacts to a [MessagingPayload] (whether it originated locally or on another server) by
   * invalidating the effective-attribute caches it affects. Player-specific payloads only evict
   * that player; anything that can change role precedence or role attributes (role attributes,
   * parents, weights, and group membership feeding effective weights) clears both caches in full,
   * mirroring the effective-permission invalidation in [invalidatePermissionsFor].
   */
  private fun invalidateAttributesFor(payload: MessagingPayload) {
    when (payload) {
      is PlayerChangedPayload -> invalidatePlayerAttributes(payload.playerId)
      is PlayerRoleChangedPayload -> invalidatePlayerAttributes(payload.playerId)
      is PlayerAttributeChangedPayload -> invalidatePlayerAttributes(payload.playerId)
      is PlayerAttributesClearedPayload -> invalidatePlayerAttributes(payload.playerId)

      is RoleChangedPayload,
      is RoleParentChangedPayload,
      is RoleAttributeChangedPayload,
      is RoleAttributesClearedPayload,
      is GroupChangedPayload,
      is GroupRoleChangedPayload,
      is CacheFlushPayload -> invalidateEntityEffectiveAttributes()

      is PlayerPermissionChangedPayload,
      is PlayerPermissionsClearedPayload,
      is RolePermissionChangedPayload,
      is RolePermissionsClearedPayload,
      is GroupPermissionChangedPayload,
      is GroupPermissionsClearedPayload,
      is PermissionChangedPayload,
      is PermissionValueChangedPayload,
      is PermissionTypeChangedPayload,
      is PermissionTemplateChangedPayload,
      is PermissionTemplatePermissionChangedPayload,
      is PermissionTemplatePermissionsClearedPayload,
      is PermissionTemplateRoleLinkChangedPayload,
      is PermissionTemplateGroupLinkChangedPayload,
      is PermissionTemplatePlayerLinkChangedPayload,
      is TrackChangedPayload,
      is TrackStageChangedPayload,
      is EventPayload -> Unit
    }
  }

  private fun invalidatePlayerAttributes(playerId: String) {
    val uuid = runCatching { UUID.fromString(playerId) }.getOrNull() ?: return
    playerEffectiveAttributes.invalidate(uuid)
  }

  private fun resolveEffectiveRoleWeight(role: RoleEntity): Int {
    if (role.weight != UNSET_WEIGHT) {
      return role.weight
    }

    val groupWeight =
      role.groups
        .loaded()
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

    val activeRoleWeight =
      player.activeRoles(gradeway).maxOfOrNull { role -> resolveEffectiveRoleWeight(role) }

    return activeRoleWeight ?: DEFAULT_WEIGHT
  }

  /** Drops the entry at the first of [expiries], so nothing in it is used after it expired. */
  private fun cacheDuration(maximumMinutes: Long, vararg expiries: Instant?): Duration {
    val maximum = Duration.ofMinutes(maximumMinutes)
    val nextExpiry = expiries.filterNotNull().minOrNull() ?: return maximum
    return Duration.between(gradeway.now(), nextExpiry).coerceIn(Duration.ZERO, maximum)
  }

  /**
   * Roles that already expired are left out, as they would keep the player from being cached until
   * they are removed.
   */
  private fun nextRoleExpiry(playerId: UUID): Instant? {
    val now = gradeway.now()
    return players
      .get(playerId)
      .roles
      .loaded()
      .filter { it.pausedAt == null }
      .mapNotNull { it.untilAt }
      .filter { it > now }
      .minOrNull()
  }

  private fun resolveEffectivePlayerPermissions(player: PlayerEntity): EffectivePermissions {
    val hasExpiredRoles =
      player.roles.loaded().any {
        it.pausedAt == null && it.untilAt != null && it.untilAt!! <= gradeway.now()
      }
    if (hasExpiredRoles) {
      scheduleExpiredRoleCleanup(player)
    }
    return permissionResolver.resolve(player)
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
   * Fires off the actual removal of a player's expired roles on a background dispatcher instead of
   * inline, since this runs from inside permission resolution — one of the hottest, most
   * latency-sensitive paths in the plugin. (Called on nearly every player action.) Deleting a
   * database row synchronously there risks stalling the calling thread (e.g., the server main
   * thread on Bukkit); permission resolution itself already excludes expired roles live, so the
   * physical delete here is pure housekeeping and can safely happen a moment later.
   */
  private fun scheduleExpiredRoleCleanup(player: PlayerEntity) {
    gradeway.scheduler.runTaskLater {
      gradeway.players.removeExpiredRoles(Actor.System, player).onFailure { error ->
        gradeway.logger.error("Failed to remove expired roles for ${player.id}: $error")
      }
    }
  }

  companion object {
    const val UNSET_WEIGHT = -1
    const val DEFAULT_WEIGHT = 0
  }
}
