/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.commands.gradeway

import com.mojang.brigadier.builder.ArgumentBuilder
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditFieldChange
import dev.gradienttim.gradeway.audit.auditChangeList
import dev.gradienttim.gradeway.command.*
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.commands.extensions.suggestPlayers
import dev.gradienttim.gradeway.commands.extensions.suggestRoles
import dev.gradienttim.gradeway.constants.TargetConstants
import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.extensions.formatUTC
import dev.gradienttim.gradeway.extensions.isUuid
import dev.gradienttim.gradeway.extensions.toIdArgument
import dev.gradienttim.gradeway.query.AuditLogConditions
import dev.gradienttim.gradeway.query.auditLogQuery
import dev.gradienttim.gradeway.query.loaded
import java.util.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.minimessage.translation.Argument
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

private const val LOG_PAGE_SIZE = 10

/** Which entries to show, and the [command] (without the page) that shows them. */
private class LogView(
  val command: String,
  val headerKey: String,
  val name: String = "",
  val condition: Op<Boolean>? = null,
)

private class LogSubject(val id: UUID, val name: String)

/**
 * `/<root> log [player|role|actor <name>] [page]` - lists the audit log, newest entries first.
 * `player` and `role` show what was changed on them, `actor` shows what that player changed.
 */
internal fun <TCommandSource> ArgumentBuilder<TCommandSource, *>.logCommand(
  rootLiteral: String,
  gradeway: CommonGradeway<*>,
  commandContext: CommandContext<TCommandSource>,
) {
  fun findPlayer(source: TCommandSource, value: String): LogSubject? {
    val subject =
      gradeway.players.findByIdOrName(value)?.let { LogSubject(it.id, it.name) }
        ?: deletedSubject(value)
    if (subject == null) {
      commandContext.sendTranslatedMessage(
        source,
        Component.translatable(
          "gradeway.command.log.playerNotFound",
          Argument.string("player", value),
        ),
      )
    }
    return subject
  }

  fun findRole(source: TCommandSource, value: String): LogSubject? {
    val subject =
      gradeway.roles.findByIdOrName(value)?.let { LogSubject(it.id, it.name) }
        ?: deletedSubject(value)
    if (subject == null) {
      commandContext.sendTranslatedMessage(
        source,
        Component.translatable("gradeway.command.log.roleNotFound", Argument.string("role", value)),
      )
    }
    return subject
  }

  literal("log") {
    requires { commandContext.hasPermission(it, "gradeway.log") }

    logPages(gradeway, commandContext) { _, _ ->
      LogView("/$rootLiteral log", "gradeway.command.log.header")
    }

    literal("player") {
      string("player") {
        suggestPlayers(gradeway)

        logPages(gradeway, commandContext, "player") { source, value ->
          findPlayer(source, value)?.let { player ->
            LogView(
              command = "/$rootLiteral log player ${player.id}",
              headerKey = "gradeway.command.log.targetHeader",
              name = player.name,
              condition = AuditLogConditions.changesToPlayer(player.id),
            )
          }
        }
      }
    }

    literal("role") {
      string("role") {
        suggestRoles(gradeway)

        logPages(gradeway, commandContext, "role") { source, value ->
          findRole(source, value)?.let { role ->
            LogView(
              command = "/$rootLiteral log role ${role.id}",
              headerKey = "gradeway.command.log.targetHeader",
              name = role.name,
              condition = AuditLogConditions.changesToRole(role.id),
            )
          }
        }
      }
    }

    literal("actor") {
      string("actor") {
        suggestPlayers(gradeway)

        logPages(gradeway, commandContext, "actor") { source, value ->
          findPlayer(source, value)?.let { actor ->
            LogView(
              command = "/$rootLiteral log actor ${actor.id}",
              headerKey = "gradeway.command.log.actorHeader",
              name = actor.name,
              condition = AuditLogConditions.changesByPlayer(actor.id),
            )
          }
        }
      }
    }
  }
}

/** The log outlives its players and roles, so deleted ones can still be looked up by their ID. */
private fun deletedSubject(value: String): LogSubject? =
  if (value.isUuid()) LogSubject(UUID.fromString(value), value) else null

/**
 * Shows the first page, or the one given as an optional argument.
 *
 * @param argument the argument whose value is passed to [createView], if there is any
 * @param createView returns null if there is nothing to show, after telling the source why
 */
private fun <TCommandSource> ArgumentBuilder<TCommandSource, *>.logPages(
  gradeway: CommonGradeway<*>,
  commandContext: CommandContext<TCommandSource>,
  argument: String? = null,
  createView: (source: TCommandSource, value: String) -> LogView?,
) {
  execute {
    createView(source, argument?.let { stringParam(it) }.orEmpty())?.let { view ->
      showLog(gradeway, commandContext, source, view, 1)
    }
  }

  integer("page", min = 1) {
    execute {
      createView(source, argument?.let { stringParam(it) }.orEmpty())?.let { view ->
        showLog(gradeway, commandContext, source, view, intParam("page"))
      }
    }
  }
}

private fun <TCommandSource> showLog(
  gradeway: CommonGradeway<*>,
  commandContext: CommandContext<TCommandSource>,
  source: TCommandSource,
  view: LogView,
  requestedPage: Int,
) {
  val messages =
    transaction(gradeway.database) {
      val query = gradeway.auditLogQuery(view.condition)
      val total = query.count().join()
      if (total == 0L) return@transaction listOf(logEmpty())

      val pages = (total + LOG_PAGE_SIZE - 1) / LOG_PAGE_SIZE
      val page = requestedPage.toLong().coerceAtMost(pages)
      val entries = query.limit(LOG_PAGE_SIZE).offset((page - 1) * LOG_PAGE_SIZE).loaded()

      buildList {
        add(logHeader(view, page, pages))
        entries.forEach { entry -> add(gradeway.logEntry(entry)) }
        if (page < pages) {
          add(logMore(total - page * LOG_PAGE_SIZE, "${view.command} ${page + 1}"))
        }
      }
    }
  messages.forEach { message -> commandContext.sendTranslatedMessage(source, message) }
}

private fun logEmpty(): TranslatableComponent = Component.translatable("gradeway.command.log.empty")

private fun logHeader(view: LogView, page: Long, pages: Long): TranslatableComponent =
  Component.translatable(
    view.headerKey,
    Argument.string("name", view.name),
    Argument.numeric("page", page),
    Argument.numeric("pages", pages),
  )

private fun logMore(remaining: Long, nextPageCommand: String): TranslatableComponent =
  Component.translatable("gradeway.command.log.more", Argument.numeric("count", remaining))
    .clickEvent(ClickEvent.runCommand(nextPageCommand))

private fun CommonGradeway<*>.logEntry(entry: AuditLogEntity): TranslatableComponent {
  val before = entry.before?.toSnapshot()
  val after = entry.after?.toSnapshot()
  val actorIdentifier = entry.actorIdentifier
  val actorLabel = actorIdentifier?.let { "${entry.actorType} ($it)" } ?: entry.actorType

  return Component.translatable(
    "gradeway.command.log.entry",
    Argument.string("actor", playerActorName(entry) ?: actorLabel),
    Argument.string("actor_id", actorLabel),
    Argument.string("action", entry.action),
    Argument.string("target", entry.targetType),
    Argument.string("target_name", targetName(entry, after ?: before)),
    Argument.string(
      "target_ids",
      listOfNotNull(entry.targetId, entry.targetSecondaryId).joinToString(" / "),
    ),
    Argument.string("time", entry.timestamp.formatUTC()),
    Argument.component("changes", auditChangeList(AuditFieldChange.between(before, after))),
    entry.targetId.toIdArgument(),
  )
}

private fun CommonGradeway<*>.playerActorName(entry: AuditLogEntity): String? {
  val identifier = entry.actorIdentifier
  if (entry.actorType != PLAYER_ACTOR_TYPE || identifier == null || !identifier.isUuid()) {
    return null
  }
  return caches.suggestions.players[UUID.fromString(identifier)] ?: identifier
}

/**
 * The names of the target's entities, e.g. `Steve / vip` for a player role. Entities that no longer
 * exist are named after their [snapshot] if it has a name, otherwise by their ID.
 */
private fun CommonGradeway<*>.targetName(entry: AuditLogEntity, snapshot: JsonObject?): String {
  val index = caches.suggestions
  val (names, secondaryNames) =
    when (entry.targetType) {
      TargetConstants.PLAYER -> index.players to null
      TargetConstants.PLAYER_ROLE -> index.players to index.roles
      TargetConstants.PLAYER_PERMISSION -> index.players to index.permissions
      TargetConstants.PLAYER_PERMISSION_TEMPLATE -> index.players to index.permissionTemplates
      TargetConstants.ROLE -> index.roles to null
      TargetConstants.ROLE_GROUP -> index.roles to index.groups
      TargetConstants.ROLE_PARENT -> index.roles to index.roles
      TargetConstants.ROLE_PERMISSION -> index.roles to index.permissions
      TargetConstants.ROLE_PERMISSION_TEMPLATE -> index.roles to index.permissionTemplates
      TargetConstants.GROUP -> index.groups to null
      TargetConstants.GROUP_PERMISSION -> index.groups to index.permissions
      TargetConstants.GROUP_PERMISSION_TEMPLATE -> index.groups to index.permissionTemplates
      TargetConstants.PERMISSION -> index.permissions to null
      TargetConstants.PERMISSION_TEMPLATE -> index.permissionTemplates to null
      TargetConstants.PERMISSION_TEMPLATE_PERMISSION ->
        index.permissionTemplates to index.permissions
      TargetConstants.TRACK -> index.tracks to null
      TargetConstants.TRACK_STAGE -> index.trackStages to null
      TargetConstants.PLAYER_ATTRIBUTE ->
        return attributeName(entry, snapshot, "playerId", index.players)
      TargetConstants.ROLE_ATTRIBUTE -> return attributeName(entry, snapshot, "roleId", index.roles)
      else -> null to null
    }

  val secondaryId = entry.targetSecondaryId
  if (secondaryId == null) {
    return names?.get(entry.targetId)
      ?: SNAPSHOT_NAME_FIELDS.firstNotNullOfOrNull { field -> snapshot?.text(field) }
      ?: entry.targetId.toString()
  }
  val name = names?.get(entry.targetId) ?: entry.targetId
  val secondaryName = secondaryNames?.get(secondaryId) ?: secondaryId
  return "$name / $secondaryName"
}

private fun attributeName(
  entry: AuditLogEntity,
  snapshot: JsonObject?,
  ownerField: String,
  ownerNames: Map<UUID, String>,
): String {
  val ownerId = snapshot?.text(ownerField)
  val key = snapshot?.text("key")
  if (ownerId == null || key == null) return entry.targetId.toString()

  val ownerName = if (ownerId.isUuid()) ownerNames[UUID.fromString(ownerId)] else null
  return "${ownerName ?: ownerId} / $key"
}

private val PLAYER_ACTOR_TYPE = Actor.Player(CommandContext.EMPTY_UUID).type

/** The fields naming a player, role, group or template, a track, and a permission. */
private val SNAPSHOT_NAME_FIELDS = listOf("name", "slug", "value")

private fun String.toSnapshot(): JsonObject? =
  runCatching { Json.parseToJsonElement(this) }.getOrNull() as? JsonObject

private fun JsonObject.text(field: String): String? = (this[field] as? JsonPrimitive)?.contentOrNull
