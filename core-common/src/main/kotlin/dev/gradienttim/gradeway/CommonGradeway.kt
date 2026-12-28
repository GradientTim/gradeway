/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.configs.PlatformConfig
import dev.gradienttim.gradeway.constants.ScheduleConstants
import dev.gradienttim.gradeway.driver.meta.DriverType
import dev.gradienttim.gradeway.event.handleRemoteEvent
import dev.gradienttim.gradeway.events.lifecycle.GradewayDisabledEvent
import dev.gradienttim.gradeway.events.lifecycle.GradewayEnabledEvent
import dev.gradienttim.gradeway.events.lifecycle.GradewayLoadedEvent
import dev.gradienttim.gradeway.events.lifecycle.GradewayReloadedEvent
import dev.gradienttim.gradeway.managers.*
import dev.gradienttim.gradeway.notification.drivers.console.ConsoleNotificationDriver
import dev.gradienttim.gradeway.notification.drivers.discord.DiscordNotificationDriver
import dev.gradienttim.gradeway.notification.drivers.slack.SlackNotificationDriver
import dev.gradienttim.gradeway.notification.drivers.webhook.WebhookNotificationDriver
import dev.gradienttim.gradeway.platform.*
import dev.gradienttim.gradeway.services.*
import dev.gradienttim.gradeway.services.attribute.PlayerAttributeService
import dev.gradienttim.gradeway.services.attribute.RoleAttributeService
import dev.gradienttim.gradeway.services.permission.GroupPermissionService
import dev.gradienttim.gradeway.services.permission.PlayerPermissionService
import dev.gradienttim.gradeway.services.permission.RolePermissionService
import dev.gradienttim.gradeway.utilities.Store
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleError
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResultScope
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import dev.gradienttim.gradeway.utilities.result.onFailure
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.serialization.KSerializer
import net.kyori.adventure.text.minimessage.MiniMessage
import org.jetbrains.exposed.v1.jdbc.Database

class CommonGradeway<TPlatformConfig : PlatformConfig>(
  override val logger: Logger,
  override val stores: Stores,
  override val scheduler: Scheduler,
  override val directory: Path,
  override val defaultPlatformConfig: TPlatformConfig,
  override val platformConfigSerializer: KSerializer<TPlatformConfig>,
  private val knownPermissionSource: KnownPermissionSource,
) : GradewayLifecycle<TPlatformConfig> {
  override val now: () -> Instant = { Instant.now() }
  override var state: GradewayState = GradewayState.UNLOADED
  override val events: EventManager = CommonEventManager(logger)
  override val caches: Caches by lazy { CommonCaches(this) }
  override val environment by lazy { CommonEnvironment(this) }

  override val permissions: PermissionService by lazy { CommonPermissionService(this) }
  override val templates: PermissionTemplateService by lazy {
    CommonPermissionTemplateService(this)
  }
  override val rolePermissions: RolePermissionService by lazy { CommonRolePermissionService(this) }
  override val playerPermissions: PlayerPermissionService by lazy {
    CommonPlayerPermissionService(this)
  }
  override val groupPermissions: GroupPermissionService by lazy {
    CommonGroupPermissionService(this)
  }
  override val roleAttributes: RoleAttributeService by lazy { CommonRoleAttributeService(this) }
  override val playerAttributes: PlayerAttributeService by lazy {
    CommonPlayerAttributeService(this)
  }
  override val players: PlayerService by lazy { CommonPlayerService(this) }
  override val groups: GroupService by lazy { CommonGroupService(this) }
  override val tracks: TrackService by lazy { CommonTrackService(this) }
  override val roles: RoleService by lazy { CommonRoleService(this) }
  override val logs: LogService by lazy { CommonLogService(this) }

  override val knownPermissions: KnownPermissionsManager by lazy { CommonKnownPermissionManager() }
  override val notifications: NotificationManager by lazy { CommonNotificationManager(this) }
  override val confirmations: ConfirmationManager by lazy { CommonConfirmationManager(this) }
  override val migrations: MigrationManager by lazy { CommonMigrationManager(this) }
  override val messaging: MessagingManager by lazy {
    CommonMessagingManager(this).apply { subscribe { payload -> handleRemoteEvent(payload) } }
  }
  override val databases: DatabaseManager by lazy { CommonDatabaseManager(this) }
  override val languages: LanguageManager by lazy { CommonLanguageManager(this) }
  override val drivers: DriverManager by lazy { CommonDriverManager(this) }
  override val configs: ConfigManager<TPlatformConfig> by lazy { CommonConfigManager(this) }
  override val backups: BackupManager by lazy { CommonBackupManager(this) }
  override val updates: UpdateManager by lazy { CommonUpdateManager(this) }

  internal lateinit var miniMessage: MiniMessage
  internal lateinit var database: Database

  private var expirySweepTask: Scheduler.Task? = null
  private var auditLogCleanupTask: Scheduler.Task? = null

  @OptIn(InternalGradewayApi::class)
  override fun load(): LifecycleResult = lifecycle {
    if (!state.allowLoad) fail(LifecycleError.AlreadyLoaded)
    state = GradewayState.PROCESSING

    if (!Files.exists(directory)) {
      Files.createDirectory(directory)
    }

    GradewayProvider.register(this@CommonGradeway)

    configs.load().bind()
    drivers.load().bind()
    languages.load().bind()
    messaging.load().bind()

    drivers.registerDriver("console", DriverType.NOTIFICATION, ConsoleNotificationDriver())
    drivers.registerDriver("webhook", DriverType.NOTIFICATION, WebhookNotificationDriver())
    drivers.registerDriver("discord", DriverType.NOTIFICATION, DiscordNotificationDriver())
    drivers.registerDriver("slack", DriverType.NOTIFICATION, SlackNotificationDriver())

    migrations.load().bind()

    state = GradewayState.LOADED
    events.fire(GradewayLoadedEvent())
  }
    .onFailure { error ->
      logger.panic(error.cause())
      // A rejected second load() must leave the running instance untouched.
      if (error != LifecycleError.AlreadyLoaded) {
        unregisterFromProvider()
        state = GradewayState.UNLOADED
      }
    }

  override fun unload(): LifecycleResult = lifecycle {
    if (!state.allowUnload) fail(LifecycleError.AlreadyUnloaded)
    state = GradewayState.PROCESSING

    stores.clearAll().onFailure { error ->
      // use log warnings instead of panic/error as some stores
      // like BukkitPersistentNotificationStore has a legitimate reason to fail
      when (error) {
        is Store.ClearError.Unexpected -> {
          logger.warn("Failed to clear stores: ${error.throwable.localizedMessage}")
        }
      }
    }

    caches.invalidateAll()

    knownPermissions.unload().bind()
    messaging.unload().bind()
    languages.unload().bind()
    drivers.unload().bind()
    migrations.unload().bind()

    unregisterFromProvider()

    state = GradewayState.UNLOADED
  }
    .onFailure { error ->
      logger.panic(error.cause())
      if (error != LifecycleError.AlreadyUnloaded) {
        state = GradewayState.LOADED
      }
    }

  override fun reload(): LifecycleResult = lifecycle {
    checkIsLoaded()

    configs.load().bind()
    messaging.reload().bind()
    languages.reload().bind()
    notifications.reload().bind()
    updates.reload().bind()

    events.fire(GradewayReloadedEvent())
  }
    .onFailure { error ->
      logger.panic(error.cause())
    }

  override fun enable(): LifecycleResult = lifecycle {
    checkIsLoaded()

    databases.enable().bind()
    messaging.enable().bind()
    notifications.enable().bind()
    updates.enable().bind()

    caches.suggestions.initialize()
    knownPermissions.seed(knownPermissionSource.collect())

    expirySweepTask =
      scheduler.runTaskTimer(
        interval = ScheduleConstants.EXPIRY_SWEEP_INTERVAL_SECONDS,
        intervalUnit = TimeUnit.SECONDS,
      ) {
        players.removeExpiredRoles(Actor.System).onFailure {
          logger.warn("Failed to sweep expired player roles: $it")
        }
        playerPermissions.removeExpiredPermissions(Actor.System).onFailure {
          logger.warn("Failed to sweep expired player permissions: $it")
        }
      }

    auditLogCleanupTask =
      scheduler.runTaskTimer(
        interval = ScheduleConstants.AUDIT_LOG_CLEANUP_INTERVAL_HOURS,
        intervalUnit = TimeUnit.HOURS,
      ) {
        // The first cleanup can delete a lot of entries, which must not block the server thread.
        if (configs.gradewayEntry.config.auditLog.retentionDays > 0) {
          Thread.ofVirtual().name("gradeway-audit-log-cleanup").start(::deleteExpiredAuditLogs)
        }
      }

    events.fire(GradewayEnabledEvent())
  }
    .onFailure { error ->
      logger.panic(error.cause())
    }

  override fun disable(): LifecycleResult = lifecycle {
    checkIsLoaded()

    expirySweepTask?.cancel()
    expirySweepTask = null
    auditLogCleanupTask?.cancel()
    auditLogCleanupTask = null

    databases.disable().bind()
    messaging.disable().bind()
    confirmations.disable().bind()
    notifications.disable().bind()
    updates.disable().bind()

    events.fire(GradewayDisabledEvent())
  }
    .onFailure { error ->
      logger.panic(error.cause())
    }

  internal fun deleteExpiredAuditLogs() {
    val retentionDays = configs.gradewayEntry.config.auditLog.retentionDays
    if (retentionDays <= 0) return

    logs.deleteAuditLogsBefore(now().minus(Duration.ofDays(retentionDays.toLong()))).onFailure {
      logger.warn("Failed to delete expired audit log entries: $it")
    }
  }

  private fun LifecycleResultScope.checkIsLoaded() {
    if (state != GradewayState.LOADED) {
      fail(LifecycleError.NotLoaded)
    }
  }

  @OptIn(InternalGradewayApi::class)
  private fun unregisterFromProvider() {
    if (GradewayProvider.getOrNull() === this) {
      GradewayProvider.unregister()
    }
  }
}
