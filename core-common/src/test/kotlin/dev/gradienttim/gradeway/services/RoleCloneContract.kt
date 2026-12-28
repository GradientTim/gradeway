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
import dev.gradienttim.gradeway.database.models.role.*
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.event.Event
import dev.gradienttim.gradeway.events.attribute.AttributeAddEvent
import dev.gradienttim.gradeway.events.group.GroupRoleAddEvent
import dev.gradienttim.gradeway.events.permission.PermissionsAssignEvent
import dev.gradienttim.gradeway.events.role.RoleCreateEvent
import dev.gradienttim.gradeway.events.role.RoleCreatedEvent
import dev.gradienttim.gradeway.events.role.RoleParentAddEvent
import dev.gradienttim.gradeway.events.template.TemplateLinkEvent
import dev.gradienttim.gradeway.managers.subscribe
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.services.RoleService.CloneRoleError
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.*
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

abstract class RoleCloneContract(databaseDriver: () -> Driver) {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
  private val context = RenderingContext()
  private val dispatcher =
    CommandDispatcher<Actor>().apply {
      register(createGradewayCommand("gradeway", gradeway, context))
    }
  private lateinit var mod: RoleEntity

  @BeforeTest
  fun setUp() {
    mod = gradeway.roles.create(Actor.System, "mod") { weight = 50 }.orFail()
    val helper = gradeway.roles.create(Actor.System, "helper").orFail()
    val staff = gradeway.groups.create(Actor.System, "staff").orFail()
    val template = gradeway.templates.createTemplate(Actor.System, "basics").orFail()

    gradeway.roles.addParent(Actor.System, mod, helper).orFail()
    gradeway.groups.addRoleToGroup(Actor.System, staff, mod).orFail()
    gradeway.templates.linkTemplateToRole(Actor.System, template, mod).orFail()
    gradeway.rolePermissions.setPermission(Actor.System, mod, "chat.mute", true).orFail()
    gradeway.rolePermissions.setPermission(Actor.System, mod, "chat.ban", false).orFail()
    gradeway.roleAttributes
      .addAttribute(Actor.System, mod, Attribute.ofString(Key.key("chat", "prefix"), "MOD"))
      .orFail()
  }

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  private fun <T> GradewayResult<T, *>.orFail(): T = getOrElse { error(it.toString()) }

  private fun run(command: String): List<String> {
    context.messages.clear()
    dispatcher.execute("gradeway $command", Actor.Console)
    return context.messages.map { it.plainText() }
  }

  private fun contentOf(role: RoleEntity): Map<String, Set<Any>> =
    transaction(gradeway.database) {
      mapOf(
        "permissions" to
          role.permissions.loaded().map { it.permission.value to it.isEnabled }.toSet(),
        "parents" to role.parents.loaded().map { it.parent.name }.toSet(),
        "groups" to role.groups.loaded().map { it.group.name }.toSet(),
        "templates" to role.permissionTemplates.loaded().map { it.permissionTemplate.name }.toSet(),
        "attributes" to role.attributes.loaded().map { Triple(it.type, it.key, it.value) }.toSet(),
      )
    }

  private fun rowCounts(): List<Long> =
    transaction(gradeway.database) {
      listOf(
          RolesTable,
          RolePermissionsTable,
          RoleParentsTable,
          RoleGroupsTable,
          RolePermissionTemplatesTable,
          RoleAttributesTable,
        )
        .map { it.selectAll().count() }
    }

  @Test
  fun `everything that belongs to the role is copied`() {
    val copy = gradeway.roles.clone(Actor.System, "mod", "trial-mod").orFail()

    assertNotEquals(mod.id, copy.id)
    assertEquals("trial-mod", copy.name)
    assertEquals(50, copy.weight)
    val content = contentOf(copy)
    assertEquals(contentOf(mod), content)
    assertTrue(content.values.all { it.isNotEmpty() })
  }

  @Test
  fun `players track stages children and the default flag are not copied`() {
    val player = gradeway.players.create(Actor.System, UUID.randomUUID(), "Steve").orFail()
    val admin = gradeway.roles.create(Actor.System, "admin").orFail()
    gradeway.players.addRole(Actor.System, player, mod).orFail()
    gradeway.roles.addParent(Actor.System, admin, mod).orFail()
    gradeway.roles.setDefault(Actor.System, mod).orFail()

    val copy = gradeway.roles.clone(Actor.System, mod.id, "trial-mod").orFail()

    assertFalse(copy.isDefault)
    transaction(gradeway.database) {
      assertTrue(copy.children.loaded().isEmpty())
      assertEquals(listOf(mod.id), player.roles.loaded().map { it.roleId })
    }
  }

  @Test
  fun `the copy is independent of the original`() {
    val copy = gradeway.roles.clone(Actor.System, mod, "trial-mod").orFail()

    gradeway.rolePermissions.clearPermissions(Actor.System, copy).orFail()
    gradeway.roles.setWeight(Actor.System, copy, 10).orFail()

    assertTrue(gradeway.rolePermissions.hasEffectivePermission("mod", "chat.mute"))
    assertFalse(gradeway.rolePermissions.hasEffectivePermission("trial-mod", "chat.mute"))
    assertEquals(50, gradeway.roles.getEffectiveWeight("mod"))
  }

  @Test
  fun `the current state is copied even if the given entity is outdated`() {
    val outdated = gradeway.roles.findByName("mod") ?: error("no mod")
    gradeway.roles.setWeight(Actor.System, "mod", 70).orFail()

    assertEquals(70, gradeway.roles.clone(Actor.System, outdated, "trial-mod").orFail().weight)
  }

  @Test
  fun `taken names invalid names and unknown roles are rejected`() {
    val before = rowCounts()

    assertEquals(
      CloneRoleError.EntityAlreadyExists,
      gradeway.roles.clone(Actor.System, "mod", "helper").errorOrNull(),
    )
    assertEquals(
      CloneRoleError.InvalidName,
      gradeway.roles.clone(Actor.System, "mod", " ").errorOrNull(),
    )
    assertEquals(
      CloneRoleError.EntityNotFound,
      gradeway.roles.clone(Actor.System, "missing", "copy").errorOrNull(),
    )
    assertEquals(
      CloneRoleError.EntityNotFound,
      gradeway.roles.clone(Actor.System, UUID.randomUUID(), "copy").errorOrNull(),
    )
    assertEquals(before, rowCounts())
  }

  @Test
  fun `canceling any step leaves nothing behind`() {
    val cancelledTypes =
      listOf(
        RoleCreateEvent::class,
        GroupRoleAddEvent::class,
        RoleParentAddEvent::class,
        PermissionsAssignEvent::class,
        TemplateLinkEvent::class,
        AttributeAddEvent::class,
      )
    var cancelledType = cancelledTypes.first()
    val created = mutableListOf<RoleCreatedEvent>()
    gradeway.events.subscribe<RoleCreatedEvent>(this) { created += it }
    gradeway.events.subscribe<Event<*>>(this) { event ->
      if (cancelledType.isInstance(event)) {
        @Suppress("UNCHECKED_CAST")
        (event as Event<Event.CancelledResult>).result = Event.CancelledResult.Cancel
      }
    }
    val before = rowCounts()
    val logsBefore = gradeway.logs.query().count().join()

    cancelledTypes.forEach { type ->
      cancelledType = type
      assertEquals(
        CloneRoleError.Cancelled,
        gradeway.roles.clone(Actor.System, "mod", "trial-mod").errorOrNull(),
        type.simpleName,
      )
      assertEquals(before, rowCounts(), type.simpleName)
    }
    assertTrue(created.isEmpty())
    assertEquals(logsBefore, gradeway.logs.query().count().join())
  }

  @Test
  fun `everything that was copied is audited`() {
    val before = gradeway.logs.query().count().join()

    gradeway.roles.clone(Actor.System, "mod", "trial-mod").orFail()

    // The role, two permissions, and one parent, group, template and attribute.
    assertEquals(before + 7, gradeway.logs.query().count().join())
  }

  @Test
  fun `the command clones a role and reports errors`() {
    assertEquals(
      listOf("The role mod has been cloned to trial-mod."),
      run("role clone mod trial-mod"),
    )
    assertNotNull(gradeway.roles.findByName("trial-mod"))
    assertEquals(
      listOf("A role named trial-mod already exists."),
      run("role clone mod trial-mod"),
    )
    assertEquals(listOf("The role missing could not be found."), run("role clone missing copy"))

    context.deniedPermission = "gradeway.role.clone"
    assertFails { run("role clone mod copy") }
  }
}
