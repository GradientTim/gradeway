/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.configs

import com.akuleshov7.ktoml.annotations.TomlComments
import kotlinx.serialization.Serializable

@Serializable
data class DriversConfig(
    override var version: Int = LATEST_VERSION,
    val database: DatabaseDriverConfig = DatabaseDriverConfig(),
    val messaging: MessagingDriverConfig = MessagingDriverConfig(),
    val notification: NotificationDriverConfig = NotificationDriverConfig(),
) : BaseConfig {
    @Serializable
    data class DatabaseDriverConfig(
        @TomlComments(
            "Defines the database type that Gradeway should use.",
            "Use the 'id' of the installed database driver."
        )
        var driver: String = "postgres",

        @TomlComments(
            "Defines the prefix for all Gradeway database tables.",
            "Set the value to an empty string to not use a prefix."
        )
        val prefix: String = "gradeway_",

        @TomlComments(
            "Controls the database connection pool.",
            "Times are in milliseconds. SQLite always uses a single connection."
        )
        val pool: DatabasePoolConfig = DatabasePoolConfig(),
    )

    @Serializable
    @Suppress("MagicNumber")
    data class DatabasePoolConfig(
        @TomlComments(
            "Defines the maximum number of open connections, idle and in use."
        )
        val maximumPoolSize: Int = 10,

        @TomlComments(
            "Defines the minimum number of idle connections kept open.",
            "Values above maximumPoolSize are treated as maximumPoolSize."
        )
        val minimumIdle: Int = 10,

        @TomlComments(
            "Defines how long to wait for a free connection before failing."
        )
        val connectionTimeout: Long = 30_000,

        @TomlComments(
            "Defines how long a connection may stay idle before it is closed.",
            "Only applies while more than minimumIdle connections are open. 0 never closes idle connections."
        )
        val idleTimeout: Long = 600_000,

        @TomlComments(
            "Defines the maximum lifetime of a connection. 0 means no limit.",
            "Keep it a few seconds below any connection time limit of the database server",
            "(e.g. wait_timeout on MySQL and MariaDB)."
        )
        val maxLifetime: Long = 1_800_000,

        @TomlComments(
            "Defines how often idle connections are pinged to keep them alive. 0 disables it."
        )
        val keepaliveTime: Long = 120_000,
    )

    @Serializable
    data class MessagingDriverConfig(
        @TomlComments(
            "Controls whether messaging should be enabled or disabled.",
            "If messaging is disabled, data can no longer be synchronized in real time."
        )
        val enabled: Boolean = false,

        @TomlComments(
            "Defines the type of messaging service.",
            "Use the 'id' of the installed messaging driver."
        )
        val driver: String = "",
    )

    @Serializable
    data class NotificationDriverConfig(
        @TomlComments(
            "Controls whether notifications are sent to external services."
        )
        val enabled: Boolean = false,

        @TomlComments(
            "Defines the notification services to send notifications to.",
            "Use the 'id' of each installed notification driver",
            "(built-in: \"console\", \"discord\", \"ingame\", \"slack\", \"webhook\").",
            "Every notification is sent to all listed drivers."
        )
        val drivers: List<String> = emptyList(),

        @TomlComments(
            "Only send notifications for these target types (e.g. \"role\", \"role_permission\", \"player_role\").",
            "Leave empty to send notifications for every target type."
        )
        val targets: List<String> = emptyList(),

        @TomlComments(
            "Only send notifications for these actions (e.g. \"create\", \"update\", \"delete\").",
            "Leave empty to send notifications for every action."
        )
        val actions: List<String> = emptyList(),
    )

    companion object {
        const val LATEST_VERSION: Int = 3
    }
}
