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
import dev.gradienttim.gradeway.entity.player.CommonPlayerRoleEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.services.shared.SharedAttributeService
import dev.gradienttim.gradeway.utilities.result.getOrElse
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.util.*
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

abstract class CommonEffectiveAttributeContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
    private val key = Key.key("gradeway:test-effective")

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

    private fun createPlayer(): PlayerEntity =
        gradeway.players.create(Actor.System, UUID.randomUUID(), uniqueName("player"))
            .getOrElse { error(it.toString()) }

    private fun createRole(weight: Int? = null): RoleEntity {
        val role = gradeway.roles.create(Actor.System, uniqueName("role")).getOrElse { error(it.toString()) }
        if (weight != null) {
            gradeway.roles.setWeight(Actor.System, role, weight).getOrElse { error(it.toString()) }
        }
        return role
    }

    private fun PlayerEntity.set(value: String, attributeKey: Key = key) {
        gradeway.playerAttributes.addAttribute(Actor.System, this, Attribute.ofString(attributeKey, value))
            .getOrElse { error(it.toString()) }
    }

    private fun RoleEntity.set(value: String, attributeKey: Key = key) {
        gradeway.roleAttributes.addAttribute(Actor.System, this, Attribute.ofString(attributeKey, value))
            .getOrElse { error(it.toString()) }
    }

    private fun PlayerEntity.grant(role: RoleEntity) {
        gradeway.players.addRole(Actor.System, this, role, null).getOrElse { error(it.toString()) }
    }

    private fun RoleEntity.inherit(parent: RoleEntity) {
        gradeway.roles.addParent(Actor.System, this, parent).getOrElse { error(it.toString()) }
    }

    private fun effectivePlayerValue(player: PlayerEntity): String? =
        gradeway.playerAttributes.getEffectiveAttribute(player, key).getOrElse { error(it.toString()) }?.value

    @Test
    fun `the player's own attribute wins over its roles`() {
        val player = createPlayer()
        val role = createRole(weight = 100)
        role.set("role")
        player.grant(role)
        player.set("player")

        assertEquals("player", effectivePlayerValue(player))
    }

    @Test
    fun `the highest weighted active role wins`() {
        val player = createPlayer()
        val low = createRole(weight = 10)
        val high = createRole(weight = 20)
        low.set("low")
        high.set("high")
        player.grant(low)
        player.grant(high)

        assertEquals("high", effectivePlayerValue(player))
    }

    @Test
    fun `an active role wins over the parent of a higher weighted role`() {
        val player = createPlayer()
        val low = createRole(weight = 10)
        val high = createRole(weight = 20)
        val parent = createRole(weight = 99)
        high.inherit(parent)
        low.set("low")
        parent.set("parent")
        player.grant(low)
        player.grant(high)

        assertEquals("low", effectivePlayerValue(player))
    }

    @Test
    fun `a role parent provides the attribute when no closer source defines it`() {
        val player = createPlayer()
        val role = createRole()
        val parent = createRole()
        val grandparent = createRole()
        role.inherit(parent)
        parent.inherit(grandparent)
        grandparent.set("grandparent")
        player.grant(role)

        val attribute = gradeway.playerAttributes.getEffectiveAttribute(player, key).getOrElse { error(it.toString()) }

        assertEquals("grandparent", attribute?.value)
    }

    @Test
    fun `paused and expired roles are ignored`() {
        val player = createPlayer()
        val paused = createRole(weight = 20)
        val expired = createRole(weight = 30)
        val active = createRole(weight = 10)
        paused.set("paused")
        expired.set("expired")
        active.set("active")
        player.grant(paused)
        player.grant(active)
        gradeway.players.addRole(Actor.System, player, expired, Instant.now().plusSeconds(60))
            .getOrElse { error(it.toString()) }
        gradeway.players.pauseRole(Actor.System, player, paused).getOrElse { error(it.toString()) }
        transaction(gradeway.database) {
            (player.roles.loaded().first { it.roleId == expired.id } as CommonPlayerRoleEntity)
                .row.untilAt = Instant.now().minusSeconds(1)
        }

        assertEquals("active", effectivePlayerValue(player))
    }

    @Test
    fun `a missing attribute resolves to null`() {
        val player = createPlayer()
        player.grant(createRole())

        assertNull(effectivePlayerValue(player))
    }

    @Test
    fun `an unknown player is reported as not found`() {
        val result = gradeway.playerAttributes.getEffectiveAttribute(UUID.randomUUID(), key)

        assertEquals(SharedAttributeService.ResolveAttributeError.EntityNotFound, result.errorOrNull())
    }

    @Test
    fun `effective player attributes merge every source with first match winning per key`() {
        val otherKey = Key.key("gradeway:test-effective-other")
        val parentOnlyKey = Key.key("gradeway:test-effective-parent")
        val player = createPlayer()
        val role = createRole()
        val parent = createRole()
        role.inherit(parent)
        player.set("player")
        role.set("role")
        role.set("role", otherKey)
        parent.set("parent", otherKey)
        parent.set("parent", parentOnlyKey)
        player.grant(role)

        val attributes = gradeway.playerAttributes.getEffectiveAttributes(player).getOrElse { error(it.toString()) }

        assertEquals(
            mapOf(key to "player", otherKey to "role", parentOnlyKey to "parent"),
            attributes.mapValues { it.value.value },
        )
    }

    @Test
    fun `a role's own attribute wins over its parents`() {
        val role = createRole()
        val parent = createRole()
        role.inherit(parent)
        role.set("role")
        parent.set("parent")

        val attribute = gradeway.roleAttributes.getEffectiveAttribute(role, key).getOrElse { error(it.toString()) }

        assertEquals("role", attribute?.value)
    }

    @Test
    fun `a cached player result reflects later role attribute updates`() {
        val player = createPlayer()
        val role = createRole()
        role.set("before")
        player.grant(role)
        assertEquals("before", effectivePlayerValue(player))

        gradeway.roleAttributes.updateAttribute(Actor.System, role, key, "after").getOrElse { error(it.toString()) }

        assertEquals("after", effectivePlayerValue(player))
    }

    @Test
    fun `a cached player result reflects later role grants and removals`() {
        val player = createPlayer()
        val role = createRole()
        role.set("role")
        assertNull(effectivePlayerValue(player))

        player.grant(role)
        assertEquals("role", effectivePlayerValue(player))

        gradeway.players.removeRole(Actor.System, player, role).getOrElse { error(it.toString()) }
        assertNull(effectivePlayerValue(player))
    }

    @Test
    fun `a cached player result reflects later weight changes`() {
        val player = createPlayer()
        val first = createRole(weight = 20)
        val second = createRole(weight = 10)
        first.set("first")
        second.set("second")
        player.grant(first)
        player.grant(second)
        assertEquals("first", effectivePlayerValue(player))

        gradeway.roles.setWeight(Actor.System, second, 30).getOrElse { error(it.toString()) }

        assertEquals("second", effectivePlayerValue(player))
    }

    @Test
    fun `a cached role result reflects later parent changes`() {
        val role = createRole()
        val parent = createRole()
        parent.set("parent")
        assertNull(gradeway.roleAttributes.getEffectiveAttribute(role, key).getOrElse { error(it.toString()) })

        role.inherit(parent)

        assertEquals(
            "parent",
            gradeway.roleAttributes.getEffectiveAttribute(role, key).getOrElse { error(it.toString()) }?.value,
        )
    }

    @Test
    fun `role parents are ordered by weight`() {
        val role = createRole()
        val lowParent = createRole(weight = 10)
        val highParent = createRole(weight = 20)
        role.inherit(lowParent)
        role.inherit(highParent)
        lowParent.set("low")
        highParent.set("high")

        val attributes = gradeway.roleAttributes.getEffectiveAttributes(role).getOrElse { error(it.toString()) }

        assertEquals("high", attributes[key]?.value)
    }
}
