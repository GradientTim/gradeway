/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.database.models.role.RoleParentRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.player.CommonPlayerRoleEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.query.fields.PermissionFields
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.services.shared.SharedPermissionService
import dev.gradienttim.gradeway.utilities.result.getOrElse
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import java.util.*
import kotlin.test.*

abstract class CommonPermissionServiceContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

    private fun createRole(): RoleEntity = gradeway.roles.create(
        Actor.System,
        uniqueName("role"),
    ).getOrElse { error(it.toString()) }

    private fun createPlayer(): PlayerEntity =
        gradeway.players.create(
            Actor.System,
            UUID.randomUUID(),
            uniqueName("player"),
        ).getOrElse { error(it.toString()) }

    // --- Permission CRUD ---

    @Test
    fun `createPermission rejects a duplicate value`() {
        val value = "gradeway.test.${UUID.randomUUID()}"
        gradeway.permissions.createPermission(Actor.System, value).getOrElse { error(it.toString()) }

        val result = gradeway.permissions.createPermission(Actor.System, value)

        assertEquals(PermissionService.CreatePermissionError.AlreadyExists, result.errorOrNull())
    }

    @Test
    fun `query filters permissions by value and type`() {
        listOf(
            "query.build" to PermissionEntity.Type.EQUALS,
            "query.break" to PermissionEntity.Type.STARTS_WITH,
            "other.build" to PermissionEntity.Type.EQUALS,
        ).forEach { (value, type) ->
            gradeway.permissions.createPermission(Actor.System, value, type).getOrElse { error(it.toString()) }
        }
        val query = gradeway.permissions.query().orderBy(PermissionFields.value)

        assertEquals(
            listOf("query.break", "query.build"),
            query.whereStartsWith(PermissionFields.value, "QUERY.").items().join().map { it.value },
        )
        assertEquals(
            listOf("other.build", "query.build"),
            query.where(PermissionFields.type, PermissionEntity.Type.EQUALS).items().join().map { it.value },
        )
        PermissionFields.fields.forEach { field ->
            assertEquals(3, query.orderBy(field).items().join().size, "Failed for field '${field.name}'")
        }
    }

    @Test
    fun `permission values up to the max length round-trip`() {
        val value = "a".repeat(TableConstants.PERMISSIONS_TABLE_MAX_VALUE_LENGTH)

        val created = gradeway.permissions.createPermission(Actor.System, value).getOrElse { error(it.toString()) }

        assertEquals(value, gradeway.permissions.findPermissionByIdOrValue(created.id.toString())?.value)
    }

    @Test
    fun `permission values longer than the max length are rejected`() {
        val tooLong = "a".repeat(TableConstants.PERMISSIONS_TABLE_MAX_VALUE_LENGTH + 1)
        val permission = gradeway.permissions.createPermission(Actor.System, "gradeway.test.${UUID.randomUUID()}")
            .getOrElse { error(it.toString()) }
        val role = gradeway.roles.create(Actor.System, "role").getOrElse { error(it.toString()) }

        assertEquals(
            PermissionService.CreatePermissionError.InvalidValue,
            gradeway.permissions.createPermission(Actor.System, tooLong).errorOrNull(),
        )
        assertEquals(
            PermissionService.UpdatePermissionValueError.InvalidValue,
            gradeway.permissions.updatePermissionValue(Actor.System, permission, tooLong).errorOrNull(),
        )
        assertEquals(
            SharedPermissionService.SetPermissionError.InvalidValue,
            gradeway.rolePermissions.setPermission(Actor.System, role, tooLong).errorOrNull(),
        )
    }

    @Test
    fun `updatePermissionValue rejects setting the same value`() {
        val permission = gradeway.permissions.createPermission(Actor.System, "gradeway.test.${UUID.randomUUID()}")
            .getOrElse { error(it.toString()) }

        val result = gradeway.permissions.updatePermissionValue(Actor.System, permission, permission.value)

        assertEquals(PermissionService.UpdatePermissionValueError.ValueAlreadySet, result.errorOrNull())
    }

    @Test
    fun `updatePermissionType rejects setting the same type`() {
        val permission = gradeway.permissions.createPermission(
            Actor.System,
            "gradeway.test.${UUID.randomUUID()}",
            PermissionEntity.Type.EQUALS
        ).getOrElse { error(it.toString()) }

        val result = gradeway.permissions.updatePermissionType(Actor.System, permission, PermissionEntity.Type.EQUALS)

        assertEquals(PermissionService.UpdatePermissionTypeError.TypeAlreadySet, result.errorOrNull())
    }

    // --- Template CRUD ---

    @Test
    fun `createTemplate rejects an invalid name`() {
        val result = gradeway.templates.createTemplate(Actor.System, "")

        assertEquals(PermissionTemplateService.CreateTemplateError.InvalidName, result.errorOrNull())
    }

    @Test
    fun `addPermissionToTemplate rejects adding the same permission twice`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val permission = gradeway.permissions.createPermission(Actor.System, "gradeway.test.${UUID.randomUUID()}")
            .getOrElse { error(it.toString()) }
        gradeway.templates.addPermissionToTemplate(
            Actor.System,
            template,
            permission,
        ).getOrElse { error(it.toString()) }

        val result = gradeway.templates.addPermissionToTemplate(Actor.System, template, permission)

        assertEquals(
            PermissionTemplateService.AddPermissionToTemplateError.PermissionAlreadyExists,
            result.errorOrNull(),
        )
    }

    @Test
    fun `removePermissionFromTemplate fails when the permission is not on the template`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val permission = gradeway.permissions.createPermission(Actor.System, "gradeway.test.${UUID.randomUUID()}")
            .getOrElse { error(it.toString()) }

        val result = gradeway.templates.removePermissionFromTemplate(Actor.System, template, permission)

        assertEquals(
            PermissionTemplateService.RemovePermissionFromTemplateError.PermissionNotExists,
            result.errorOrNull(),
        )
    }

    // --- Template linking / applying / revoking (role) ---

    @Test
    fun `linkTemplateToRole rejects a template not assignable to roles`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        gradeway.templates.setTemplateAssignedTo(Actor.System, template, PermissionTemplateEntity.AssignedTo.PLAYER)
            .getOrElse { error(it.toString()) }
        val role = createRole()

        val result = gradeway.templates.linkTemplateToRole(Actor.System, template, role)

        assertEquals(PermissionTemplateService.LinkTemplateError.WrongAssignedTo, result.errorOrNull())
    }

    @Test
    fun `linkTemplateToRole rejects linking the same template twice`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val role = createRole()
        gradeway.templates.linkTemplateToRole(Actor.System, template, role).getOrElse { error(it.toString()) }

        val result = gradeway.templates.linkTemplateToRole(Actor.System, template, role)

        assertEquals(PermissionTemplateService.LinkTemplateError.AlreadyLinked, result.errorOrNull())
    }

    @Test
    fun `unlinkTemplateFromRole fails when not linked`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val role = createRole()

        val result = gradeway.templates.unlinkTemplateFromRole(Actor.System, template, role)

        assertEquals(PermissionTemplateService.UnlinkTemplateError.NotLinked, result.errorOrNull())
    }

    @Test
    fun `a role linked to a template resolves the template's permissions as effective without owning them`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        val permission = gradeway.permissions.createPermission(
            Actor.System,
            permissionValue,
        ).getOrElse { error(it.toString()) }
        gradeway.templates.addPermissionToTemplate(
            Actor.System,
            template,
            permission,
        ).getOrElse { error(it.toString()) }
        val role = createRole()

        gradeway.templates.linkTemplateToRole(Actor.System, template, role).getOrElse { error(it.toString()) }

        assertTrue(gradeway.rolePermissions.hasEffectivePermission(role, permissionValue))
        assertTrue(gradeway.rolePermissions.getPermissions(role).isEmpty())
    }

    @Test
    fun `applying a template to a role copies its permissions onto the role's own set`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        val permission = gradeway.permissions.createPermission(
            Actor.System,
            permissionValue,
        ).getOrElse { error(it.toString()) }
        gradeway.templates.addPermissionToTemplate(
            Actor.System,
            template,
            permission,
        ).getOrElse { error(it.toString()) }
        val role = createRole()

        gradeway.templates.applyTemplateToRole(Actor.System, template, role).getOrElse { error(it.toString()) }

        val hasPermission = org.jetbrains.exposed.v1.jdbc.transactions.transaction(gradeway.database) {
            gradeway.rolePermissions.getPermissions(role).any { it.permission.value == permissionValue }
        }
        assertTrue(hasPermission)
    }

    @Test
    fun `revoking a template from a role removes its previously applied permissions`() {
        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        val permission = gradeway.permissions.createPermission(
            Actor.System,
            permissionValue,
        ).getOrElse { error(it.toString()) }
        gradeway.templates.addPermissionToTemplate(
            Actor.System,
            template,
            permission,
        ).getOrElse { error(it.toString()) }
        val role = createRole()
        gradeway.templates.applyTemplateToRole(Actor.System, template, role).getOrElse { error(it.toString()) }

        gradeway.templates.revokeTemplateFromRole(Actor.System, template, role).getOrElse { error(it.toString()) }

        assertFalse(gradeway.rolePermissions.getPermissions(role).any { it.permission.value == permissionValue })
    }

    // --- Set/unset permission error semantics ---

    @Test
    fun `setPermission rejects enabling an already-enabled permission`() {
        val role = createRole()
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(Actor.System, role, permissionValue, true)
            .getOrElse { error(it.toString()) }

        val result = gradeway.rolePermissions.setPermission(Actor.System, role, permissionValue, true)

        assertEquals(SharedPermissionService.SetPermissionError.PermissionAlreadyEnabled, result.errorOrNull())
    }

    @Test
    fun `unsetPermission fails when the permission was never set`() {
        val role = createRole()

        val result = gradeway.rolePermissions.unsetPermission(Actor.System, role, "gradeway.test.${UUID.randomUUID()}")

        assertEquals(SharedPermissionService.UnsetPermissionError.PermissionNotFound, result.errorOrNull())
    }

    // --- Effective permission resolution (the core resolution algorithm) ---

    @Test
    fun `a role inherits effective permissions from a multi-level parent chain`() {
        val grandparent = createRole()
        val parent = createRole()
        val child = createRole()
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(
            Actor.System,
            grandparent,
            permissionValue,
            true,
        ).getOrElse { error(it.toString()) }
        gradeway.roles.addParent(Actor.System, parent, grandparent).getOrElse { error(it.toString()) }
        gradeway.roles.addParent(Actor.System, child, parent).getOrElse { error(it.toString()) }

        assertTrue(gradeway.rolePermissions.hasEffectivePermission(child, permissionValue))
    }

    @Test
    fun `a role inherits effective permissions from its groups`() {
        val role = createRole()
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        gradeway.groupPermissions.setPermission(Actor.System, group, permissionValue, true)
            .getOrElse { error(it.toString()) }
        gradeway.groups.addRoleToGroup(Actor.System, group, role).getOrElse { error(it.toString()) }

        assertTrue(gradeway.rolePermissions.hasEffectivePermission(role, permissionValue))
    }

    @Test
    fun `a permission cycle in role parents does not infinite-loop`() {
        val roleA = createRole()
        val roleB = createRole()
        val permissionValue = "gradeway.test.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(Actor.System, roleB, permissionValue, true)
            .getOrElse { error(it.toString()) }
        // roleB is a parent of roleA; directly wire roleA back as a parent of roleB to defeat the
        // service-level cycle guard and exercise CommonCaches' own visitedRoleIds recursion guard.
        gradeway.roles.addParent(Actor.System, roleA, roleB).getOrElse { error(it.toString()) }
        org.jetbrains.exposed.v1.jdbc.transactions.transaction(gradeway.database) {
            RoleParentRow.new {
                this.parentId = EntityID(roleA.id, RolesTable)
                this.childId = EntityID(roleB.id, RolesTable)
            }
        }

        // Would stack-overflow instead of completing if the visitedRoleIds guard were missing.
        assertTrue(gradeway.rolePermissions.hasEffectivePermission(roleA, permissionValue))
    }

    @Test
    fun `a player's effective permissions combine own, template, and active role permissions`() {
        val player = createPlayer()
        val ownPermission = "gradeway.test.own.${UUID.randomUUID()}"
        val templatePermission = "gradeway.test.template.${UUID.randomUUID()}"
        val rolePermission = "gradeway.test.role.${UUID.randomUUID()}"

        gradeway.playerPermissions.setPermission(Actor.System, player, ownPermission, true)
            .getOrElse { error(it.toString()) }

        val template = gradeway.templates.createTemplate(
            Actor.System,
            uniqueName("template"),
        ).getOrElse { error(it.toString()) }
        gradeway.templates.setTemplateAssignedTo(Actor.System, template, PermissionTemplateEntity.AssignedTo.PLAYER)
            .getOrElse { error(it.toString()) }
        val templatePermissionEntity =
            gradeway.permissions.createPermission(Actor.System, templatePermission).getOrElse { error(it.toString()) }
        gradeway.templates.addPermissionToTemplate(Actor.System, template, templatePermissionEntity)
            .getOrElse { error(it.toString()) }
        gradeway.templates.linkTemplateToPlayer(Actor.System, template, player).getOrElse { error(it.toString()) }

        val role = createRole()
        gradeway.rolePermissions.setPermission(Actor.System, role, rolePermission, true)
            .getOrElse { error(it.toString()) }
        gradeway.players.addRole(Actor.System, player, role, null).getOrElse { error(it.toString()) }

        val effective = gradeway.playerPermissions.getEffectivePermissions(player).map { it.value }.toSet()
        assertEquals(setOf(ownPermission, templatePermission, rolePermission), effective)
    }

    @Test
    fun `a paused role does not contribute to a player's effective permissions`() {
        val player = createPlayer()
        val role = createRole()
        val rolePermission = "gradeway.test.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(Actor.System, role, rolePermission, true)
            .getOrElse { error(it.toString()) }
        gradeway.players.addRole(Actor.System, player, role, null).getOrElse { error(it.toString()) }
        gradeway.players.pauseRole(Actor.System, player, role).getOrElse { error(it.toString()) }

        assertFalse(gradeway.playerPermissions.hasEffectivePermission(player, rolePermission))
    }

    @Test
    fun `an expired role does not contribute to a player's effective permissions`() {
        val player = createPlayer()
        val role = createRole()
        val rolePermission = "gradeway.test.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(Actor.System, role, rolePermission, true)
            .getOrElse { error(it.toString()) }
        gradeway.players.addRole(Actor.System, player, role, java.time.Instant.now().plusSeconds(60))
            .getOrElse { error(it.toString()) }
        org.jetbrains.exposed.v1.jdbc.transactions.transaction(gradeway.database) {
            (player.roles.loaded().first { it.roleId == role.id } as CommonPlayerRoleEntity)
                .row.untilAt = java.time.Instant.now().minusSeconds(1)
        }

        assertFalse(gradeway.playerPermissions.hasEffectivePermission(player, rolePermission))
    }

    @Test
    fun `hasAllPermissions requires every permission to be enabled`() {
        val role = createRole()
        val permissionA = "gradeway.test.a.${UUID.randomUUID()}"
        val permissionB = "gradeway.test.b.${UUID.randomUUID()}"
        gradeway.rolePermissions.setPermission(Actor.System, role, permissionA, true).getOrElse { error(it.toString()) }
        gradeway.rolePermissions.setPermission(Actor.System, role, permissionB, false)
            .getOrElse { error(it.toString()) }

        assertFalse(gradeway.rolePermissions.hasAllPermissions(role, listOf(permissionA, permissionB)))
        assertTrue(gradeway.rolePermissions.hasAnyPermissions(role, listOf(permissionA, permissionB)))
    }
}
