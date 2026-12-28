/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.mojang.brigadier.CommandDispatcher
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.command.context.CommandContext
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.*
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TranslatableComponent
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

private data class Sender(val actor: Actor, val senderId: UUID? = null)

private class RecordingContext : CommandContext<Sender> {
  val keys = mutableListOf<String>()

  override fun sourceToUUID(source: Sender): UUID =
    source.senderId ?: (source.actor as? Actor.Player)?.uniqueId ?: CommandContext.EMPTY_UUID

  override fun sourceToActor(source: Sender): Actor = source.actor

  override fun hasPermission(source: Sender, permission: String): Boolean = true

  override fun sendMessage(source: Sender, component: Component) = Unit

  override fun sendTranslatedMessage(source: Sender, component: TranslatableComponent) {
    keys += component.key()
  }
}

abstract class WeightLimitContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
  private val context = RecordingContext()
  private val dispatcher =
    CommandDispatcher<Sender>().apply {
      register(createGradewayCommand("gradeway", gradeway, context))
    }
  private val moderatorId = UUID.randomUUID()
  private val moderator = Sender(Actor.Player(moderatorId))
  private val memberId = UUID.randomUUID()

  @BeforeTest
  fun setUp() {
    createRole("admin", 100)
    createRole("mod", 50)
    createRole("vip", 10)
    createPlayer(moderatorId, "moderator", "mod")
    createPlayer(memberId, "member")
  }

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun <T> GradewayResult<T, *>.orFail(): T = getOrElse { error(it.toString()) }

  private fun createRole(name: String, weight: Int = -1) {
    gradeway.roles.create(Actor.System, name).orFail()
    if (weight != -1) gradeway.roles.setWeight(Actor.System, name, weight).orFail()
  }

  private fun createPlayer(id: UUID, name: String, role: String? = null) {
    gradeway.players.create(Actor.System, id, name).orFail()
    if (role != null) giveRole(name, role)
  }

  private fun giveRole(player: String, role: String) {
    gradeway.players
      .addRole(Actor.System, player, gradeway.roles.findByName(role) ?: error("no role $role"))
      .orFail()
  }

  private fun addToGroup(group: String, role: String) {
    gradeway.groups
      .addRoleToGroup(Actor.System, group, gradeway.roles.findByName(role) ?: error("no $role"))
      .orFail()
  }

  private fun run(command: String, sender: Sender = moderator): String {
    context.keys.clear()
    dispatcher.execute("gradeway $command", sender)
    return context.keys.last().removePrefix("gradeway.command.")
  }

  private fun rolesOf(player: String): Set<String> =
    transaction(gradeway.database) {
      gradeway.players.findByName(player)!!.roles.loaded().map { it.role.name }.toSet()
    }

  @Test
  fun `only lower roles can be given and taken`() {
    assertEquals("player.addRole.success", run("player modify member roles add vip"))
    assertEquals("player.removeRole.success", run("player modify member roles remove vip"))
    assertEquals("weight.role", run("player modify member roles add mod"))
    assertEquals("weight.role", run("player modify member roles add admin"))
    assertEquals("weight.role", run("player modify member roles add admin 1D"))
    assertEquals(emptySet(), rolesOf("member"))
  }

  @Test
  fun `only lower players can be managed`() {
    createPlayer(UUID.randomUUID(), "peer", "mod")
    createPlayer(UUID.randomUUID(), "boss", "admin")

    for (player in listOf("peer", "boss")) {
      assertEquals("weight.player", run("player modify $player roles add vip"))
      assertEquals("weight.player", run("player modify $player roles clearPrimary"))
      assertEquals("weight.player", run("player modify $player permissions set some.node"))
      assertEquals("weight.player", run("player modify $player permissions clear"))
      assertEquals("weight.player", run("player modify $player setWeight 1"))
      assertEquals("weight.player", run("player delete $player"))
    }
  }

  @Test
  fun `only lower roles without higher parents can be cloned`() {
    createRole("trainee", 5)
    gradeway.roles
      .addParent(Actor.System, "trainee", gradeway.roles.findByName("admin") ?: error("no admin"))
      .orFail()

    assertEquals("role.clone.success", run("role clone vip vip2"))
    assertEquals("weight.role", run("role clone mod mod2"))
    assertEquals("weight.role", run("role clone admin admin2"))
    assertEquals("weight.role", run("role clone trainee trainee2"))
    assertNull(gradeway.roles.findByName("trainee2"))
    assertEquals("role.clone.success", run("role clone admin admin2", Sender(Actor.Console)))
  }

  @Test
  fun `players cannot manage themselves`() {
    assertEquals("weight.self", run("player modify moderator roles add vip"))
    assertEquals("weight.self", run("player modify $moderatorId permissions set some.node"))
    assertEquals("weight.self", run("player modify moderator setWeight 10"))
  }

  @Test
  fun `new weights have to be lower than the own weight`() {
    assertEquals("player.setWeight.success", run("player modify member setWeight 49"))
    assertEquals("weight.valueTooHigh", run("player modify member setWeight 50"))
    assertEquals("role.setWeight.success", run("role modify vip setWeight 49"))
    assertEquals("weight.valueTooHigh", run("role modify vip setWeight 50"))
    assertEquals("weight.valueTooHigh", run("group create staff 50"))
    assertEquals("group.create.success", run("group create staff 49"))
    assertEquals("weight.valueTooHigh", run("group modify staff setDefaultWeight 50"))
  }

  @Test
  fun `unsetting a weight cannot reveal a higher one`() {
    createPlayer(UUID.randomUUID(), "hidden", "admin")
    gradeway.players.setWeight(Actor.System, "hidden", 1).orFail()

    assertEquals("weight.valueTooHigh", run("player modify hidden setWeight -1"))
  }

  @Test
  fun `higher and equal roles cannot be changed`() {
    for (role in listOf("mod", "admin")) {
      assertEquals("weight.role", run("role modify $role permissions set some.node"))
      assertEquals("weight.role", run("role modify $role setName other"))
      assertEquals("weight.role", run("role modify $role setWeight 1"))
      assertEquals("weight.role", run("role modify $role parents add vip"))
      assertEquals("weight.role", run("role modify vip parents add $role"))
      assertEquals("weight.role", run("role modify vip children add $role"))
      assertEquals("weight.role", run("role modify $role children add vip"))
      assertEquals("weight.role", run("role default set $role"))
      assertEquals("weight.role", run("role delete $role"))
    }
    assertEquals("role.setPermission.success", run("role modify vip permissions set some.node"))
  }

  @Test
  fun `roles inherited by a higher role or by the actor cannot be changed`() {
    createRole("base", 1)
    val base = gradeway.roles.findByName("base")!!
    gradeway.roles.addParent(Actor.System, "admin", base.id).orFail()
    assertEquals("weight.affectsHigher", run("role modify base permissions set some.node"))

    giveRole("moderator", "vip")
    assertEquals("weight.affectsSelf", run("role modify vip permissions set some.node"))
  }

  @Test
  fun `groups used by a higher role cannot be changed`() {
    gradeway.groups.create(Actor.System, "staff").orFail()
    assertEquals("group.setPermission.success", run("group modify staff permissions set a.b"))
    assertEquals("group.addRole.success", run("group modify staff roles add vip"))

    addToGroup("staff", "admin")
    assertEquals("weight.affectsHigher", run("group modify staff permissions set c.d"))
    assertEquals("weight.affectsHigher", run("group modify staff roles remove vip"))
    assertEquals("weight.affectsHigher", run("group delete staff"))
  }

  @Test
  fun `templates and permissions used by a higher role cannot be changed`() {
    gradeway.permissions
      .createPermission(Actor.System, "some.node", PermissionEntity.Type.EQUALS)
      .orFail()
    gradeway.templates.createTemplate(Actor.System, "kit").orFail()
    assertEquals(
      "permissionTemplate.addPermission.success",
      run("permission template modify kit permissions add some.node"),
    )

    gradeway.groups.create(Actor.System, "staff").orFail()
    addToGroup("staff", "admin")
    gradeway.templates.linkTemplateToGroup(Actor.System, "kit", "staff").orFail()

    assertEquals(
      "weight.affectsHigher",
      run("permission template modify kit permissions remove some.node"),
    )
    assertEquals("weight.affectsHigher", run("permission template delete kit"))
    assertEquals("weight.affectsHigher", run("permission modify some.node setValue other.node"))
    assertEquals("weight.affectsHigher", run("permission remove some.node"))
  }

  @Test
  fun `bypass permissions cannot be granted`() {
    gradeway.permissions
      .createPermission(Actor.System, "gradeway.", PermissionEntity.Type.STARTS_WITH)
      .orFail()
    gradeway.permissions
      .createPermission(Actor.System, "gradeway.b", PermissionEntity.Type.EQUALS)
      .orFail()
    gradeway.templates.createTemplate(Actor.System, "kit").orFail()
    gradeway.templates.addPermissionToTemplate(Actor.System, "kit", "gradeway.").orFail()

    for (permission in listOf("\"*\"", "\"gradeway.*\"", "gradeway.bypass.weight", "gradeway.")) {
      assertEquals("weight.permission", run("player modify member permissions set $permission"))
      assertEquals("weight.permission", run("role modify vip permissions set $permission true"))
    }
    assertEquals("weight.permission", run("player modify member permissions template link kit"))
    assertEquals("weight.permission", run("role modify vip permissions template apply kit"))
    assertEquals("weight.permission", run("permission modify gradeway.b setType starts_with"))
  }

  @Test
  fun `roles and players with a bypass permission are protected without a weight`() {
    createRole("owner")
    gradeway.rolePermissions.setPermission(Actor.System, "owner", "*", true).orFail()
    createPlayer(UUID.randomUUID(), "founder", "owner")

    assertEquals("weight.role", run("player modify member roles add owner"))
    assertEquals("weight.player", run("player modify founder roles remove owner"))
  }

  @Test
  fun `promote and demote are limited to lower roles`() {
    gradeway.tracks.createTrack(Actor.System, "ranks").orFail()
    listOf("vip", "admin").forEach { role ->
      gradeway.tracks.addStage(Actor.System, "ranks", gradeway.roles.findByName(role)!!.id).orFail()
    }

    assertEquals("weight.self", run("track promote moderator ranks"))
    assertEquals("track.promote.success", run("track promote member ranks"))
    assertEquals("weight.role", run("track promote member ranks"))
    assertEquals(setOf("vip"), rolesOf("member"))
    assertEquals("weight.role", run("track modify ranks stages remove vip"))
    assertEquals("weight.role", run("track delete ranks"))

    gradeway.tracks
      .promotePlayer(
        Actor.System,
        gradeway.players.findByName("member")!!,
        gradeway.tracks.findTrackByIdOrSlug("ranks")!!,
      )
      .orFail()
    gradeway.players.setWeight(Actor.System, "member", 1).orFail()
    assertEquals("weight.role", run("track demote member ranks"))
  }

  @Test
  fun `backups and migrations need the bypass permission`() {
    assertEquals("weight.bypassRequired", run("backup import file"))
    assertEquals("weight.bypassRequired", run("migrate luckperms file"))
  }

  @Test
  fun `players without a weight cannot manage anyone`() {
    val newcomer = Sender(Actor.Player(UUID.randomUUID()))
    createPlayer((newcomer.actor as Actor.Player).uniqueId, "newcomer")
    createRole("plain")

    assertEquals("weight.player", run("player modify member roles add plain", newcomer))
    assertEquals("weight.role", run("role modify plain permissions set a.b", newcomer))
  }

  @Test
  fun `bypass permissions skip the check`() {
    for (permission in listOf("*", "gradeway.*", "gradeway.bypass.weight")) {
      gradeway.playerPermissions.setPermission(Actor.System, "moderator", permission, true).orFail()
      assertEquals("player.addRole.success", run("player modify member roles add admin"))
      assertEquals("player.removeRole.success", run("player modify member roles remove admin"))
      gradeway.playerPermissions.unsetPermission(Actor.System, "moderator", permission).orFail()
      assertEquals("weight.role", run("player modify member roles add admin"))
    }
  }

  @Test
  fun `the console is not limited`() {
    assertEquals(
      "player.addRole.success",
      run("player modify moderator roles add admin", Sender(Actor.Console)),
    )
  }

  @Test
  fun `running as a higher player does not lift the limit of the sender`() {
    val adminId = UUID.randomUUID()
    createPlayer(adminId, "boss", "admin")

    assertEquals(
      "weight.role",
      run("player modify member roles add mod", Sender(Actor.Player(adminId), moderatorId)),
    )
  }

  @Test
  fun `the limit is checked again when a job is confirmed`() {
    assertEquals("gradeway.confirmation.request.success", run("player delete member"))
    gradeway.players.setWeight(Actor.System, "member", 100).orFail()

    val job = gradeway.confirmations.jobs.single()
    context.keys.clear()
    gradeway.confirmations.confirm(moderatorId, job.id).orFail()

    assertContains(context.keys, "gradeway.command.weight.player")
    assertNotNull(gradeway.players.findById(memberId))
  }

  @Test
  fun `a denied bypass permission does not skip the check`() {
    gradeway.playerPermissions.setPermission(Actor.System, "moderator", "*", true).orFail()
    gradeway.playerPermissions
      .setPermission(Actor.System, "moderator", "gradeway.bypass.weight", false)
      .orFail()

    assertEquals("weight.role", run("player modify member roles add admin"))
  }

  @Test
  fun `players stay protected while their bypass permission is denied`() {
    createRole("owner")
    gradeway.rolePermissions.setPermission(Actor.System, "owner", "*", true).orFail()
    giveRole("member", "owner")
    gradeway.playerPermissions.setPermission(Actor.System, "member", "*", false).orFail()

    assertEquals("weight.player", run("player modify member permissions unset \"*\""))
  }

  @Test
  fun `why tells denied and unset permissions apart`() {
    val console = Sender(Actor.Console)
    assertEquals("why.notGranted", run("why member some.node", console))

    gradeway.playerPermissions.setPermission(Actor.System, "member", "some.node", false).orFail()
    run("why member some.node", console)
    assertContains(context.keys, "gradeway.command.why.deniedHeader")

    gradeway.playerPermissions.setPermission(Actor.System, "member", "some.node", true).orFail()
    run("why member some.node", console)
    assertContains(context.keys, "gradeway.command.why.header")
  }
}
