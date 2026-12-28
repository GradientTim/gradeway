/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.commands.gradeway

import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.extensions.toIdArgument
import dev.gradienttim.gradeway.services.RoleService.RoleDiff
import java.util.*
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.minimessage.translation.Argument

/** What `/<root> role diff` can list in detail. */
internal enum class RoleDiffCategory(
  val literal: String,
  val key: String,
  private val findChanges: (RoleDiff) -> List<RoleDiffChange>,
) {
  PERMISSIONS(
    "permissions",
    "gradeway.command.role.diff.category.permissions",
    ::permissionChanges,
  ),
  ATTRIBUTES("attributes", "gradeway.command.role.diff.category.attributes", ::attributeChanges),
  PARENTS(
    "parents",
    "gradeway.command.role.diff.category.parents",
    { diff ->
      nameChanges(
        diff.first.parents.associate { it.id to it.name },
        diff.second.parents.associate { it.id to it.name },
      )
    },
  ),
  GROUPS(
    "groups",
    "gradeway.command.role.diff.category.groups",
    { diff ->
      nameChanges(
        diff.first.groups.associate { it.id to it.name },
        diff.second.groups.associate { it.id to it.name },
      )
    },
  ),
  TEMPLATES(
    "templates",
    "gradeway.command.role.diff.category.templates",
    { diff ->
      nameChanges(
        diff.first.templates.associate { it.id to it.name },
        diff.second.templates.associate { it.id to it.name },
      )
    },
  );

  /** Changed entries first, then those only the second role has, then those only the first has. */
  fun changesOf(diff: RoleDiff): List<RoleDiffChange> = findChanges(diff).sortedBy { it.kind }
}

internal enum class RoleDiffKind {
  CHANGED,
  ADDED,
  REMOVED,
}

/**
 * One difference between two roles, seen from the first one.
 *
 * @property before The value in the first role, if the entry has one there.
 * @property after The value in the second role, if the entry has one there.
 * @property type The type of the permission or attribute, `null` for everything else.
 */
internal class RoleDiffChange(
  val kind: RoleDiffKind,
  private val id: UUID,
  private val name: String,
  private val type: String? = null,
  private val before: Component? = null,
  private val after: Component? = null,
) {
  fun line(): Component {
    val nameArgument = Argument.string("name", name)
    if (kind == RoleDiffKind.CHANGED) {
      return Component.translatable(
        "gradeway.command.role.diff.changed",
        nameArgument,
        Argument.component("before", before ?: Component.empty()),
        Argument.component("after", after ?: Component.empty()),
      )
    }
    val value = before ?: after
    return Component.translatable(
      if (kind == RoleDiffKind.ADDED) "gradeway.command.role.diff.added"
      else "gradeway.command.role.diff.removed",
      nameArgument,
      Argument.component("value", value ?: Component.empty()),
    )
  }

  fun message(): TranslatableComponent {
    val lineArgument = Argument.component("line", line())
    if (type == null) {
      return Component.translatable(
        "gradeway.command.role.diff.entry",
        lineArgument,
        id.toIdArgument(),
      )
    }
    return Component.translatable(
      "gradeway.command.role.diff.typedEntry",
      lineArgument,
      id.toIdArgument(),
      Argument.string("type", type),
    )
  }
}

/** For example `+3 -1`, leaving out every kind without changes. */
internal fun roleDiffCounts(changes: List<RoleDiffChange>): Component {
  val counts =
    listOf(
        RoleDiffKind.ADDED to "gradeway.command.role.diff.count.added",
        RoleDiffKind.REMOVED to "gradeway.command.role.diff.count.removed",
        RoleDiffKind.CHANGED to "gradeway.command.role.diff.count.changed",
      )
      .mapNotNull { (kind, key) ->
        val count = changes.count { it.kind == kind }
        if (count == 0) null else Component.translatable(key, Argument.numeric("count", count))
      }
  return Component.join(JoinConfiguration.separator(Component.space()), counts)
}

private fun permissionChanges(diff: RoleDiff): List<RoleDiffChange> {
  val first = diff.first.permissions
  val second = diff.second.permissions
  val firstStates = first.allowed.associateWith { true } + first.denied.associateWith { false }
  val secondStates = second.allowed.associateWith { true } + second.denied.associateWith { false }

  return (firstStates.keys + secondStates.keys)
    .sortedBy { it.value }
    .map { permission ->
      permissionChange(permission, firstStates[permission], secondStates[permission])
    }
}

private fun permissionChange(
  permission: PermissionEntity,
  before: Boolean?,
  after: Boolean?,
): RoleDiffChange {
  val kind = kindOf(before, after)
  fun label(isAllowed: Boolean?): Component? =
    when {
      isAllowed == null -> null
      kind != RoleDiffKind.CHANGED ->
        if (isAllowed) null else Component.translatable("gradeway.command.role.diff.deniedMarker")
      isAllowed -> Component.translatable("gradeway.command.role.diff.allowed")
      else -> Component.translatable("gradeway.command.role.diff.denied")
    }
  return RoleDiffChange(
    kind = kind,
    id = permission.id,
    name = permission.value,
    type = permission.type.name,
    before = label(before),
    after = label(after),
  )
}

private fun attributeChanges(diff: RoleDiff): List<RoleDiffChange> {
  val first = diff.first.attributes.associateBy { it.key }
  val second = diff.second.attributes.associateBy { it.key }

  return (first.keys + second.keys)
    .sortedBy { it.asString() }
    .mapNotNull { key -> attributeChange(first[key], second[key]) }
}

private fun attributeChange(
  before: RoleAttributeEntity?,
  after: RoleAttributeEntity?,
): RoleDiffChange? {
  val attribute = after ?: before ?: return null
  val kind = kindOf(before, after)
  fun label(value: String?): Component? =
    when {
      value == null -> null
      kind == RoleDiffKind.CHANGED -> Component.text(value)
      else ->
        Component.translatable(
          "gradeway.command.role.diff.attributeValue",
          Argument.string("value", value),
        )
    }
  return RoleDiffChange(
    kind = kind,
    id = attribute.id,
    name = attribute.key.asString(),
    type = listOfNotNull(before?.type, after?.type).distinct().joinToString(" \u2192 "),
    before = label(before?.value),
    after = label(after?.value),
  )
}

private fun nameChanges(first: Map<UUID, String>, second: Map<UUID, String>): List<RoleDiffChange> =
  first.map { (id, name) -> RoleDiffChange(RoleDiffKind.REMOVED, id, name) } +
    second.map { (id, name) -> RoleDiffChange(RoleDiffKind.ADDED, id, name) }

private fun kindOf(before: Any?, after: Any?): RoleDiffKind =
  when {
    before == null -> RoleDiffKind.ADDED
    after == null -> RoleDiffKind.REMOVED
    else -> RoleDiffKind.CHANGED
  }
