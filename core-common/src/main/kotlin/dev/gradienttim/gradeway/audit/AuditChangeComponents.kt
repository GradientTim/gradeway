/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.audit

import dev.gradienttim.gradeway.commands.extensions.infoList
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.translation.Argument

private const val MAX_CHANGES = 8
private const val MAX_VALUE_LENGTH = 48

/**
 * Renders [changes] for a hover text. The full before/after snapshots are too large for one, so the
 * list is limited in count and length.
 */
internal fun auditChangeList(changes: List<AuditFieldChange>): Component {
  val lines = changes.take(MAX_CHANGES).map { change -> changeLine(change) }.toMutableList()
  if (changes.size > MAX_CHANGES) {
    lines +=
      Component.translatable(
        "gradeway.notification.ingame.audit.more",
        Argument.numeric("count", changes.size - MAX_CHANGES),
      )
  }
  return infoList(lines)
}

private fun changeLine(change: AuditFieldChange): Component {
  val (fieldName, before, after) = change
  val field = Argument.string("field", fieldName)
  return when {
    before == null ->
      Component.translatable(
        "gradeway.notification.ingame.audit.added",
        field,
        Argument.string("value", after.orEmpty().truncate()),
      )

    after == null ->
      Component.translatable(
        "gradeway.notification.ingame.audit.removed",
        field,
        Argument.string("value", before.truncate()),
      )

    else ->
      Component.translatable(
        "gradeway.notification.ingame.audit.changed",
        field,
        Argument.string("before", before.truncate()),
        Argument.string("after", after.truncate()),
      )
  }
}

private fun String.truncate(): String =
  if (length <= MAX_VALUE_LENGTH) this else take(MAX_VALUE_LENGTH - 1) + "\u2026"
