/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

import dev.gradienttim.gradeway.configs.PlatformConfig
import dev.gradienttim.gradeway.services.*
import dev.gradienttim.gradeway.services.attribute.PlayerAttributeService
import dev.gradienttim.gradeway.services.attribute.RoleAttributeService
import dev.gradienttim.gradeway.services.permission.GroupPermissionService
import dev.gradienttim.gradeway.services.permission.PlayerPermissionService
import dev.gradienttim.gradeway.services.permission.RolePermissionService

/**
 * Core interface representing the Gradeway system, which provides services for managing roles
 * and players. This serves as the main access point for interacting with the Gradeway infrastructure.
 */
interface Gradeway<TPlatformConfig : PlatformConfig> {
    /**
     * Represents the default configuration for the platform within the Gradeway system.
     *
     * This variable provides a predefined platform configuration that can be used as the base
     * or fallback setup. It serves as the initial configuration for the platform before any
     * customizations or modifications are applied.
     *
     * Typically, this configuration is designed to meet the general requirements of the system
     * and acts as a foundational setup. It may include default parameters, rules, or states
     * needed for the platform's operation.
     */
    val defaultPlatformConfig: TPlatformConfig

    /**
     * Manages the permission nodes themselves, and answers who effectively has a permission and why.
     */
    val permissions: PermissionService

    /**
     * Manages permission templates and the roles, players and groups they are linked or applied to.
     */
    val templates: PermissionTemplateService

    /**
     * Manages the permissions of roles.
     */
    val rolePermissions: RolePermissionService

    /**
     * Manages the permissions of players.
     */
    val playerPermissions: PlayerPermissionService

    /**
     * Manages the permissions of groups.
     */
    val groupPermissions: GroupPermissionService

    /**
     * Manages the attributes of roles.
     */
    val roleAttributes: RoleAttributeService

    /**
     * Manages the attributes of players.
     */
    val playerAttributes: PlayerAttributeService

    /**
     * Provides access to player-related operations within the system.
     *
     * This property exposes an instance of [dev.gradienttim.gradeway.services.PlayerService], enabling the management of players
     * through operations such as creation, deletion, modification, and querying of player entities.
     * It serves as a core component for player management functionality in the Gradeway ecosystem,
     * abstracting lower-level operations into a cohesive interface.
     *
     * Typical operations include:
     * - Creating players with unique IDs and names.
     * - Deleting players by their identifiers.
     * - Updating attributes like player names.
     * - Querying player existence and retrieving player details by ID or name.
     */
    val players: PlayerService

    /**
     * Provides access to group-related operations within the Gradeway system.
     *
     * This property facilitates interactions with the `GroupService` interface,
     * which manages the creation, deletion, and modification of groups, as well
     * as performs query operations such as finding or listing existing groups.
     */
    val groups: GroupService

    /**
     * Manages and provides access to the track management service within the application.
     *
     * This service is responsible for handling operations related to tracks,
     * such as creating, modifying, or retrieving track-related information. Tracks
     * are typically used to define hierarchical progressions or organizational structures
     * for entities such as users, roles, or groups within the system.
     */
    val tracks: TrackService

    /**
     * Provides access to role-related operations within the system.
     *
     * This property exposes an instance of [dev.gradienttim.gradeway.services.RoleService], which allows managing roles such as
     * creating, deleting, updating, and querying role entities. It serves as a core component
     * for role management functionality in the Gradeway ecosystem, abstracting lower-level
     * operations into a cohesive interface.
     *
     * Typical operations include:
     * - Creating roles with unique names.
     * - Managing role attributes like weight and name.
     * - Checking the existence of roles by ID or name.
     * - Finding roles by their identifiers or names.
     */
    val roles: RoleService

    /**
     * Provides access to the system's logging services.
     *
     * The `logs` property is an instance of `LogService`, which facilitates logging operations
     * and potentially integrates audit log capabilities through its superinterface `AuditLogService`.
     * It serves as the logging utility within the `Gradeway` system, enabling centralized
     * and structured logging functionality.
     */
    val logs: LogService

    companion object {
        /**
         * Returns the currently loaded Gradeway instance.
         *
         * @return The Gradeway instance, or null if Gradeway is not loaded.
         */
        @JvmStatic
        fun getOrNull(): Gradeway<*>? = GradewayProvider.getOrNull()

        /**
         * Returns the currently loaded Gradeway instance or throws if there is none.
         *
         * @return The Gradeway instance.
         * @throws IllegalStateException if Gradeway is not loaded.
         */
        @JvmStatic
        fun getOrThrow(): Gradeway<*> = getOrNull() ?: error("Gradeway is not loaded.")
    }
}
