/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.configs

import com.akuleshov7.ktoml.annotations.TomlComments
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class GradewayConfig(
    override var version: Int = LATEST_VERSION,

    @TomlComments(
        "Defines the prefix that is prepended to messages sent by Gradeway.",
        "Supports MiniMessage formatting."
    )
    val prefix: String = "<gradient:#ed751f:#e89e1e>Gradeway</gradient> <dark_gray>›</dark_gray> ",

    @TomlComments(
        "Defines the primary color used throughout Gradeway messages.",
        "Must be a hex color code."
    )
    val primaryColor: String = "#ed751f",

    @TomlComments(
        "Defines the secondary color used throughout Gradeway messages.",
        "Must be a hex color code."
    )
    val secondaryColor: String = "#e89e1e",

    @TomlComments(
        "Defines the default locale used throughout Gradeway messages.",
        "Used when a player's own locale has no language file.",
        "Must be a valid locale string, e.g. en, de or pt_BR.",
        "A matching language file (e.g. de.properties) must exist in the languages folder."
    )
    val defaultLocale: String = DEFAULT_LOCALE.toString(),

    @TomlComments(
        "Defines the maximum decompressed size, in bytes, allowed when importing a backup or migration file.",
        "Protects against decompression-bomb archives that expand to consume excessive memory once decompressed.",
        "Increase this if your server has a very large dataset and legitimate imports are being rejected."
    )
    @Suppress("MagicNumber")
    val maxImportSizeBytes: Long = 2L * 1024 * 1024 * 1024,

    @TomlComments(
        "Controls when players automatically receive the default role.",
        "The default role is selected with '/gradeway role default set <role>'."
    )
    val defaultRole: DefaultRoleConfig = DefaultRoleConfig(),

    @TomlComments(
        "Controls how changes are recorded in the audit log."
    )
    val auditLog: AuditLogConfig = AuditLogConfig(),

    @TomlComments(
        "Controls checking GitHub for new Gradeway releases."
    )
    val updateChecker: UpdateCheckerConfig = UpdateCheckerConfig(),
) : BaseConfig {
    @Serializable
    data class UpdateCheckerConfig(
        @TomlComments(
            "Controls whether Gradeway checks for new releases and logs them to the console."
        )
        var enabled: Boolean = true,

        @TomlComments(
            "Defines how often, in hours, Gradeway checks for new releases.",
            "Values below 1 are treated as 1."
        )
        @Suppress("MagicNumber")
        val intervalHours: Long = 6,

        @TomlComments(
            "Notifies players with the 'gradeway.update.notify' permission or op about new releases when they join.",
            "Only applies to servers (Bukkit, Paper), not proxies."
        )
        val notifyOnJoin: Boolean = true,
    )

    @Serializable
    data class DefaultRoleConfig(
        @TomlComments(
            "Assigns the default role to players when they join for the first time",
            "and also makes it their primary role."
        )
        val assignOnFirstJoin: Boolean = true,

        @TomlComments(
            "Assigns the default role on every join to players who have no primary role.",
            "This also covers existing players, but re-applies the default role after",
            "their primary role has been cleared."
        )
        val assignWhenNoPrimaryRole: Boolean = false,
    )

    @Serializable
    data class AuditLogConfig(
        @TomlComments(
            "Controls whether changes are recorded in the audit log."
        )
        val enabled: Boolean = true,

        @TomlComments(
            "Controls whether each recorded audit log entry also sends a notification.",
            "Requires notifications to be enabled in drivers.toml."
        )
        val notify: Boolean = true,
    )

    companion object {
        const val LATEST_VERSION: Int = 6
        val DEFAULT_LOCALE: Locale = Locale.ENGLISH
    }
}
