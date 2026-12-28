/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.commands.gradeway

import com.mojang.brigadier.builder.ArgumentBuilder
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.command.*
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.commands.extensions.passesWeightLimit
import dev.gradienttim.gradeway.commands.extensions.sendIfCancelled
import dev.gradienttim.gradeway.commands.extensions.suggestRoles
import dev.gradienttim.gradeway.services.RoleService.CloneRoleError
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.minimessage.translation.Argument

/** `/<root> role clone <role> <name>` - creates a new role with everything the other one has. */
internal fun <TCommandSource> ArgumentBuilder<TCommandSource, *>.roleCloneCommand(
  gradeway: CommonGradeway<*>,
  commandContext: CommandContext<TCommandSource>,
) {
  literal("clone") {
    requires { commandContext.hasPermission(it, "gradeway.role.clone") }

    string("idOrName") {
      suggestRoles(gradeway)

      string("name") {
        execute {
          val idOrName = stringParam("idOrName")
          val name = stringParam("name")
          val actor = commandContext.sourceToActor(source)

          if (!commandContext.passesWeightLimit(source, gradeway) { cloneRole(idOrName) })
            return@execute

          gradeway.roles
            .clone(actor, idOrName, name)
            .onFailure { error ->
              if (commandContext.sendIfCancelled(source, error)) return@execute
              cloneErrorMessage(error, idOrName, name)?.let {
                commandContext.sendTranslatedMessage(source, it)
              }
            }
            .onSuccess { role ->
              commandContext.sendTranslatedMessage(
                source,
                Component.translatable(
                  "gradeway.command.role.clone.success",
                  Argument.string("role", idOrName),
                  Argument.string("name", role.name),
                ),
              )
            }
        }
      }
    }
  }
}

private fun cloneErrorMessage(
  error: CloneRoleError,
  idOrName: String,
  name: String,
): TranslatableComponent? =
  when (error) {
    CloneRoleError.Cancelled -> null
    CloneRoleError.EntityNotFound ->
      Component.translatable(
        "gradeway.command.role.clone.entityNotFound",
        Argument.string("role", idOrName),
      )
    CloneRoleError.EntityAlreadyExists ->
      Component.translatable(
        "gradeway.command.role.clone.entityAlreadyExists",
        Argument.string("name", name),
      )
    CloneRoleError.InvalidName ->
      Component.translatable(
        "gradeway.command.role.clone.invalidName",
        Argument.string("name", name),
      )
    is CloneRoleError.Unexpected ->
      Component.translatable(
        "gradeway.command.role.clone.unexpectedError",
        Argument.string("role", idOrName),
        Argument.string("error", error.throwable.message ?: "Unknown"),
      )
  }
