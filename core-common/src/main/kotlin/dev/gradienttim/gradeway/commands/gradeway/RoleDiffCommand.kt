/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.commands.gradeway

import com.mojang.brigadier.builder.ArgumentBuilder
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.command.*
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.commands.extensions.infoList
import dev.gradienttim.gradeway.commands.extensions.suggestRoles
import dev.gradienttim.gradeway.entity.role.RoleEntity
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.minimessage.translation.Argument

private const val ROLE_DIFF_PAGE_SIZE = 10
private const val ROLE_DIFF_HOVER_SIZE = 5

/**
 * `/<root> role diff <first> <second>` - shows an overview of how the second role differs from the
 * first one. Adding a category, e.g. `permissions [page]`, lists its differences.
 */
internal fun <TCommandSource> ArgumentBuilder<TCommandSource, *>.roleDiffCommand(
  rootLiteral: String,
  gradeway: CommonGradeway<*>,
  commandContext: CommandContext<TCommandSource>,
) {
  fun findRole(source: TCommandSource, idOrName: String): RoleEntity? {
    val role = gradeway.roles.findByIdOrName(idOrName)
    if (role == null) {
      commandContext.sendTranslatedMessage(
        source,
        Component.translatable(
          "gradeway.command.role.diff.entityNotFound",
          Argument.string("role", idOrName),
        ),
      )
    }
    return role
  }

  fun handleDiff(
    source: TCommandSource,
    firstValue: String,
    secondValue: String,
    render: RoleDiffView.() -> List<TranslatableComponent>,
  ) {
    val first = findRole(source, firstValue) ?: return
    val second = findRole(source, secondValue) ?: return
    RoleDiffView(gradeway, rootLiteral, first, second).render().forEach { message ->
      commandContext.sendTranslatedMessage(source, message)
    }
  }

  literal("diff") {
    requires { commandContext.hasPermission(it, "gradeway.role.diff") }

    string("first") {
      suggestRoles(gradeway)

      string("second") {
        suggestRoles(gradeway)

        execute {
          handleDiff(source, stringParam("first"), stringParam("second")) { overview() }
        }

        RoleDiffCategory.entries.forEach { category ->
          literal(category.literal) {
            execute {
              handleDiff(source, stringParam("first"), stringParam("second")) {
                details(category, 1)
              }
            }

            integer("page", min = 1) {
              execute {
                val page = intParam("page")
                handleDiff(source, stringParam("first"), stringParam("second")) {
                  details(category, page)
                }
              }
            }
          }
        }
      }
    }
  }
}

private class RoleDiffView(
  gradeway: CommonGradeway<*>,
  rootLiteral: String,
  first: RoleEntity,
  second: RoleEntity,
) {
  private val diff = gradeway.roles.diff(first, second)
  private val command = "/$rootLiteral role diff ${first.id} ${second.id}"
  private val roleArguments =
    arrayOf(Argument.string("first", first.name), Argument.string("second", second.name))

  fun overview(): List<TranslatableComponent> {
    if (diff.isEmpty) {
      return listOf(Component.translatable("gradeway.command.role.diff.empty", *roleArguments))
    }
    return buildList {
      add(Component.translatable("gradeway.command.role.diff.header", *roleArguments))
      if (diff.first.weight != diff.second.weight) {
        add(
          Component.translatable(
            "gradeway.command.role.diff.weight",
            Argument.numeric("first_weight", diff.first.weight),
            Argument.numeric("second_weight", diff.second.weight),
          ),
        )
      }
      RoleDiffCategory.entries.forEach { category ->
        val changes = category.changesOf(diff)
        if (changes.isNotEmpty()) add(summary(category, changes))
      }
    }
  }

  fun details(category: RoleDiffCategory, requestedPage: Int): List<TranslatableComponent> {
    val categoryArgument = Argument.component("category", Component.translatable(category.key))
    val changes = category.changesOf(diff)
    if (changes.isEmpty()) {
      return listOf(
        Component.translatable(
          "gradeway.command.role.diff.categoryEmpty",
          *roleArguments,
          categoryArgument,
        ),
      )
    }

    val pages = (changes.size + ROLE_DIFF_PAGE_SIZE - 1) / ROLE_DIFF_PAGE_SIZE
    val page = requestedPage.coerceAtMost(pages)
    val remaining = changes.size - page * ROLE_DIFF_PAGE_SIZE
    return buildList {
      add(
        Component.translatable(
          "gradeway.command.role.diff.categoryHeader",
          *roleArguments,
          categoryArgument,
          Argument.numeric("page", page),
          Argument.numeric("pages", pages),
        ),
      )
      changes.drop((page - 1) * ROLE_DIFF_PAGE_SIZE).take(ROLE_DIFF_PAGE_SIZE).forEach {
        add(it.message())
      }
      if (remaining > 0) {
        add(more(remaining).clickEvent(runCommand(category, page + 1)))
      }
    }
  }

  private fun summary(
    category: RoleDiffCategory,
    changes: List<RoleDiffChange>,
  ): TranslatableComponent {
    val preview = changes.take(ROLE_DIFF_HOVER_SIZE).map { it.line() }.toMutableList()
    if (changes.size > ROLE_DIFF_HOVER_SIZE) {
      preview +=
        Component.translatable(
          "gradeway.command.role.diff.previewMore",
          Argument.numeric("count", changes.size - ROLE_DIFF_HOVER_SIZE),
        )
    }
    return Component.translatable(
        "gradeway.command.role.diff.summary",
        Argument.component("category", Component.translatable(category.key)),
        Argument.component("counts", roleDiffCounts(changes)),
        Argument.component("changes", infoList(preview)),
      )
      .clickEvent(runCommand(category, 1))
  }

  private fun more(remaining: Int): TranslatableComponent =
    Component.translatable(
      "gradeway.command.role.diff.more",
      Argument.numeric("count", remaining),
    )

  private fun runCommand(category: RoleDiffCategory, page: Int): ClickEvent<*> {
    val pageSuffix = if (page > 1) " $page" else ""
    return ClickEvent.runCommand("$command ${category.literal}$pageSuffix")
  }
}
