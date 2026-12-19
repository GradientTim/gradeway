/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.messaging.payloads.EventPayload
import dev.gradienttim.gradeway.messaging.payloads.GroupRoleChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.utilities.result.getOrElse
import java.util.*
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

abstract class CommonGroupServiceContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

    @Test
    fun `create rejects a blank name`() {
        val result = gradeway.groups.create(Actor.System, "")

        assertEquals(GroupService.CreateGroupError.InvalidName, result.errorOrNull())
    }

    @Test
    fun `create rejects a name exceeding the max length`() {
        val result = gradeway.groups.create(Actor.System, "a".repeat(64))

        assertEquals(GroupService.CreateGroupError.InvalidName, result.errorOrNull())
    }

    @Test
    fun `delete fails when the group does not exist`() {
        val result = gradeway.groups.delete(Actor.System, UUID.randomUUID())

        assertEquals(GroupService.DeleteGroupError.EntityNotFound, result.errorOrNull())
    }

    @Test
    fun `delete removes an existing group`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }

        gradeway.groups.delete(Actor.System, group).getOrElse { error(it.toString()) }

        assertEquals(null, gradeway.groups.findById(group.id))
    }

    @Test
    fun `setName rejects setting the same name`() {
        val name = uniqueName("group")
        val group = gradeway.groups.create(Actor.System, name).getOrElse { error(it.toString()) }

        val result = gradeway.groups.setName(Actor.System, group, name)

        assertEquals(GroupService.SetNameError.NameAlreadySet, result.errorOrNull())
    }

    @Test
    fun `setName rejects an invalid new name`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }

        val result = gradeway.groups.setName(Actor.System, group, "")

        assertEquals(GroupService.SetNameError.InvalidName, result.errorOrNull())
    }

    @Test
    fun `setDefaultWeight rejects setting the same weight`() {
        val group = gradeway.groups.create(
            Actor.System,
            uniqueName("group"),
        ) { defaultWeight = 5 }.getOrElse { error(it.toString()) }

        val result = gradeway.groups.setDefaultWeight(Actor.System, group, 5)

        assertEquals(GroupService.SetDefaultWeightError.WeightAlreadySet, result.errorOrNull())
    }

    @Test
    fun `findByIdOrName matches by both id and name`() {
        val name = uniqueName("group")
        val group = gradeway.groups.create(Actor.System, name).getOrElse { error(it.toString()) }

        assertEquals(group.id, gradeway.groups.findByIdOrName(group.id.toString())?.id)
        assertEquals(group.id, gradeway.groups.findByIdOrName(name)?.id)
    }

    @Test
    fun `addRoleToGroup rejects adding the same role to the same group twice`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val role = gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }

        gradeway.groups.addRoleToGroup(Actor.System, group, role).getOrElse { error(it.toString()) }
        val result = gradeway.groups.addRoleToGroup(Actor.System, group, role)

        assertEquals(GroupService.AddTargetError.AlreadyInGroup, result.errorOrNull())
    }

    @Test
    fun `addRoleToGroup publishes a GroupRoleChangedPayload`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val role = gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.groups.addRoleToGroup(Actor.System, group, role).getOrElse { error(it.toString()) }

        assertEquals(
            listOf<MessagingPayload>(
                GroupRoleChangedPayload(group.id.toString(), role.id.toString(), MessagingAction.CREATED)
            ),
            received
        )
    }

    @Test
    fun `removeRoleFromGroup fails when the role is not in the group`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val role = gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }

        val result = gradeway.groups.removeRoleFromGroup(Actor.System, group, role)

        assertEquals(GroupService.RemoveTargetError.NotInGroup, result.errorOrNull())
    }

    @Test
    fun `removeRoleFromGroup publishes a GroupRoleChangedPayload`() {
        val group = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val role = gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }
        gradeway.groups.addRoleToGroup(Actor.System, group, role).getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.groups.removeRoleFromGroup(Actor.System, group, role).getOrElse { error(it.toString()) }

        assertEquals(
            listOf<MessagingPayload>(
                GroupRoleChangedPayload(group.id.toString(), role.id.toString(), MessagingAction.DELETED)
            ),
            received
        )
    }

    @Test
    fun `query respects the limit`() {
        repeat(3) { gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) } }

        val count = gradeway.groups.query().limit(2).items().join().size

        assertEquals(2, count)
    }

    @Test
    fun `query returns every created group`() {
        val first = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }
        val second = gradeway.groups.create(Actor.System, uniqueName("group")).getOrElse { error(it.toString()) }

        val results = gradeway.groups.query().items().join()

        assertNotNull(results.find { it.id == first.id })
        assertNotNull(results.find { it.id == second.id })
    }
}
