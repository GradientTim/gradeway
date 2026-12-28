/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.messaging.payloads.CacheFlushPayload
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.RoleChangedPayload
import java.util.*
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class CommonMessagingManagerTest {
  private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway()

  @AfterTest
  fun tearDown() {
    gradeway.disposeTestGradeway()
  }

  @Test
  fun `publish dispatches to local listeners synchronously without a connected broker`() {
    val payload = RoleChangedPayload(UUID.randomUUID().toString(), MessagingAction.UPDATED)
    val received = mutableListOf<MessagingPayload>()

    gradeway.messaging.subscribe { received.add(it) }
    val publishResult = gradeway.messaging.publish(payload)

    // No broker is connected by default (messaging.enabled = false), so the network sent
    // reports false, but the local listener must still have fired synchronously.
    assertEquals(false, publishResult)
    assertEquals(listOf<MessagingPayload>(payload), received)
  }

  @Test
  fun `publish waits for the commit of the surrounding transaction`() {
    val payload = RoleChangedPayload(UUID.randomUUID().toString(), MessagingAction.UPDATED)
    val received = mutableListOf<MessagingPayload>()
    gradeway.messaging.subscribe { received.add(it) }

    transaction(gradeway.database) {
      transaction(gradeway.database) { gradeway.messaging.publish(payload) }
      assertEquals(emptyList(), received)
    }

    assertEquals(listOf<MessagingPayload>(payload), received)
  }

  @Test
  fun `publish drops the payload if the transaction is rolled back`() {
    val received = mutableListOf<MessagingPayload>()
    gradeway.messaging.subscribe { received.add(it) }

    transaction(gradeway.database) {
      gradeway.messaging.publish(
        RoleChangedPayload(UUID.randomUUID().toString(), MessagingAction.UPDATED),
      )
      rollback()
    }

    assertEquals(emptyList(), received)
  }

  @Test
  fun `listeners can write and publish after the commit`() {
    val received = mutableListOf<MessagingPayload>()
    gradeway.messaging.subscribe { payload ->
      received.add(payload)
      if (payload is CacheFlushPayload) gradeway.roles.create(Actor.System, "follow-up")
    }

    transaction(gradeway.database) { gradeway.messaging.publish(CacheFlushPayload) }

    val role = assertNotNull(gradeway.roles.findByName("follow-up"))
    assertContains(received, RoleChangedPayload(role.id.toString(), MessagingAction.CREATED))
  }
}
