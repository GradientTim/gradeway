/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.command.context.CommandContext
import java.util.*
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.flattener.ComponentFlattener
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore
import net.kyori.adventure.text.renderer.TranslatableComponentRenderer

/** Renders messages with the English language file, as a player would see them. */
internal class RenderingContext : CommandContext<Actor> {
  val messages = mutableListOf<Component>()
  var deniedPermission: String? = null

  private val renderer =
    TranslatableComponentRenderer.usingTranslationSource(
      MiniMessageTranslationStore.create(Key.key("gradeway", "command-test"), MINI_MESSAGE).apply {
        registerAll(Locale.US, languages())
      },
    )

  override fun sourceToActor(source: Actor): Actor = source

  override fun hasPermission(source: Actor, permission: String): Boolean =
    permission != deniedPermission

  override fun sendMessage(source: Actor, component: Component) {
    messages += component
  }

  override fun sendTranslatedMessage(source: Actor, component: TranslatableComponent) {
    messages += renderer.render(component, Locale.US)
  }

  private fun languages(): Map<String, String> {
    val properties = Properties()
    RenderingContext::class.java.classLoader.getResourceAsStream("languages/en.properties")!!.use {
      properties.load(it)
    }
    return properties.entries.associate { (key, value) -> key.toString() to value.toString() }
  }

  private companion object {
    val MINI_MESSAGE =
      MiniMessage.builder()
        .editTags { builder ->
          builder.tag("prefix", Tag.inserting(Component.empty()))
          builder.tag("primary", Tag.styling {})
          builder.tag("secondary", Tag.styling {})
        }
        .build()
  }
}

internal fun Component.plainText(): String {
  val text = StringBuilder()
  ComponentFlattener.basic().flatten(this) { text.append(it) }
  return text.toString()
}

internal fun Component.descendants(): Sequence<Component> =
  sequenceOf(this) + children().asSequence().flatMap { it.descendants() }
