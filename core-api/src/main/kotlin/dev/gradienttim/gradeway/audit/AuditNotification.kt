/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.audit

import dev.gradienttim.gradeway.notification.Notification
import java.time.Instant
import kotlinx.serialization.json.*

/**
 * A notification sent for every recorded audit log entry.
 *
 * @property actor The actor that performed the operation.
 * @property action The action that was performed (e.g. "create", "update", "delete").
 * @property target The entity the operation was performed on.
 * @property before The state of the target before the operation, or null for a creation.
 * @property after The state of the target after the operation, or null for a deletion.
 * @property timestamp The point in time the operation was recorded.
 */
data class AuditNotification(
  val actor: Actor,
  val action: String,
  val target: Target,
  val before: JsonObject?,
  val after: JsonObject?,
  val timestamp: Instant,
) : Notification {
  override val type: String = "audit"

  val title: String
    get() = "$action ${target.type}"

  val actorLabel: String
    get() = actor.identifier()?.let { "${actor.type} ($it)" } ?: actor.type

  val targetLabel: String
    get() = listOfNotNull(target.id, target.secondaryId).joinToString(" / ")

  /** One-line description such as `player (<uuid>) update role (<uuid>)`. */
  val summary: String
    get() = "$actorLabel $action ${target.type} ($targetLabel)"

  /** The fields that differ between [before] and [after], see [AuditFieldChange.between]. */
  val changes: List<AuditFieldChange>
    get() = AuditFieldChange.between(before, after)

  override fun toJson(): JsonObject = buildJsonObject {
    put("type", type)
    put("action", action)
    put("timestamp", timestamp.toString())
    putJsonObject("actor") {
      put("type", actor.type)
      put("identifier", actor.identifier())
    }
    putJsonObject("target") {
      put("type", target.type)
      put("id", target.id.toString())
      put("secondaryId", target.secondaryId?.toString())
    }
    put("before", before ?: JsonNull)
    put("after", after ?: JsonNull)
  }
}
