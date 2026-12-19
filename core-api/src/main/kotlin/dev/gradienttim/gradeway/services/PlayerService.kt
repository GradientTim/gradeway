/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.query.Repository
import dev.gradienttim.gradeway.services.player.RolePlayerService
import dev.gradienttim.gradeway.services.shared.SharedAttributeService
import dev.gradienttim.gradeway.services.shared.SharedPermissionService
import dev.gradienttim.gradeway.spec.PlayerCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.util.*

/**
 * Service interface for managing player entities. It defines operations for creating, updating,
 * retrieving, and deleting players, along with checks for their existence.
 */
interface PlayerService : RolePlayerService, SharedAttributeService<PlayerEntity, PlayerAttributeEntity>,
    SharedPermissionService<PlayerEntity, PlayerPermissionEntity>, Repository<PlayerEntity> {
    /**
     * Creates a new player with the specified unique identifier and name.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player to be created.
     * @param name The name of the player to be created.
     * @param builder Configures further properties of the player before it is created.
     * @return An instance of [GradewayResult] containing [CreatePlayerError] if the creation fails,
     *         or the created player if the creation succeeds.
     */
    fun create(
        actor: Actor,
        id: UUID,
        name: String,
        builder: PlayerCreateSpec.() -> Unit,
    ): GradewayResult<PlayerEntity, CreatePlayerError>

    /**
     * Creates a player without configuring further properties.
     *
     * @see create
     */
    fun create(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<PlayerEntity, CreatePlayerError> = create(actor, id, name) {}

    /**
     * Creates a player with the properties of [spec], which is copied and not modified.
     *
     * @see create
     */
    fun create(
        actor: Actor,
        spec: PlayerCreateSpec,
    ): GradewayResult<PlayerEntity, CreatePlayerError> = create(actor, spec.id, spec.name) {
        weight = spec.weight
    }

    /**
     * Deletes a player identified by the given unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player to be deleted.
     * @return An instance of [GradewayResult] containing [DeletePlayerError] if the deletion fails,
     *         or [Unit] if the deletion succeeds.
     */
    fun delete(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, DeletePlayerError>

    /**
     * Updates the name of a player identified by the specified unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose name is to be updated.
     * @param name The new name to assign to the player.
     * @return An instance of [GradewayResult] containing [SetNameError] if the update fails,
     *         or `true` if the update succeeds.
     */
    fun setName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Boolean, SetNameError>

    /**
     * Updates the name of the specified player entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity whose name is to be updated.
     * @param name The new name to assign to the player entity.
     * @return An instance of [GradewayResult] containing [SetNameError] if the update fails,
     *         or `true` if the update succeeds.
     */
    fun setName(
        actor: Actor,
        entity: PlayerEntity,
        name: String,
    ): GradewayResult<Boolean, SetNameError>

    /**
     * Updates the weight of a player identified by the specified unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose weight is to be updated.
     * @param weight The new weight to assign to the player.
     * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails,
     *         or `true` if the update succeeds.
     */
    fun setWeight(
        actor: Actor,
        id: UUID,
        weight: Int,
    ): GradewayResult<Boolean, SetWeightError>

    /**
     * Updates the weight of the specified player entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity whose weight is to be updated.
     * @param weight The new weight to assign to the player entity.
     * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails,
     *         or `true` if the update succeeds.
     */
    fun setWeight(
        actor: Actor,
        entity: PlayerEntity,
        weight: Int,
    ): GradewayResult<Boolean, SetWeightError>

    /**
     * Updates the weight of a player identified by its unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose weight needs to be updated.
     * @param weight The new weight to assign to the player entity.
     * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails,
     *         or `true` if the update succeeds.
     */
    fun setWeight(
        actor: Actor,
        idOrName: String,
        weight: Int,
    ): GradewayResult<Boolean, SetWeightError>

    /**
     * Retrieves a player entity by its unique identifier.
     *
     * @param id The unique identifier of the player to be retrieved.
     * @return The [PlayerEntity] associated with the specified identifier, or null if no such entity exists.
     */
    fun findById(id: UUID): PlayerEntity?

    /**
     * Retrieves a player entity by its name.
     *
     * @param name The name of the player to be retrieved.
     * @return The [PlayerEntity] associated with the specified name, or null if no such entity exists.
     */
    fun findByName(name: String): PlayerEntity?

    /**
     * Retrieves a player entity by its unique identifier or name.
     *
     * @param value The unique identifier or name of the player to be retrieved.
     * @return The [PlayerEntity] associated with the specified identifier or name, or null if no such entity exists.
     */
    fun findByIdOrName(value: String): PlayerEntity?

    /**
     * Checks whether an entity with the specified unique identifier exists.
     *
     * @param id The unique identifier of the entity to check for existence.
     * @return `true` if an entity with the specified identifier exists, `false` otherwise.
     */
    @Deprecated(
        message = "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("findById(id) != null"),
        level = DeprecationLevel.ERROR
    )
    fun existsById(id: UUID): Boolean

    /**
     * Checks whether an entity with the specified name exists.
     *
     * @param name The name of the entity to check for existence.
     * @return `true` if an entity with the specified name exists, `false` otherwise.
     */
    @Deprecated(
        message = "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("findByName(name) != null"),
        level = DeprecationLevel.ERROR
    )
    fun existsByName(name: String): Boolean

    /**
     * Checks whether an entity with the specified unique identifier or name exists.
     *
     * @param value The unique identifier or name of the entity to check for existence.
     * @return `true` if an entity with the specified identifier or name exists, `false` otherwise.
     */
    @Deprecated(
        message = "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("existsByIdOrName(value) != null"),
        level = DeprecationLevel.ERROR
    )
    fun existsByIdOrName(value: String): Boolean

    /**
     * Retrieves the primary role associated with the player identified by the given unique identifier.
     *
     * @param id The unique identifier of the player whose primary role is to be retrieved.
     * @return The [RoleEntity] representing the player's primary role, or `null` if no primary role is found.
     */
    fun getPrimaryRole(id: UUID): RoleEntity?

    /**
     * Retrieves the primary role associated with the specified player entity.
     *
     * @param entity The player entity whose primary role is to be retrieved.
     * @return The [RoleEntity] representing the player's primary role, or `null` if no primary role is found.
     */
    fun getPrimaryRole(entity: PlayerEntity): RoleEntity?

    /**
     * Resolves the effective weight of a player, i.e., its own explicitly configured weight if set,
     * otherwise the highest effective weight among its active (non-expired, non-paused) roles, or
     * `0` if neither is available.
     *
     * @param id The unique identifier of the player.
     * @return The effective weight of the player.
     */
    fun getEffectiveWeight(id: UUID): Int

    /**
     * Resolves the effective weight of a player, i.e., its own explicitly configured weight if set,
     * otherwise the highest effective weight among its active (non-expired, non-paused) roles, or
     * `0` if neither is available.
     *
     * @param entity The player entity.
     * @return The effective weight of the player.
     */
    fun getEffectiveWeight(entity: PlayerEntity): Int

    /**
     * Resolves the effective weight of a player, i.e., its own explicitly configured weight if set,
     * otherwise the highest effective weight among its active (non-expired, non-paused) roles, or
     * `0` if neither is available.
     *
     * @param idOrName The unique identifier or name of the player.
     * @return The effective weight of the player.
     */
    fun getEffectiveWeight(idOrName: String): Int

    /**
     * Removes every expired, non-paused role from each of the given players in a single batched
     * operation. Intended for periodic maintenance sweeps over a bounded set of players (e.g., all
     * currently online players) rather than a per-player loop.
     *
     * @param actor The actor performing the operation.
     * @param playerIds The unique identifiers of the players whose expired roles should be removed.
     * @return Either an error of type [RemoveExpiredRolesError] if the operation fails, or the list of
     *         `(playerId, role)` pairs describing every role that was removed.
     */
    fun removeExpiredRoles(
        actor: Actor,
        playerIds: Collection<UUID>,
    ): GradewayResult<List<Pair<UUID, RoleEntity>>, RemoveExpiredRolesError>

    /**
     * Removes every expired, non-paused role from every player, regardless of online status.
     * Intended for a periodic maintenance sweep of the whole player-role table, so that a role's
     * permissions stop applying at (close to) the moment it expires rather than waiting for that
     * player's permission cache entry to naturally miss or be otherwise invalidated.
     *
     *
     * @param actor The actor performing the operation.
     * @return Either an error of type [RemoveExpiredRolesError] if the operation fails, or the list of
     *         `(playerId, role)` pairs describing every role that was removed.
     */
    fun removeExpiredRoles(
        actor: Actor,
    ): GradewayResult<List<Pair<UUID, RoleEntity>>, RemoveExpiredRolesError>

    sealed interface CreatePlayerError {
        object Cancelled : CreatePlayerError, EventCancelledError
        object EntityAlreadyExists : CreatePlayerError
        object InvalidName : CreatePlayerError
        data class Unexpected(val throwable: Throwable) : CreatePlayerError
    }

    sealed interface DeletePlayerError {
        object Cancelled : DeletePlayerError, EventCancelledError
        object EntityNotFound : DeletePlayerError
        data class Unexpected(val throwable: Throwable) : DeletePlayerError
    }

    sealed interface SetNameError {
        object Cancelled : SetNameError, EventCancelledError
        object EntityNotFound : SetNameError
        object InvalidName : SetNameError
        data class Unexpected(val throwable: Throwable) : SetNameError
    }

    sealed interface SetWeightError {
        object Cancelled : SetWeightError, EventCancelledError
        object EntityNotFound : SetWeightError
        data class Unexpected(val throwable: Throwable) : SetWeightError
    }

    sealed interface AddRoleError {
        object Cancelled : AddRoleError, EventCancelledError
        object EntityNotFound : AddRoleError
        object TargetNotFound : AddRoleError
        object AlreadyExists : AddRoleError
        object UntilInPast : AddRoleError
        data class Unexpected(val throwable: Throwable) : AddRoleError
    }

    sealed interface RemoveRoleError {
        object Cancelled : RemoveRoleError, EventCancelledError
        object EntityNotFound : RemoveRoleError
        object TargetNotFound : RemoveRoleError
        object NotExists : RemoveRoleError
        data class Unexpected(val throwable: Throwable) : RemoveRoleError
    }

    sealed interface SetRoleUntilAtError {
        object Cancelled : SetRoleUntilAtError, EventCancelledError
        object EntityNotFound : SetRoleUntilAtError
        object TargetNotFound : SetRoleUntilAtError
        object RelationNotFound : SetRoleUntilAtError
        object UntilInPast : SetRoleUntilAtError
        data class Unexpected(val throwable: Throwable) : SetRoleUntilAtError
    }

    sealed interface SetRolePausedAtError {
        object Cancelled : SetRolePausedAtError, EventCancelledError
        object EntityNotFound : SetRolePausedAtError
        object TargetNotFound : SetRolePausedAtError
        object RelationNotFound : SetRolePausedAtError
        object PauseInPast : SetRolePausedAtError
        data class Unexpected(val throwable: Throwable) : SetRolePausedAtError
    }

    sealed interface PauseRoleError {
        object Cancelled : PauseRoleError, EventCancelledError
        object EntityNotFound : PauseRoleError
        object TargetNotFound : PauseRoleError
        object RelationNotFound : PauseRoleError
        object AlreadyPaused : PauseRoleError
        data class Unexpected(val throwable: Throwable) : PauseRoleError
    }

    sealed interface ResumeRoleError {
        object Cancelled : ResumeRoleError, EventCancelledError
        object EntityNotFound : ResumeRoleError
        object TargetNotFound : ResumeRoleError
        object RelationNotFound : ResumeRoleError
        object NotPaused : ResumeRoleError
        data class Unexpected(val throwable: Throwable) : ResumeRoleError
    }

    sealed interface SetPrimaryRoleError {
        object Cancelled : SetPrimaryRoleError, EventCancelledError
        object EntityNotFound : SetPrimaryRoleError
        object TargetNotFound : SetPrimaryRoleError
        object AlreadyPrimary : SetPrimaryRoleError
        data class Unexpected(val throwable: Throwable) : SetPrimaryRoleError
    }

    sealed interface ApplyDefaultRoleError {
        object Cancelled : ApplyDefaultRoleError, EventCancelledError
        object EntityNotFound : ApplyDefaultRoleError
        data class Unexpected(val throwable: Throwable) : ApplyDefaultRoleError
    }

    sealed interface ClearPrimaryRoleError {
        object Cancelled : ClearPrimaryRoleError, EventCancelledError
        object EntityNotFound : ClearPrimaryRoleError
        object NoPrimaryRole : ClearPrimaryRoleError
        data class Unexpected(val throwable: Throwable) : ClearPrimaryRoleError
    }

    sealed interface RemoveExpiredRolesError {
        object EntityNotFound : RemoveExpiredRolesError
        data class Unexpected(val throwable: Throwable) : RemoveExpiredRolesError
    }
}
