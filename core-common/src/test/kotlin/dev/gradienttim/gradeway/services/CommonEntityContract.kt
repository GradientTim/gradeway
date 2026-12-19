/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.query.fields.*
import dev.gradienttim.gradeway.query.option.OrderDirection
import dev.gradienttim.gradeway.utilities.result.getOrElse
import kotlinx.serialization.json.jsonPrimitive
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.test.*

abstract class CommonEntityContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun createPlayer(name: String): PlayerEntity =
        gradeway.players.create(Actor.System, UUID.randomUUID(), name).getOrElse { error(it.toString()) }

    private fun createRole(name: String): RoleEntity =
        gradeway.roles.create(Actor.System, name).getOrElse { error(it.toString()) }

    @Test
    fun `relations can be queried outside of a transaction`() {
        val player = createPlayer("anna")
        val role = createRole("admin")
        gradeway.players.addRole(Actor.System, player, role).getOrElse { error(it.toString()) }
        gradeway.players.setPrimaryRole(Actor.System, player, role).getOrElse { error(it.toString()) }
        role.setPermission(Actor.System, "gradeway.test").getOrElse { error(it.toString()) }

        val reloaded = assertNotNull(gradeway.players.findById(player.id))
        val playerRole = reloaded.roles.items().join().single()

        assertEquals(role.id, reloaded.primaryRoleId)
        assertEquals("admin", reloaded.primaryRole?.name)
        assertEquals("anna", playerRole.player.name)
        assertEquals(
            listOf("gradeway.test"),
            playerRole.role.permissions.items().join().map { it.permission.value },
        )
    }

    @Test
    fun `entities of the same row are equal`() {
        val role = createRole("admin")
        val player = createPlayer("anna")
        gradeway.players.addRole(Actor.System, player, role).getOrElse { error(it.toString()) }

        val reloaded = assertNotNull(gradeway.roles.findById(role.id))

        assertEquals<Any>(role, reloaded)
        assertEquals(role.hashCode(), reloaded.hashCode())
        assertEquals(player.roles.items().join().single(), player.roles.items().join().single())
        assertNotEquals(role, createRole("member"))
    }

    @Test
    fun `an attribute snapshot contains its id`() {
        val role = createRole("admin")
        role.addAttribute(Actor.System, Attribute.ofString(Key.key("gradeway", "prefix"), "[A]"))
            .getOrElse { error(it.toString()) }

        val attribute = role.attributes.items().join().single()
        val snapshot = attribute.snapshot()

        assertEquals(attribute.id.toString(), snapshot.getValue("id").jsonPrimitive.content)
        assertEquals("[A]", snapshot.getValue("value").jsonPrimitive.content)
    }

    @Test
    fun `relations only contain rows of their owner and can be filtered`() {
        val player = createPlayer("anna")
        val otherPlayer = createPlayer("ben")
        val admin = createRole("admin")
        val member = createRole("member")
        listOf(player to admin, player to member, otherPlayer to admin).forEach { (owner, role) ->
            gradeway.players.addRole(Actor.System, owner, role).getOrElse { error(it.toString()) }
        }

        assertEquals(2, player.roles.count().join())
        assertEquals(1, otherPlayer.roles.count().join())
        assertEquals(member.id, player.roles.where(PlayerRoleFields.roleId, member.id).first().join()?.roleId)
        assertFalse(otherPlayer.roles.where(PlayerRoleFields.roleId, member.id).exists().join())
        assertEquals(2, player.roles.whereNull(PlayerRoleFields.untilAt).count().join())
    }

    @Test
    fun `every relation can be queried`() {
        val parent = createRole("parent")
        val role = createRole("role")
        val player = createPlayer("anna")
        val group = gradeway.groups.create(Actor.System, "group").getOrElse { error(it.toString()) }
        val template = gradeway.templates.createTemplate(Actor.System, "template").getOrElse { error(it.toString()) }
        gradeway.roles.addParent(Actor.System, role, parent).getOrElse { error(it.toString()) }
        role.addGroup(Actor.System, group).getOrElse { error(it.toString()) }
        listOf(player, role, group).forEach { holder ->
            holder.setPermission(Actor.System, "gradeway.test", false).getOrElse { error(it.toString()) }
        }
        player.linkTemplate(Actor.System, template).getOrElse { error(it.toString()) }
        role.linkTemplate(Actor.System, template).getOrElse { error(it.toString()) }
        group.linkTemplate(Actor.System, template).getOrElse { error(it.toString()) }
        val key = Key.key("gradeway", "prefix")
        player.addAttribute(Actor.System, Attribute.ofString(key, "[P]")).getOrElse { error(it.toString()) }

        assertEquals(parent.id, role.parents.first().join()?.parentId)
        assertEquals(role.id, parent.children.first().join()?.childId)
        assertEquals(group.id, role.groups.first().join()?.groupId)
        assertEquals(listOf(role.id), group.roles.items().join().map { it.id })
        assertEquals(1, player.permissions.where(PlayerPermissionFields.isEnabled, false).count().join())
        assertEquals(1, role.permissions.where(RolePermissionFields.isEnabled, false).count().join())
        assertEquals(1, group.permissions.where(GroupPermissionFields.isEnabled, false).count().join())
        assertEquals(template.id, player.permissionTemplates.last().join()?.permissionTemplateId)
        assertEquals(template.id, role.permissionTemplates.last().join()?.permissionTemplateId)
        assertEquals(template.id, group.permissionTemplates.last().join()?.permissionTemplateId)
        assertEquals("[P]", player.attributes.where(PlayerAttributeFields.key, key).first().join()?.value)
        assertEquals(0, template.permissions.count().join())
    }

    @Test
    fun `queries join the current transaction`() {
        val player = createPlayer("anna")
        val role = createRole("admin")

        transaction(gradeway.database) {
            gradeway.players.addRole(Actor.System, player, role).getOrElse { error(it.toString()) }
            assertEquals(listOf(role.id), player.roles.items().get(10, TimeUnit.SECONDS).map { it.roleId })
            rollback()
        }

        assertEquals(0, player.roles.count().join())
    }

    @Test
    fun `services can be queried by their fields`() {
        listOf("alpha", "beta").forEach { name ->
            createRole(name)
            gradeway.groups.create(Actor.System, name).getOrElse { error(it.toString()) }
            gradeway.tracks.createTrack(Actor.System, name).getOrElse { error(it.toString()) }
            gradeway.templates.createTemplate(Actor.System, name).getOrElse { error(it.toString()) }
        }

        assertEquals("beta", gradeway.roles.query().where(RoleFields.name, "beta").first().join()?.name)
        assertEquals("beta", gradeway.groups.query().where(GroupFields.name, "beta").first().join()?.name)
        assertEquals("beta", gradeway.tracks.query().where(TrackFields.slug, "beta").first().join()?.slug)
        assertEquals(
            listOf("beta", "alpha"),
            gradeway.templates.query()
                .orderBy(PermissionTemplateFields.name, OrderDirection.DESCENDING)
                .items().join().map { it.name },
        )
    }

    @Test
    fun `attribute and permission services can be queried across their owners`() {
        val key = Key.key("gradeway:prefix")
        val permission = gradeway.permissions.createPermission(Actor.System, "gradeway.test.query")
            .getOrElse { error(it.toString()) }
        val roles = listOf(createRole("first"), createRole("second"))
        roles.forEach { role ->
            gradeway.roleAttributes.addAttribute(Actor.System, role, Attribute.ofString(key, role.name))
                .getOrElse { error(it.toString()) }
            gradeway.rolePermissions.setPermission(Actor.System, role, permission.value)
                .getOrElse { error(it.toString()) }
        }
        val player = gradeway.players.create(Actor.System, UUID.randomUUID(), "player")
            .getOrElse { error(it.toString()) }
        gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(key, "own"))
            .getOrElse { error(it.toString()) }
        gradeway.playerPermissions.setPermission(Actor.System, player, permission.value)
            .getOrElse { error(it.toString()) }
        val group = gradeway.groups.create(Actor.System, "group").getOrElse { error(it.toString()) }
        gradeway.groupPermissions.setPermission(Actor.System, group, permission.value, false)
            .getOrElse { error(it.toString()) }

        assertEquals(
            setOf("first", "second"),
            gradeway.roleAttributes.query().where(RoleAttributeFields.key, key).items().join().map { it.value }.toSet(),
        )
        assertEquals(
            listOf("own"),
            gradeway.playerAttributes.query().where(PlayerAttributeFields.key, key).items().join().map { it.value },
        )
        assertEquals(
            roles.map { it.id }.toSet(),
            gradeway.rolePermissions.query().where(RolePermissionFields.permissionId, permission.id)
                .items().join().map { it.roleId }.toSet(),
        )
        assertEquals(
            listOf(player.id),
            gradeway.playerPermissions.query().where(PlayerPermissionFields.isEnabled, true)
                .items().join().map { it.playerId },
        )
        assertEquals(
            listOf(group.id),
            gradeway.groupPermissions.query().where(GroupPermissionFields.isEnabled, false)
                .items().join().map { it.groupId },
        )
    }

    @Test
    fun `templates can be queried by a name prefix`() {
        listOf("vip", "vip-plus", "staff").forEach { name ->
            gradeway.templates.createTemplate(Actor.System, name).getOrElse { error(it.toString()) }
        }

        assertEquals(
            setOf("vip", "vip-plus"),
            gradeway.templates.query().whereStartsWith(PermissionTemplateFields.name, "vip")
                .items().join().map { it.name }.toSet(),
        )
    }
}
