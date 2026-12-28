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
import dev.gradienttim.gradeway.commands.createGradewayCommand
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.PermissionEntries
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.*
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent

abstract class RoleDiffContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
  private val context = RenderingContext()
  private val dispatcher =
    CommandDispatcher<Actor>().apply {
      register(createGradewayCommand("gradeway", gradeway, context))
    }
  private lateinit var mod: RoleEntity
  private lateinit var admin: RoleEntity

  @BeforeTest
  fun setUp() {
    mod = gradeway.roles.create(Actor.System, "mod").orFail()
    admin = gradeway.roles.create(Actor.System, "admin").orFail()
  }

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun <T> GradewayResult<T, *>.orFail(): T = getOrElse { error(it.toString()) }

  private fun RoleEntity.set(permission: String, enabled: Boolean = true) {
    gradeway.rolePermissions.setPermission(Actor.System, this, permission, enabled).orFail()
  }

  private fun RoleEntity.inherit(parent: RoleEntity) {
    gradeway.roles.addParent(Actor.System, this, parent).orFail()
  }

  private fun PermissionEntries.values(): List<String> =
    allowed.map { "+${it.value}" } + denied.map { "-${it.value}" }

  private fun diff(): Pair<List<String>, List<String>> =
    gradeway.permissions.diffRolePermissions(mod, admin).let {
      it.onlyInFirst.values() to it.onlyInSecond.values()
    }

  private fun run(command: String): List<String> {
    context.messages.clear()
    dispatcher.execute("gradeway $command", Actor.Console)
    return context.messages.map { it.plainText() }
  }

  @Test
  fun `only what one role has is part of the diff`() {
    listOf(mod, admin).forEach { it.set("chat.use") }
    mod.set("chat.mute")
    admin.set("server.stop")
    admin.set("server.debug", false)

    assertEquals(listOf("+chat.mute") to listOf("+server.stop", "-server.debug"), diff())
  }

  @Test
  fun `inherited permissions count`() {
    val helper = gradeway.roles.create(Actor.System, "helper").orFail()
    val staff = gradeway.groups.create(Actor.System, "staff").orFail()
    val template = gradeway.templates.createTemplate(Actor.System, "basics").orFail()
    helper.set("chat.warn")
    helper.set("chat.use")
    gradeway.groupPermissions.setPermission(Actor.System, staff, "staff.chat").orFail()
    gradeway.permissions
      .createPermission(Actor.System, "basics.home", PermissionEntity.Type.EQUALS)
      .orFail()
    gradeway.templates.addPermissionToTemplate(Actor.System, "basics", "basics.home").orFail()
    mod.inherit(helper)
    gradeway.groups.addRoleToGroup(Actor.System, staff, mod).orFail()
    gradeway.templates.linkTemplateToRole(Actor.System, template, mod).orFail()
    admin.set("chat.use")

    assertEquals(
      listOf("+basics.home", "+chat.warn", "+staff.chat") to emptyList(),
      diff(),
    )
  }

  @Test
  fun `a permission allowed for one role and denied for the other is on both sides`() {
    mod.set("chat.ban", false)
    admin.set("chat.ban")

    assertEquals(listOf("-chat.ban") to listOf("+chat.ban"), diff())
  }

  @Test
  fun `overridden entries are left out`() {
    val base = gradeway.roles.create(Actor.System, "base").orFail()
    base.set("chat.ban", false)
    base.set("chat.mute")
    mod.inherit(base)
    mod.set("chat.ban")
    mod.set("chat.mute", false)

    assertEquals(listOf("+chat.ban", "-chat.mute") to emptyList(), diff())
  }

  @Test
  fun `patterns are compared as stored`() {
    gradeway.permissions
      .createPermission(Actor.System, "chat.", PermissionEntity.Type.STARTS_WITH)
      .orFail()
    mod.set("chat.")
    admin.set("chat.mute")

    assertEquals(listOf("+chat.") to listOf("+chat.mute"), diff())
  }

  @Test
  fun `unknown roles have no diff`() {
    assertNull(gradeway.permissions.diffRolePermissions(mod.id, UUID.randomUUID()))
    assertNull(gradeway.permissions.diffRolePermissions(UUID.randomUUID(), mod.id))
    assertTrue(gradeway.permissions.diffRolePermissions(mod.id, admin.id)?.isEmpty == true)
  }

  @Test
  fun `the command shows an overview`() {
    assertEquals(listOf("mod and admin don't differ."), run("role diff mod admin"))

    listOf("server.stop", "server.reload", "chat.ban").forEach { admin.set(it) }
    mod.set("chat.ban", false)
    mod.set("chat.mute")
    gradeway.roles.setWeight(Actor.System, "admin", 100).orFail()

    assertEquals(
      listOf("mod → admin", "Weight: 0 → 100", "Permissions: +2 -1 1 changed"),
      run("role diff mod admin"),
    )
    val summary = context.messages.last()
    assertEquals(
      ClickEvent.runCommand("/gradeway role diff ${mod.id} ${admin.id} permissions"),
      summary.descendants().firstNotNullOf { it.clickEvent() },
    )
    val hover = summary.descendants().firstNotNullOf { it.hoverEvent() }.value() as Component
    assertContains(hover.plainText(), "+ server.stop")
    assertEquals(listOf("The role missing could not be found."), run("role diff mod missing"))

    context.deniedPermission = "gradeway.role.diff"
    assertFails { run("role diff mod admin") }
  }

  @Test
  fun `the command lists the differences of a category`() {
    admin.set("server.stop")
    admin.set("server.debug", false)
    admin.set("chat.ban")
    mod.set("chat.ban", false)
    mod.set("chat.mute")

    assertEquals(
      listOf(
        "mod → admin: Permissions (page 1 of 1)",
        "~ chat.ban: denied → allowed",
        "+ server.debug (denied)",
        "+ server.stop",
        "- chat.mute",
      ),
      run("role diff mod admin permissions"),
    )
    assertEquals(
      listOf("mod → admin: Groups (no differences)"),
      run("role diff mod admin groups"),
    )
  }

  private fun addPrefix(role: RoleEntity, value: String) {
    gradeway.roleAttributes
      .addAttribute(Actor.System, role, Attribute.ofString(Key.key("chat", "prefix"), value))
      .orFail()
  }

  @Test
  fun `weight attributes parents groups and templates are compared`() {
    val helper = gradeway.roles.create(Actor.System, "helper").orFail()
    val shared = gradeway.groups.create(Actor.System, "shared").orFail()
    val staff = gradeway.groups.create(Actor.System, "staff").orFail()
    val template = gradeway.templates.createTemplate(Actor.System, "basics").orFail()
    listOf(mod, admin).forEach {
      gradeway.groups.addRoleToGroup(Actor.System, shared, it).orFail()
    }
    mod.inherit(helper)
    addPrefix(mod, "MOD")
    addPrefix(admin, "ADMIN")
    gradeway.groups.addRoleToGroup(Actor.System, staff, admin).orFail()
    gradeway.templates.linkTemplateToRole(Actor.System, template, admin).orFail()
    gradeway.roles.setWeight(Actor.System, "mod", 50).orFail()
    gradeway.roles.setWeight(Actor.System, "admin", 100).orFail()

    val diff = gradeway.roles.diff(mod, admin)
    assertFalse(diff.isEmpty)
    assertEquals(50 to 100, diff.first.weight to diff.second.weight)
    assertEquals(listOf(helper.id), diff.first.parents.map { it.id })
    assertEquals(listOf(staff.id), diff.second.groups.map { it.id })
    assertEquals(listOf(template.id), diff.second.templates.map { it.id })
    assertEquals(
      listOf(
        "mod → admin",
        "Weight: 50 → 100",
        "Attributes: 1 changed",
        "Parents: -1",
        "Groups: +1",
        "Templates: +1",
      ),
      run("role diff mod admin"),
    )
    assertEquals("~ chat:prefix: MOD → ADMIN", run("role diff mod admin attributes").last())
    assertEquals("- helper", run("role diff mod admin parents").last())
    assertEquals("+ staff", run("role diff mod admin groups").last())
    assertEquals("+ basics", run("role diff mod admin templates").last())

    gradeway.roleAttributes.clearAttributes(Actor.System, "mod").orFail()
    assertEquals("+ chat:prefix: ADMIN", run("role diff mod admin attributes").last())
  }

  @Test
  fun `inherited attributes and weights count`() {
    val helper = gradeway.roles.create(Actor.System, "helper").orFail()
    val staff = gradeway.groups.create(Actor.System, "staff") { defaultWeight = 20 }.orFail()
    addPrefix(helper, "STAFF")
    addPrefix(admin, "STAFF")
    mod.inherit(helper)
    gradeway.groups.addRoleToGroup(Actor.System, staff, mod).orFail()

    val diff = gradeway.roles.diff(mod.id, admin.id) ?: error("no diff")
    assertTrue(diff.first.attributes.isEmpty())
    assertTrue(diff.second.attributes.isEmpty())
    assertEquals(20 to 0, diff.first.weight to diff.second.weight)
    assertNull(gradeway.roles.diff(mod.id, UUID.randomUUID()))
  }

  @Test
  fun `a different weight alone is a difference`() {
    assertTrue(gradeway.roles.diff(mod, admin).isEmpty)
    gradeway.roles.setWeight(Actor.System, "admin", 5).orFail()
    assertFalse(gradeway.roles.diff(mod, admin).isEmpty)
  }

  @Test
  fun `long categories are split into pages`() {
    gradeway.rolePermissions
      .setPermissions(Actor.System, mod, (10..21).associate { "node.$it" to true })
      .orFail()

    run("role diff mod admin")
    val hover =
      context.messages.last().descendants().firstNotNullOf { it.hoverEvent() }.value() as Component
    assertContains(hover.plainText(), "... and 7 more")

    val firstPage = run("role diff mod admin permissions")
    assertEquals("mod → admin: Permissions (page 1 of 2)", firstPage.first())
    assertEquals(12, firstPage.size)
    assertEquals("- node.10", firstPage[1])
    assertEquals("... and 2 more", firstPage.last())
    assertEquals(
      ClickEvent.runCommand("/gradeway role diff ${mod.id} ${admin.id} permissions 2"),
      context.messages.last().descendants().firstNotNullOf { it.clickEvent() },
    )

    val secondPage = run("role diff mod admin permissions 2")
    assertEquals(
      listOf("mod → admin: Permissions (page 2 of 2)", "- node.20", "- node.21"),
      secondPage,
    )
    assertEquals(secondPage, run("role diff mod admin permissions 99"))
  }
}
