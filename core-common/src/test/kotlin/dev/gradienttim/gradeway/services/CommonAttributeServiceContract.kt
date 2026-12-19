/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.messaging.payloads.EventPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerAttributeChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerAttributesClearedPayload
import dev.gradienttim.gradeway.services.shared.SharedAttributeService
import dev.gradienttim.gradeway.utilities.result.getOrElse
import net.kyori.adventure.key.Key
import java.util.*
import kotlin.test.*

abstract class CommonAttributeServiceContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun uniquePlayer() =
        gradeway.players.create(Actor.System, UUID.randomUUID(), "player-${UUID.randomUUID().toString().take(8)}")
            .getOrElse { error(it.toString()) }

    @Test
    fun `clearing a player's attributes publishes a single general cleared payload`() {
        val player = gradeway.players.create(
            Actor.System,
            UUID.randomUUID(),
            "player-${UUID.randomUUID().toString().take(8)}",
        )
            .getOrElse { error(it.toString()) }
        gradeway.playerAttributes.addAttribute(
            Actor.System,
            player,
            Attribute.ofString(Key.key("gradeway:test-one"), "a"),
        )
            .getOrElse { error(it.toString()) }
        gradeway.playerAttributes.addAttribute(
            Actor.System,
            player,
            Attribute.ofString(Key.key("gradeway:test-two"), "b"),
        )
            .getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.playerAttributes.clearAttributes(Actor.System, player).getOrElse { error(it.toString()) }

        assertEquals(
            listOf<MessagingPayload>(PlayerAttributesClearedPayload(player.id.toString())),
            received,
            "expected exactly one general cleared payload instead of one per removed key",
        )
    }

    @Test
    fun `removing a single player attribute still publishes a per-key payload`() {
        val player = gradeway.players.create(
            Actor.System,
            UUID.randomUUID(),
            "player-${UUID.randomUUID().toString().take(8)}",
        )
            .getOrElse { error(it.toString()) }
        val key = Key.key("gradeway:test-single")
        gradeway.playerAttributes.addAttribute(
            Actor.System,
            player,
            Attribute.ofString(key, "a"),
        ).getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.playerAttributes.removeAttribute(Actor.System, player, key).getOrElse { error(it.toString()) }

        assertEquals(1, received.size)
        val payload = received.single()
        check(payload is PlayerAttributeChangedPayload)
        assertEquals(key.asString(), payload.key)
    }

    @Test
    fun `addPlayerAttribute rejects a duplicate key`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-duplicate")
        gradeway.playerAttributes.addAttribute(
            Actor.System,
            player,
            Attribute.ofString(key, "a"),
        ).getOrElse { error(it.toString()) }

        val result = gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(key, "b"))

        assertEquals(SharedAttributeService.AddAttributeError.AttributeAlreadyExists, result.errorOrNull())
    }

    @Test
    fun `attribute keys up to the max length round-trip and longer keys are rejected`() {
        val player = uniquePlayer()
        val prefix = "gradeway:"
        val maxValueLength = TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH - prefix.length
        val maxKey = Key.key(prefix + "a".repeat(maxValueLength))
        val tooLongKey = Key.key(prefix + "a".repeat(maxValueLength + 1))

        gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(maxKey, "value"))
            .getOrElse { error(it.toString()) }

        assertEquals("value", gradeway.playerAttributes.getAttribute(player, maxKey)?.value)
        assertEquals(
            SharedAttributeService.AddAttributeError.InvalidKey,
            gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(tooLongKey, "value"))
                .errorOrNull(),
        )
    }

    @Test
    fun `updateAttribute round-trips the serialized value`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-update")
        gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(key, "before"))
            .getOrElse { error(it.toString()) }

        gradeway.playerAttributes.updateAttribute(Actor.System, player, key, "after").getOrElse { error(it.toString()) }

        assertEquals("after", gradeway.playerAttributes.getAttribute(player, key)?.value)
    }

    @Test
    fun `hasAttribute and getAttribute reflect the current state`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-has")

        assertFalse(gradeway.playerAttributes.hasAttribute(player, key))
        assertNull(gradeway.playerAttributes.getAttribute(player, key))

        gradeway.playerAttributes.addAttribute(Actor.System, player, Attribute.ofString(key, "value"))
            .getOrElse { error(it.toString()) }

        assertTrue(gradeway.playerAttributes.hasAttribute(player, key))
        assertEquals("value", gradeway.playerAttributes.getAttribute(player, key)?.value)
    }

    @Test
    fun `removeAttribute fails for a key that was never set`() {
        val player = uniquePlayer()

        val result = gradeway.playerAttributes.removeAttribute(Actor.System, player, Key.key("gradeway:test-missing"))

        assertEquals(SharedAttributeService.RemoveAttributeError.AttributeNotExists, result.errorOrNull())
    }
}
