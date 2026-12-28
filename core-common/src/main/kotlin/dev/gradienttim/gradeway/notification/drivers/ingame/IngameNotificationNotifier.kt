/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.notification.drivers.ingame

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditNotification
import dev.gradienttim.gradeway.audit.auditChangeList
import dev.gradienttim.gradeway.extensions.formatUTC
import dev.gradienttim.gradeway.extensions.toIdArgument
import dev.gradienttim.gradeway.notification.Notification
import dev.gradienttim.gradeway.notification.NotificationNotifier
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.minimessage.translation.Argument

/**
 * Sends audit notifications as chat messages to every online player who has the [PERMISSION]
 * permission and has turned notifications on (see
 * [dev.gradienttim.gradeway.managers.NotificationManager.isReceiving]).
 *
 * This includes the player who caused the change. Notifications that are not audit notifications
 * carry nothing to show and are ignored.
 *
 * @param TPlayer The platform's online player type.
 */
class IngameNotificationNotifier<TPlayer>(
  private val gradeway: CommonGradeway<*>,
  private val platform: IngameNotificationPlatform<TPlayer>,
) : NotificationNotifier {
  override fun notify(notification: Notification) {
    if (notification !is AuditNotification) return

    // Notifications can be dispatched from any thread, but platform player APIs are not
    // guaranteed to be thread-safe, so delivery runs on the platform scheduler.
    gradeway.scheduler.runTask {
      runCatching { deliver(notification) }
        .onFailure { throwable ->
          gradeway.logger.error(
            "Failed to deliver in-game notification: ${throwable.localizedMessage}",
          )
        }
    }
  }

  private fun deliver(notification: AuditNotification) {
    val message = createMessage(notification)

    for (player in platform.onlinePlayers()) {
      val shouldReceive =
        platform.hasPermission(player, PERMISSION) &&
          gradeway.notifications.isReceiving(platform.uniqueId(player))

      if (shouldReceive) {
        platform.sendTranslatedMessage(player, message)
      }
    }
  }

  private fun createMessage(notification: AuditNotification): TranslatableComponent =
    Component.translatable(
      "gradeway.notification.ingame.audit",
      Argument.string("actor", actorName(notification)),
      Argument.string("actor_id", notification.actorLabel),
      Argument.string("action", notification.action),
      Argument.string("target", notification.target.type),
      Argument.string("target_ids", notification.targetLabel),
      Argument.string("time", notification.timestamp.formatUTC()),
      Argument.component("changes", auditChangeList(notification.changes)),
      notification.target.id.toIdArgument(),
    )

  private fun actorName(notification: AuditNotification): String =
    when (val actor = notification.actor) {
      is Actor.Player -> platform.playerName(actor.uniqueId) ?: actor.uniqueId.toString()
      else -> notification.actorLabel
    }

  companion object {
    const val PERMISSION: String = "gradeway.notify"
  }
}
