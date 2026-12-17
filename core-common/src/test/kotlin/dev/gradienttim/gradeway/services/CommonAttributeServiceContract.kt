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
import dev.gradienttim.gradeway.utilities.result.errorOrNull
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
        gradeway.attributes.addPlayerAttribute(
            Actor.System,
            player,
            Attribute.string(Key.key("gradeway:test-one"), "a"),
        )
            .getOrElse { error(it.toString()) }
        gradeway.attributes.addPlayerAttribute(
            Actor.System,
            player,
            Attribute.string(Key.key("gradeway:test-two"), "b"),
        )
            .getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.attributes.clearPlayerAttributes(Actor.System, player).getOrElse { error(it.toString()) }

        assertEquals(
            listOf<MessagingPayload>(PlayerAttributesClearedPayload(player.id.value.toString())),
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
        gradeway.attributes.addPlayerAttribute(
            Actor.System,
            player,
            Attribute.string(key, "a"),
        ).getOrElse { error(it.toString()) }

        val received = mutableListOf<MessagingPayload>()
        gradeway.messaging.subscribe { if (it !is EventPayload) received.add(it) }

        gradeway.attributes.removePlayerAttribute(Actor.System, player, key).getOrElse { error(it.toString()) }

        assertEquals(1, received.size)
        val payload = received.single()
        check(payload is PlayerAttributeChangedPayload)
        assertEquals(key.asString(), payload.key)
    }

    @Test
    fun `addPlayerAttribute rejects a duplicate key`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-duplicate")
        gradeway.attributes.addPlayerAttribute(
            Actor.System,
            player,
            Attribute.string(key, "a"),
        ).getOrElse { error(it.toString()) }

        val result = gradeway.attributes.addPlayerAttribute(Actor.System, player, Attribute.string(key, "b"))

        assertEquals(AttributeService.AddAttributeError.AttributeAlreadyExists, result.errorOrNull())
    }

    @Test
    fun `attribute keys up to the max length round-trip and longer keys are rejected`() {
        val player = uniquePlayer()
        val prefix = "gradeway:"
        val maxValueLength = TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH - prefix.length
        val maxKey = Key.key(prefix + "a".repeat(maxValueLength))
        val tooLongKey = Key.key(prefix + "a".repeat(maxValueLength + 1))

        gradeway.attributes.addPlayerAttribute(Actor.System, player, Attribute.string(maxKey, "value"))
            .getOrElse { error(it.toString()) }

        assertEquals("value", gradeway.attributes.getPlayerAttribute(player, maxKey)?.value)
        assertEquals(
            AttributeService.AddAttributeError.InvalidKey,
            gradeway.attributes.addPlayerAttribute(Actor.System, player, Attribute.string(tooLongKey, "value"))
                .errorOrNull(),
        )
    }

    @Test
    fun `updateAttribute round-trips the serialized value`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-update")
        gradeway.attributes.addPlayerAttribute(Actor.System, player, Attribute.string(key, "before"))
            .getOrElse { error(it.toString()) }

        gradeway.attributes.updatePlayerAttribute(Actor.System, player, key, "after").getOrElse { error(it.toString()) }

        assertEquals("after", gradeway.attributes.getPlayerAttribute(player, key)?.value)
    }

    @Test
    fun `hasAttribute and getAttribute reflect the current state`() {
        val player = uniquePlayer()
        val key = Key.key("gradeway:test-has")

        assertFalse(gradeway.attributes.hasPlayerAttribute(player, key))
        assertNull(gradeway.attributes.getPlayerAttribute(player, key))

        gradeway.attributes.addPlayerAttribute(Actor.System, player, Attribute.string(key, "value"))
            .getOrElse { error(it.toString()) }

        assertTrue(gradeway.attributes.hasPlayerAttribute(player, key))
        assertEquals("value", gradeway.attributes.getPlayerAttribute(player, key)?.value)
    }

    @Test
    fun `removeAttribute fails for a key that was never set`() {
        val player = uniquePlayer()

        val result = gradeway.attributes.removePlayerAttribute(Actor.System, player, Key.key("gradeway:test-missing"))

        assertEquals(AttributeService.RemoveAttributeError.AttributeNotExists, result.errorOrNull())
    }
}
