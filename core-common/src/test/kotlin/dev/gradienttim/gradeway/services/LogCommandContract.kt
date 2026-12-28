/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.mojang.brigadier.CommandDispatcher
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.*
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.event.HoverEvent
import net.kyori.adventure.text.flattener.ComponentFlattener
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore
import net.kyori.adventure.text.renderer.TranslatableComponentRenderer

private class RenderingContext : CommandContext<Actor> {
  val messages = mutableListOf<Component>()
  var allowed = true

  private val renderer =
    TranslatableComponentRenderer.usingTranslationSource(
      MiniMessageTranslationStore.create(Key.key("gradeway", "log-test"), MINI_MESSAGE).apply {
        registerAll(Locale.US, languages())
      },
    )

  override fun sourceToActor(source: Actor): Actor = source

  override fun hasPermission(source: Actor, permission: String): Boolean =
    allowed || permission != "gradeway.log"

  override fun sendMessage(source: Actor, component: Component) {
    messages += component
  }

  override fun sendTranslatedMessage(source: Actor, component: TranslatableComponent) {
    messages += renderer.render(component, Locale.US)
  }

  private fun languages(): Map<String, String> {
    val properties = Properties()
    LogCommandContract::class
      .java
      .classLoader
      .getResourceAsStream("languages/en.properties")!!
      .use { properties.load(it) }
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

abstract class LogCommandContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
  private val context = RenderingContext()
  private val dispatcher =
    CommandDispatcher<Actor>().apply {
      register(createGradewayCommand("gradeway", gradeway, context))
    }
  private val adminId = UUID.randomUUID()
  private val admin = Actor.Player(adminId)

  @BeforeTest
  fun setUp() {
    gradeway.players.create(Actor.System, adminId, "Admin").orFail()
  }

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun <T> GradewayResult<T, *>.orFail(): T = getOrElse { error(it.toString()) }

  private fun Component.plainText(): String {
    val text = StringBuilder()
    ComponentFlattener.basic().flatten(this) { text.append(it) }
    return text.toString()
  }

  private fun Component.descendants(): Sequence<Component> =
    sequenceOf(this) + children().asSequence().flatMap { it.descendants() }

  private fun run(command: String): List<String> {
    context.messages.clear()
    dispatcher.execute("gradeway $command", Actor.Console)
    return context.messages.map { it.plainText().replace(TIMESTAMP, "") }
  }

  /** The shown entries without the header, sorted as entries can share the same timestamp. */
  private fun entries(command: String): List<String> = run(command).drop(1).sorted()

  @Test
  fun `all entries are shown with actor action and target`() {
    gradeway.roles.create(admin, "vip").orFail()
    gradeway.roles.create(Actor.Api("shop"), "mvp").orFail()

    assertEquals("Audit log (page 1 of 1)", run("log").first())
    assertEquals(
      listOf("Admin create role vip", "api (shop) create role mvp", "system create player Admin"),
      entries("log"),
    )
  }

  @Test
  fun `a player's log contains its roles and attributes`() {
    val steve = gradeway.players.create(Actor.System, UUID.randomUUID(), "Steve").orFail()
    val vip = gradeway.roles.create(Actor.System, "vip").orFail()
    gradeway.players.addRole(admin, steve, vip).orFail()
    gradeway.playerAttributes
      .addAttribute(admin, steve, Attribute.ofString(Key.key("chat", "prefix"), "VIP"))
      .orFail()
    gradeway.playerAttributes.removeAttribute(admin, steve, Key.key("chat", "prefix")).orFail()

    assertEquals("Changes to Steve (page 1 of 1)", run("log player Steve").first())
    assertEquals(
      listOf(
        "Admin create player_attribute Steve / chat:prefix",
        "Admin create player_role Steve / vip",
        "Admin delete player_attribute Steve / chat:prefix",
        "system create player Steve",
      ),
      entries("log player Steve"),
    )
    assertEquals(listOf("system create player Admin"), entries("log player Admin"))
  }

  @Test
  fun `a role's log contains its attributes`() {
    val vip = gradeway.roles.create(Actor.System, "vip").orFail()
    gradeway.roles.create(Actor.System, "mvp").orFail()
    gradeway.roleAttributes
      .addAttribute(admin, vip, Attribute.ofString(Key.key("chat", "prefix"), "VIP"))
      .orFail()

    assertEquals(
      listOf("Admin create role_attribute vip / chat:prefix", "system create role vip"),
      entries("log role vip"),
    )
  }

  @Test
  fun `an actor's log contains only what that player changed`() {
    gradeway.roles.create(admin, "vip").orFail()
    gradeway.roles.create(Actor.System, "mvp").orFail()

    assertEquals("Changes made by Admin (page 1 of 1)", run("log actor Admin").first())
    assertEquals(listOf("Admin create role vip"), entries("log actor Admin"))
  }

  @Test
  fun `deleted entities keep their name and can be found by id`() {
    val vip = gradeway.roles.create(Actor.System, "vip").orFail()
    gradeway.roles.delete(admin, vip.id).orFail()

    assertEquals(
      listOf("Admin delete role vip", "system create role vip"),
      entries("log role ${vip.id}"),
    )
    assertEquals(listOf("The role vip could not be found."), run("log role vip"))
    assertEquals(listOf("The player vip could not be found."), run("log player vip"))
    assertEquals(listOf("The player vip could not be found."), run("log actor vip"))
  }

  @Test
  fun `the changed values are shown on hover`() {
    gradeway.roles.create(Actor.System, "vip").orFail()
    gradeway.roles.setWeight(admin, "vip", 25).orFail()

    run("log actor Admin")
    val hover = context.messages.last().descendants().firstNotNullOf { it.hoverEvent() }

    assertEquals(HoverEvent.Action.SHOW_TEXT, hover.action())
    assertContains((hover.value() as Component).plainText(), Regex("""weight: -?\d+ → 25"""))
  }

  @Test
  fun `long logs are split into pages`() {
    repeat(12) { index -> gradeway.roles.create(admin, "role$index").orFail() }

    val firstPage = run("log actor Admin")
    assertEquals("Changes made by Admin (page 1 of 2)", firstPage.first())
    assertEquals(12, firstPage.size)
    assertEquals("... and 2 more", firstPage.last())
    assertEquals(
      ClickEvent.runCommand("/gradeway log actor $adminId 2"),
      context.messages.last().descendants().firstNotNullOf { it.clickEvent() },
    )

    val secondPage = run("log actor Admin 2")
    assertEquals("Changes made by Admin (page 2 of 2)", secondPage.first())
    assertEquals(3, secondPage.size)
    assertEquals(
      12,
      (firstPage.drop(1).dropLast(1) + secondPage.drop(1)).toSet().size,
    )
    assertEquals(secondPage, run("log actor Admin 99"))
  }

  @Test
  fun `an empty log and missing permissions are handled`() {
    assertEquals(listOf("No audit log entries found."), run("log actor Admin"))

    context.allowed = false
    assertFails { run("log") }
  }

  private companion object {
    val TIMESTAMP = Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2} UTC """)
  }
}
