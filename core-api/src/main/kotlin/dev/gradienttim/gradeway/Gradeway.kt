/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

import dev.gradienttim.gradeway.configs.PlatformConfig
import dev.gradienttim.gradeway.services.*
import org.koin.mp.KoinPlatform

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
     * Provides functionality for managing permissions within the Gradeway system.
     *
     * This instance of `PermissionService` is associated with the Gradeway class and combines
     * the capabilities of three distinct permission services:
     * - `RolePermissionService`: Permissions specific to roles.
     * - `PlayerPermissionService`: Permissions associated with individual players.
     *
     * The `permissions` property serves as the central access point for handling and delegating
     * permission-related operations. It encompasses all permission management logic required to
     * support the Gradeway infrastructure, facilitating consistent and extendable behavior for
     * permission handling across roles, and players.
     */
    val permissions: PermissionService

    /**
     * Provides access to attribute-related operations combining both player and role attribute functionality.
     *
     * This property exposes an instance of [dev.gradienttim.gradeway.services.AttributeService], which acts as a unified interface
     * for managing attributes associated with players and roles within the Gradeway system.
     *
     * By bridging the capabilities of [dev.gradienttim.gradeway.services.attribute.PlayerAttributeService] and
     * [dev.gradienttim.gradeway.services.attribute.RoleAttributeService], it enables
     * streamlined management of attributes, offering cohesive operations for both entity types.
     *
     * Typical operations may include:
     * - Retrieving attributes linked to players or roles.
     * - Modifying existing attributes.
     * - Managing attribute metadata shared across the Gradeway ecosystem.
     */
    val attributes: AttributeService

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
         * Attempts to retrieve an instance of the Gradeway class if available from the Koin dependency injection framework.
         * Returns null if the instance is not found or if Koin has not been initialized.
         *
         * @return An instance of Gradeway or null if it is unavailable.
         */
        @JvmStatic
        fun getOrNull(): Gradeway<*>? = KoinPlatform.getKoinOrNull()?.getOrNull<Gradeway<*>>()

        /**
         * Retrieves an instance of the Gradeway class or throws an exception if it's unavailable.
         *
         * This method is used to get the global Gradeway instance from the Koin dependency injection framework.
         * If the instance is not found or if Koin is not initialized, an error is thrown.
         *
         * @return The Gradeway instance.
         * @throws IllegalStateException if the Gradeway instance or the global Koin scope is not initialized.
         */
        @JvmStatic
        fun getOrThrow(): Gradeway<*> = getOrNull()
            ?: error("The global Koin scope or the Gradeway instance was not initialized yet.")
    }
}
