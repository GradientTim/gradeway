/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.constants.MessagingConstants
import dev.gradienttim.gradeway.database.models.group.GroupRow
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplateRow
import dev.gradienttim.gradeway.database.models.player.PlayerRow
import dev.gradienttim.gradeway.database.models.role.RoleRow
import dev.gradienttim.gradeway.driver.adapters.MessagingAdapter
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.internal.afterCommit
import dev.gradienttim.gradeway.messaging.CommonMessagingBroker
import dev.gradienttim.gradeway.messaging.MessagingBroker
import dev.gradienttim.gradeway.messaging.NetworkPayload
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.throwables.driver.DriverBlankIdentifierThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverNotFoundThrowable
import dev.gradienttim.gradeway.throwables.driver.DriverUnsupportedAdapterThrowable
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleError
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import org.jetbrains.exposed.v1.dao.EntityChange
import org.jetbrains.exposed.v1.dao.EntityChangeType
import org.jetbrains.exposed.v1.dao.EntityHook
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager

class CommonMessagingManager(val gradeway: CommonGradeway<*>) : MessagingManager {
  override val serverId: String = UUID.randomUUID().toString()
  private val listeners = CopyOnWriteArrayList<MessagingManager.Listener>()

  private var broker: MessagingBroker? = null
  private var entityHookListener: ((EntityChange) -> Unit)? = null

  override fun load(): LifecycleResult = lifecycle {
    // Registered unconditionally, regardless of whether messaging is enabled or a broker
    // ends up connecting: publish() already dispatches to local listeners synchronously
    // without needing a broker, so whole-entity change sync (role rename/delete/etc.) must
    // work on a single, non-clustered server too, not just when a broker is connected.
    if (entityHookListener == null) {
      entityHookListener = EntityHook.subscribe { change -> handleEntityChange(change) }
    }
  }

  override fun unload(): LifecycleResult = lifecycle {
    entityHookListener?.let { EntityHook.unsubscribe(it) }
    entityHookListener = null
  }

  override fun enable(): LifecycleResult = lifecycle {
    val config = gradeway.configs.driversEntry.config.messaging
    if (!config.enabled) {
      return@lifecycle
    }

    val driverId = config.driver
    if (driverId.isBlank()) {
      fail(LifecycleError.Unexpected(DriverBlankIdentifierThrowable()))
    }

    val messagingDriver =
      gradeway.drivers.findDriver(driverId, DriverType.MESSAGING)
        ?: fail(LifecycleError.Unexpected(DriverNotFoundThrowable(id = driverId)))

    if (messagingDriver !is MessagingAdapter) {
      fail(
        LifecycleError.Unexpected(
          DriverUnsupportedAdapterThrowable(id = driverId, adapter = MessagingAdapter::class),
        ),
      )
    }

    val newBroker = messagingDriver.createMessagingBroker(gradeway.environment)
    broker = CommonMessagingBroker(gradeway, newBroker)
    broker!!.open().bind()

    if (!broker!!.subscribe(MessagingConstants.SYNC_CHANNEL) { bytes -> handleIncoming(bytes) }) {
      gradeway.logger.warn(
        "Failed to subscribe to the '${MessagingConstants.SYNC_CHANNEL}' messaging channel.",
      )
    }
  }

  override fun disable(): LifecycleResult = lifecycle {
    broker?.close()?.bind()
    broker = null
  }

  override fun reload(): LifecycleResult = lifecycle {
    disable().bind()
    enable().bind()
  }

  override fun publish(payload: MessagingPayload): Boolean {
    // Other threads and servers can't see the change before it is committed. If they were told
    // earlier, they could read the old state and cache it again.
    val transaction = TransactionManager.currentOrNull()
    if (transaction == null || transaction.db != gradeway.database) {
      return dispatch(payload)
    }
    transaction.afterCommit { dispatch(payload) }
    return broker != null
  }

  @OptIn(ExperimentalSerializationApi::class)
  private fun dispatch(payload: MessagingPayload): Boolean {
    // Dispatched locally and synchronously regardless of whether a broker is connected, so
    // this server's own listeners (e.g., cache invalidation) react immediately, and messaging
    // being disabled/unavailable never leaves this server's own state stale. Messages that
    // come back over the broker are filtered out by serverId in handleIncoming to avoid a
    // second, duplicate local dispatch.
    listeners.forEach { listener -> runCatching { listener.onPayload(payload) } }

    val currentBroker = broker ?: return false

    return runCatching {
        val encodedPayload = ProtoBuf.encodeToByteArray<MessagingPayload>(payload)
        val networkPayload = NetworkPayload(serverId, encodedPayload)
        val encodedNetworkPayload = ProtoBuf.encodeToByteArray(networkPayload)

        currentBroker.publish(MessagingConstants.SYNC_CHANNEL, encodedNetworkPayload)
      }
      .getOrDefault(false)
  }

  override fun subscribe(listener: MessagingManager.Listener) {
    listeners.add(listener)
  }

  @OptIn(ExperimentalSerializationApi::class)
  private fun handleIncoming(bytes: ByteArray): Boolean {
    return runCatching {
      val networkPayload = ProtoBuf.decodeFromByteArray<NetworkPayload>(bytes)
      if (networkPayload.serverId == serverId) {
        return@runCatching
      }

      val payload = ProtoBuf.decodeFromByteArray<MessagingPayload>(networkPayload.payload)
      listeners.forEach { listener -> runCatching { listener.onPayload(payload) } }
    }
      .onFailure { throwable ->
        gradeway.logger.error(
          "Failed to process an incoming messaging payload: ${throwable.localizedMessage}",
        )
      }
      .isSuccess
  }

  /**
   * Translates a whole-entity change reported by Exposed's [EntityHook] into the matching
   * [MessagingPayload] and publishes it, covering the five primary entity types (role, group,
   * player, permission, permission template) without requiring any per-service-method
   * instrumentation. Relationship and attribute mutations are published explicitly at their
   * mutation sites instead, since the foreign keys they need are not recoverable from a bare
   * [EntityChange] once the underlying row has been removed.
   */
  private fun handleEntityChange(change: EntityChange) {
    val id = (change.entityId.value as? UUID)?.toString() ?: return
    val action = change.changeType.toMessagingAction()

    val payload: MessagingPayload =
      when (change.entityClass) {
        RoleRow -> RoleChangedPayload(id, action)
        GroupRow -> GroupChangedPayload(id, action)
        PlayerRow -> PlayerChangedPayload(id, action)
        PermissionRow -> PermissionChangedPayload(id, action)
        PermissionTemplateRow -> PermissionTemplateChangedPayload(id, action)
        else -> return
      }

    publish(payload)
  }

  private fun EntityChangeType.toMessagingAction(): MessagingAction =
    when (this) {
      EntityChangeType.Created -> MessagingAction.CREATED
      EntityChangeType.Updated -> MessagingAction.UPDATED
      EntityChangeType.Removed -> MessagingAction.DELETED
    }
}
