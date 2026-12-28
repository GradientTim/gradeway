/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.commands.extensions

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.group.GroupPermissionsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatePermissionsTable
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionsTable
import dev.gradienttim.gradeway.database.models.player.PlayerRolesTable
import dev.gradienttim.gradeway.database.models.role.RolePermissionTemplatesTable
import dev.gradienttim.gradeway.database.models.role.RolePermissionsTable
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.track.TrackEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.permission.PermissionState
import dev.gradienttim.gradeway.platform.CommonCaches
import dev.gradienttim.gradeway.query.groupPermissionQuery
import dev.gradienttim.gradeway.query.groupPermissionTemplateQuery
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.query.permissionTemplatePermissionQuery
import dev.gradienttim.gradeway.query.playerPermissionQuery
import dev.gradienttim.gradeway.query.playerPermissionTemplateQuery
import dev.gradienttim.gradeway.query.playerRoleQuery
import dev.gradienttim.gradeway.query.rolePermissionQuery
import dev.gradienttim.gradeway.query.rolePermissionTemplateQuery
import java.util.*
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.minimessage.translation.Argument
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Runs [check] if [source] is limited by weight and tells it why it was denied.
 *
 * Only players are limited. On platforms where a command can run as someone else, both the sender
 * and the executing player have to pass.
 *
 * @return `true` if the command may continue.
 */
internal fun <TCommandSource> CommandContext<TCommandSource>.passesWeightLimit(
  source: TCommandSource,
  gradeway: CommonGradeway<*>,
  check: WeightLimit.() -> TranslatableComponent?,
): Boolean {
  gradeway.knownPermissions.record(WeightLimit.PERMISSION)

  val playerIds =
    setOfNotNull(
      (sourceToActor(source) as? Actor.Player)?.uniqueId,
      sourceToUUID(source).takeIf { it != CommandContext.EMPTY_UUID },
    )
  val denial =
    transaction(gradeway.database) {
      val limitedIds = playerIds.filterNot { WeightLimit.isBypassedBy(gradeway, it) }.toSet()
      if (limitedIds.isEmpty()) null else WeightLimit(gradeway, limitedIds).check()
    } ?: return true

  sendTranslatedMessage(source, denial)
  return false
}

/**
 * Checks what the players behind [actorIds] may manage. Every check returns the message to send if
 * it is denied, or `null` if it is allowed. Entities that don't exist are allowed, so the command
 * can report them itself.
 *
 * Roles and players with a bypass permission count as higher than everyone who is limited, no
 * matter their weight.
 */
@Suppress("TooManyFunctions")
internal class WeightLimit(
  private val gradeway: CommonGradeway<*>,
  private val actorIds: Set<UUID>,
) {
  private val actorWeight: Int by lazy {
    actorIds.minOf { id ->
      gradeway.players.findById(id)?.let { gradeway.players.getEffectiveWeight(it) }
        ?: CommonCaches.DEFAULT_WEIGHT
    }
  }

  fun requireBypass(): TranslatableComponent =
    Component.translatable(
      "gradeway.command.weight.bypassRequired",
      Argument.string("permission", PERMISSION),
    )

  fun useWeight(weight: Int): TranslatableComponent? =
    if (weight == CommonCaches.UNSET_WEIGHT || weight < actorWeight) {
      null
    } else {
      Component.translatable(
        "gradeway.command.weight.valueTooHigh",
        Argument.numeric("weight", weight),
        Argument.numeric("own_weight", actorWeight),
      )
    }

  fun managePlayer(idOrName: String): TranslatableComponent? =
    gradeway.players.findByIdOrName(idOrName)?.let { managePlayer(it) }

  fun managePlayer(player: PlayerEntity): TranslatableComponent? =
    when {
      player.id in actorIds -> Component.translatable("gradeway.command.weight.self")
      isAbove(player) ->
        Component.translatable(
          "gradeway.command.weight.player",
          Argument.string("player", player.name),
        )
      else -> null
    }

  fun changePlayerWeight(idOrName: String, weight: Int): TranslatableComponent? {
    val player = gradeway.players.findByIdOrName(idOrName) ?: return null
    val newWeight =
      if (weight == CommonCaches.UNSET_WEIGHT) {
        player.roles.loaded().maxOfOrNull { gradeway.roles.getEffectiveWeight(it.roleId) }
      } else {
        weight
      }
    return managePlayer(player) ?: newWeight?.let { useWeight(it) }
  }

  /** Checks a role that is handed out or taken away, but not changed itself. */
  fun assignRole(idOrName: String): TranslatableComponent? =
    gradeway.roles.findByIdOrName(idOrName)?.let { assignRole(it) }

  fun assignRole(role: RoleEntity): TranslatableComponent? =
    if (isAbove(role)) {
      Component.translatable("gradeway.command.weight.role", Argument.string("role", role.name))
    } else {
      null
    }

  /** Checks a role whose copy could be changed afterward, even if the role itself couldn't be. */
  fun cloneRole(idOrName: String): TranslatableComponent? =
    gradeway.roles.findByIdOrName(idOrName)?.let { role ->
      assignRole(role) ?: role.parents.loaded().firstNotNullOfOrNull { assignRole(it.parent) }
    }

  /** Checks a role whose change also reaches every role and player that inherits from it. */
  fun changeRole(idOrName: String): TranslatableComponent? =
    gradeway.roles.findByIdOrName(idOrName)?.let { role ->
      assignRole(role) ?: affect(role.name, roles = listOf(role))
    }

  fun changeRoleWeight(idOrName: String, weight: Int): TranslatableComponent? {
    val role = gradeway.roles.findByIdOrName(idOrName) ?: return null
    val newWeight =
      if (weight == CommonCaches.UNSET_WEIGHT) {
        role.groups.loaded().maxOfOrNull { it.group.defaultWeight }
      } else {
        weight
      }
    return changeRole(idOrName) ?: newWeight?.let { useWeight(it) }
  }

  fun changeDefaultRoles(): TranslatableComponent? =
    gradeway.roles.getDefaultRoles().firstNotNullOfOrNull { assignRole(it) }

  fun changeGroup(idOrName: String): TranslatableComponent? {
    val group = gradeway.groups.findByIdOrName(idOrName) ?: return null
    if (isAbove(group)) {
      return Component.translatable(
        "gradeway.command.weight.group",
        Argument.string("group", group.name),
      )
    }
    return affect(group.name, groups = listOf(group))
  }

  fun changeTrack(idOrSlug: String): TranslatableComponent? =
    gradeway.tracks.findTrackByIdOrSlug(idOrSlug)?.let { track ->
      track.stages.loaded().firstNotNullOfOrNull { assignRole(it.role) }
    }

  fun promotePlayer(player: PlayerEntity, track: TrackEntity): TranslatableComponent? {
    val currentStage = gradeway.tracks.findPlayersCurrentStage(player, track)
    val targetStage =
      if (currentStage == null) {
        track.stages.loaded().minByOrNull { it.position }
      } else {
        gradeway.tracks.findPlayersNextStage(player, track)
      }
    return managePlayer(player)
      ?: listOfNotNull(currentStage, targetStage).firstNotNullOfOrNull { assignRole(it.role) }
  }

  fun demotePlayer(player: PlayerEntity, track: TrackEntity): TranslatableComponent? {
    val stages =
      listOfNotNull(
        gradeway.tracks.findPlayersCurrentStage(player, track),
        gradeway.tracks.findPlayersPreviousStage(player, track),
      )
    return managePlayer(player) ?: stages.firstNotNullOfOrNull { assignRole(it.role) }
  }

  fun changeTemplate(idOrName: String): TranslatableComponent? =
    gradeway.templates.findTemplateByIdOrName(idOrName)?.let { template ->
      grantTemplate(idOrName) ?: affectTemplates(template.name, listOf(template))
    }

  fun changePermission(idOrValue: String): TranslatableComponent? {
    val permission = gradeway.permissions.findPermissionByIdOrValue(idOrValue) ?: return null
    val id = permission.id
    val templates =
      gradeway
        .permissionTemplatePermissionQuery(PermissionTemplatePermissionsTable.permissionId eqId id)
        .loaded()
        .map { it.template }
    return affect(
      permission.value,
      roles =
        gradeway.rolePermissionQuery(RolePermissionsTable.permissionId eqId id).loaded().map {
          it.role
        },
      groups =
        gradeway.groupPermissionQuery(GroupPermissionsTable.permissionId eqId id).loaded().map {
          it.group
        },
      players =
        gradeway.playerPermissionQuery(PlayerPermissionsTable.permissionId eqId id).loaded().map {
          it.player
        },
    ) ?: affectTemplates(permission.value, templates)
  }

  fun changePermissionValue(idOrValue: String, value: String): TranslatableComponent? =
    gradeway.permissions.findPermissionByIdOrValue(idOrValue)?.let { permission ->
      changePermission(idOrValue) ?: grantPermission(value, permission.type)
    }

  fun changePermissionType(idOrValue: String, type: PermissionEntity.Type): TranslatableComponent? =
    gradeway.permissions.findPermissionByIdOrValue(idOrValue)?.let { permission ->
      changePermission(idOrValue) ?: grantPermission(permission.value, type)
    }

  /**
   * Denies permissions that would lift the limit, since they could be given to a second account.
   */
  fun grantPermission(idOrValue: String): TranslatableComponent? {
    val permission = gradeway.permissions.findPermissionByIdOrValue(idOrValue)
    return grantPermission(
      permission?.value ?: idOrValue,
      permission?.type ?: PermissionEntity.Type.EQUALS,
    )
  }

  fun grantTemplate(idOrName: String): TranslatableComponent? =
    gradeway.templates.findTemplateByIdOrName(idOrName)?.let { template ->
      template.permissions.loaded().firstNotNullOfOrNull {
        grantPermission(it.permission.value, it.permission.type)
      }
    }

  private fun grantPermission(value: String, type: PermissionEntity.Type): TranslatableComponent? =
    if (BYPASS_PERMISSIONS.any { matches(value, type, it) }) {
      Component.translatable(
        "gradeway.command.weight.permission",
        Argument.string("permission", value),
      )
    } else {
      null
    }

  private fun matches(value: String, type: PermissionEntity.Type, permission: String): Boolean =
    value == "*" ||
      when (type) {
        PermissionEntity.Type.EQUALS -> value == permission
        PermissionEntity.Type.STARTS_WITH -> permission.startsWith(value)
        PermissionEntity.Type.ENDS_WITH -> permission.endsWith(value)
        PermissionEntity.Type.REGEX ->
          runCatching { Regex(value).matches(permission) }.getOrDefault(false)
      }

  private fun affectTemplates(
    name: String,
    templates: List<PermissionTemplateEntity>,
  ): TranslatableComponent? = templates.firstNotNullOfOrNull { template ->
    val id = template.id
    affect(
      name,
      roles =
        gradeway
          .rolePermissionTemplateQuery(RolePermissionTemplatesTable.permissionTemplateId eqId id)
          .loaded()
          .map { it.role },
      groups =
        gradeway
          .groupPermissionTemplateQuery(GroupPermissionTemplatesTable.permissionTemplateId eqId id)
          .loaded()
          .map { it.group },
      players =
        gradeway
          .playerPermissionTemplateQuery(
            PlayerPermissionTemplatesTable.permissionTemplateId eqId id,
          )
          .loaded()
          .map { it.player },
    )
  }

  private fun affect(
    name: String,
    roles: List<RoleEntity> = emptyList(),
    groups: List<GroupEntity> = emptyList(),
    players: List<PlayerEntity> = emptyList(),
  ): TranslatableComponent? {
    val affectedRoles = withDescendants(roles + groups.flatMap { it.roles.loaded() })
    val higherName =
      affectedRoles.firstOrNull { isAbove(it) }?.name
        ?: groups.firstOrNull { isAbove(it) }?.name
        ?: players.firstOrNull { it.id !in actorIds && isAbove(it) }?.name

    return when {
      higherName != null ->
        Component.translatable(
          "gradeway.command.weight.affectsHigher",
          Argument.string("name", name),
          Argument.string("affected", higherName),
        )
      players.any { it.id in actorIds } || isHeldByActor(affectedRoles) ->
        Component.translatable(
          "gradeway.command.weight.affectsSelf",
          Argument.string("name", name),
        )
      else -> null
    }
  }

  private fun withDescendants(roles: List<RoleEntity>): Collection<RoleEntity> {
    val visited = linkedMapOf<UUID, RoleEntity>()
    val pending = ArrayDeque(roles)
    while (pending.isNotEmpty()) {
      val role = pending.removeFirst()
      if (visited.putIfAbsent(role.id, role) == null) {
        role.children.loaded().forEach { pending.addLast(it.child) }
      }
    }
    return visited.values
  }

  private fun isHeldByActor(roles: Collection<RoleEntity>): Boolean {
    val roleIds = roles.map { it.id }.toSet()
    return actorIds.any { actorId ->
      gradeway.playerRoleQuery(PlayerRolesTable.playerId eqId actorId).loaded().any {
        it.roleId in roleIds
      }
    }
  }

  private fun isAbove(player: PlayerEntity): Boolean =
    gradeway.players.getEffectiveWeight(player) >= actorWeight ||
      containsBypass(gradeway.caches.playerEffectivePermissions.get(player.id))

  private fun isAbove(role: RoleEntity): Boolean =
    gradeway.roles.getEffectiveWeight(role) >= actorWeight ||
      containsBypass(gradeway.caches.roleEffectivePermissions.get(role.id))

  private fun isAbove(group: GroupEntity): Boolean {
    val weight =
      group.defaultWeight.takeIf { it != CommonCaches.UNSET_WEIGHT } ?: CommonCaches.DEFAULT_WEIGHT
    return weight >= actorWeight ||
      containsBypass(gradeway.caches.groupEffectivePermissions.get(group.id))
  }

  /**
   * Also `true` if the bypass is currently denied. Otherwise a limited player could remove what
   * denies it, and with that give the bypass to a second account.
   */
  private fun containsBypass(permissions: EffectivePermissions): Boolean =
    permissions.levels.any { level ->
      level.allowed.any { entry -> BYPASS_PERMISSIONS.any { entry.validatePermission(it) } }
    }

  companion object {
    const val PERMISSION = "gradeway.bypass.weight"

    /** `gradeway.*` is stored as an exact match, so it doesn't include [PERMISSION] on its own. */
    private val BYPASS_PERMISSIONS = listOf(PERMISSION, "gradeway.*")

    fun isBypassedBy(gradeway: CommonGradeway<*>, playerId: UUID): Boolean =
      gradeway.players.findById(playerId) != null &&
        gradeway.caches.playerEffectivePermissions.get(playerId).let { permissions ->
          permissions.getState(PERMISSION) != PermissionState.DENIED &&
            BYPASS_PERMISSIONS.any { permissions.getState(it) == PermissionState.ALLOWED }
        }
  }
}
