/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.player.PlayerRoleRow
import dev.gradienttim.gradeway.database.models.player.PlayerRolesTable
import dev.gradienttim.gradeway.database.models.player.PlayerRow
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.player.*
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.player.*
import dev.gradienttim.gradeway.extensions.eqUuidStr
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.extensions.isNameValid
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.platform.CommonCaches
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.query.playerQuery
import dev.gradienttim.gradeway.spec.PlayerCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.util.*

@Suppress("LargeClass", "TooManyFunctions")
class CommonPlayerService(
    val gradeway: CommonGradeway<*>
) : PlayerService {
    init {
        gradeway.messaging.subscribe { payload -> invalidateWeightFor(payload) }
    }

    override fun query(): Query<PlayerEntity> = gradeway.playerQuery()

    override fun create(
        actor: Actor,
        id: UUID,
        name: String,
        builder: PlayerCreateSpec.() -> Unit,
    ): GradewayResult<CommonPlayerEntity, PlayerService.CreatePlayerError> =
        gradeway.audited<_, PlayerService.CreatePlayerError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PlayerService.CreatePlayerError.EntityAlreadyExists
                } else {
                    PlayerService.CreatePlayerError.Unexpected(throwable)
                }
            },
        ) { audit ->
            val spec = PlayerCreateSpec(id, name).apply(builder)
            fireCancellable(gradeway, PlayerCreateEvent(actor, spec), PlayerService.CreatePlayerError.Cancelled)
            if (!spec.name.isNameValid(TableConstants.PLAYERS_TABLE_MAX_NAME_LENGTH)) {
                fail(PlayerService.CreatePlayerError.InvalidName)
            }
            transaction(gradeway.database) {
                PlayerRow.new(id) {
                    this.name = spec.name
                    this.weight = spec.weight
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(PlayerCreatedEvent(actor, it.id, it.name, it.weight))
                }
            }
        }

    override fun delete(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PlayerService.DeletePlayerError> =
        gradeway.audited<_, PlayerService.DeletePlayerError>(
            actor = actor,
            onException = PlayerService.DeletePlayerError::Unexpected,
        ) { audit ->
            val entity = findById(id) ?: fail(PlayerService.DeletePlayerError.EntityNotFound)
            fireCancellable(gradeway, PlayerDeleteEvent(actor, entity), PlayerService.DeletePlayerError.Cancelled)
            transaction(gradeway.database) {
                audit.deleted(entity)
                audit.emit(PlayerDeletedEvent(actor, entity.id, entity.name))
                entity.row.delete()
            }
        }

    override fun setName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Boolean, PlayerService.SetNameError> =
        resulted<_, PlayerService.SetNameError>(PlayerService.SetNameError::Unexpected) {
            val entity = findById(id) ?: fail(PlayerService.SetNameError.EntityNotFound)
            setName(actor, entity, name).bind()
        }

    override fun setName(
        actor: Actor,
        entity: PlayerEntity,
        name: String,
    ): GradewayResult<Boolean, PlayerService.SetNameError> =
        gradeway.audited<_, PlayerService.SetNameError>(actor, PlayerService.SetNameError::Unexpected) { audit ->
            if (!name.isNameValid(TableConstants.PLAYERS_TABLE_MAX_NAME_LENGTH)) {
                fail(PlayerService.SetNameError.InvalidName)
            }
            if (entity !is CommonPlayerEntity) {
                val throwable = Throwable("Entity is not a type of CommonPlayerEntity")
                fail(PlayerService.SetNameError.Unexpected(throwable))
            }
            fireCancellable(gradeway, PlayerRenameEvent(actor, entity, name), PlayerService.SetNameError.Cancelled)
            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(PlayerRenamedEvent(actor, entity.id, entity.name, name))
                entity.row.name = name
                val flushed = entity.row.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setWeight(
        actor: Actor,
        id: UUID,
        weight: Int,
    ): GradewayResult<Boolean, PlayerService.SetWeightError> =
        resulted<_, PlayerService.SetWeightError>(PlayerService.SetWeightError::Unexpected) {
            val entity = findById(id) ?: fail(PlayerService.SetWeightError.EntityNotFound)
            setWeight(actor, entity, weight).bind()
        }

    override fun setWeight(
        actor: Actor,
        entity: PlayerEntity,
        weight: Int,
    ): GradewayResult<Boolean, PlayerService.SetWeightError> =
        gradeway.audited<_, PlayerService.SetWeightError>(actor, PlayerService.SetWeightError::Unexpected) { audit ->
            if (entity !is CommonPlayerEntity) {
                val throwable = Throwable("Entity is not a type of CommonPlayerEntity")
                fail(PlayerService.SetWeightError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PlayerWeightChangeEvent(actor, entity, weight),
                PlayerService.SetWeightError.Cancelled,
            )
            transaction(gradeway.database) {
                val before = entity.snapshot()
                audit.emit(PlayerWeightChangedEvent(actor, entity.id, entity.weight, weight))
                entity.row.weight = weight
                val flushed = entity.row.flush()
                audit.updated(entity, before)
                flushed
            }
        }

    override fun setWeight(
        actor: Actor,
        idOrName: String,
        weight: Int,
    ): GradewayResult<Boolean, PlayerService.SetWeightError> =
        resulted<_, PlayerService.SetWeightError>(PlayerService.SetWeightError::Unexpected) {
            val entity = findByIdOrName(idOrName) ?: fail(PlayerService.SetWeightError.EntityNotFound)
            setWeight(actor, entity, weight).bind()
        }

    override fun getEffectiveWeight(id: UUID): Int {
        return gradeway.caches.playerEffectiveWeights.get(id)
    }

    override fun getEffectiveWeight(entity: PlayerEntity): Int {
        return getEffectiveWeight(entity.id)
    }

    override fun getEffectiveWeight(idOrName: String): Int {
        val entity = findByIdOrName(idOrName) ?: return CommonCaches.DEFAULT_WEIGHT
        return getEffectiveWeight(entity)
    }

    private fun invalidateWeightFor(payload: MessagingPayload) {
        when (payload) {
            is PlayerChangedPayload -> invalidatePlayerWeight(payload.playerId)
            is PlayerRoleChangedPayload -> invalidatePlayerWeight(payload.playerId)
            is RoleChangedPayload, is GroupRoleChangedPayload, is GroupChangedPayload, is CacheFlushPayload ->
                gradeway.caches.playerEffectiveWeights.invalidateAll()

            else -> {}
        }
    }

    /**
     * Invalidates both the effective-weight cache and the underlying raw player-entity cache that
     * feeds it: [dev.gradienttim.gradeway.platform.CommonCaches.resolveEffectivePlayerWeight] reads
     * the player's own `weight` field off the cached [PlayerEntity], so leaving that entity cached
     * would let a weight change keep resolving to its stale pre-change value until the entity
     * cache's own TTL separately expires.
     */
    private fun invalidatePlayerWeight(rawPlayerId: String) {
        val playerId = runCatching { UUID.fromString(rawPlayerId) }.getOrNull() ?: return
        gradeway.caches.players.invalidate(playerId)
        gradeway.caches.playerEffectiveWeights.invalidate(playerId)
    }

    override fun findById(id: UUID): CommonPlayerEntity? {
        return transaction(gradeway.database) {
            PlayerRow.findById(id)?.toApi(gradeway)
        }
    }

    override fun findByName(name: String): CommonPlayerEntity? {
        if (!name.isNameValid(TableConstants.PLAYERS_TABLE_MAX_NAME_LENGTH)) {
            return null
        }
        return transaction(gradeway.database) {
            PlayerRow.find { PlayersTable.name eq name }.limit(1).firstOrNull()?.toApi(gradeway)
        }
    }

    override fun findByIdOrName(value: String): CommonPlayerEntity? {
        if (
            value.length <= TableConstants.PLAYERS_TABLE_MAX_NAME_LENGTH &&
            !value.isNameValid(TableConstants.PLAYERS_TABLE_MAX_NAME_LENGTH)
        ) {
            return null
        }
        return transaction(gradeway.database) {
            PlayerRow.find {
                (PlayersTable.id eqUuidStr value) or (PlayersTable.name eq value)
            }.limit(1).firstOrNull()?.toApi(gradeway)
        }
    }

    @Deprecated(
        "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("findById(id) != null"),
        level = DeprecationLevel.ERROR
    )
    override fun existsById(id: UUID): Boolean =
        findById(id) != null

    @Deprecated(
        "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("findByName(name) != null"),
        level = DeprecationLevel.ERROR
    )
    override fun existsByName(name: String): Boolean =
        findByName(name) != null

    @Deprecated(
        "This function will be removed in near future to avoid \"useless\" function calls.",
        replaceWith = ReplaceWith("existsByIdOrName(value) != null"),
        level = DeprecationLevel.ERROR
    )
    override fun existsByIdOrName(value: String): Boolean =
        findByIdOrName(value) != null

    override fun getPrimaryRole(id: UUID): RoleEntity? {
        val entity = findById(id) ?: return null
        return getPrimaryRole(entity)
    }

    override fun getPrimaryRole(entity: PlayerEntity): RoleEntity? =
        transaction(gradeway.database) { entity.primaryRole }

    override fun addRole(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
        until: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        resulted<_, PlayerService.AddRoleError>(PlayerService.AddRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.AddRoleError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.AddRoleError.TargetNotFound)
            addRole(actor, player, role, until).bind()
        }

    override fun addRole(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
        until: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        resulted<_, PlayerService.AddRoleError>(PlayerService.AddRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.AddRoleError.EntityNotFound)
            addRole(actor, player, role, until).bind()
        }

    override fun addRole(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
        until: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        resulted<_, PlayerService.AddRoleError>(PlayerService.AddRoleError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.AddRoleError.TargetNotFound)
            addRole(actor, player, role, until).bind()
        }

    override fun addRole(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
        until: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        gradeway.audited<_, PlayerService.AddRoleError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    PlayerService.AddRoleError.AlreadyExists
                } else {
                    PlayerService.AddRoleError.Unexpected(throwable)
                }
            },
        ) { audit ->
            removeExpiredRoles(actor, player)

            if (until != null && until < gradeway.now()) {
                fail(PlayerService.AddRoleError.UntilInPast)
            }
            fireCancellable(
                gradeway,
                PlayerRoleAddEvent(actor, player, role, until),
                PlayerService.AddRoleError.Cancelled,
            )

            transaction(gradeway.database) {
                PlayerRoleRow.new {
                    this.roleId = EntityID(role.id, RolesTable)
                    this.playerId = EntityID(player.id, PlayersTable)
                    this.untilAt = until
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(PlayerRoleAddedEvent(actor, player.id, role.id, until))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.CREATED)
            )
        }

    override fun addRole(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
        untilAt: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        resulted<_, PlayerService.AddRoleError>(PlayerService.AddRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.AddRoleError.EntityNotFound)
            addRole(actor, player, roleId, untilAt).bind()
        }

    override fun addRole(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
        untilAt: Instant?,
    ): GradewayResult<PlayerRoleEntity, PlayerService.AddRoleError> =
        resulted<_, PlayerService.AddRoleError>(PlayerService.AddRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.AddRoleError.EntityNotFound)
            addRole(actor, player, role, untilAt).bind()
        }

    override fun removeRole(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        resulted<_, PlayerService.RemoveRoleError>(PlayerService.RemoveRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.RemoveRoleError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.RemoveRoleError.TargetNotFound)
            removeRole(actor, player, role).bind()
        }

    override fun removeRole(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        resulted<_, PlayerService.RemoveRoleError>(PlayerService.RemoveRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.RemoveRoleError.EntityNotFound)
            removeRole(actor, player, role).bind()
        }

    override fun removeRole(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        resulted<_, PlayerService.RemoveRoleError>(PlayerService.RemoveRoleError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.RemoveRoleError.TargetNotFound)
            removeRole(actor, player, role).bind()
        }

    override fun removeRole(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        gradeway.audited<_, PlayerService.RemoveRoleError>(actor, PlayerService.RemoveRoleError::Unexpected) { audit ->
            removeExpiredRoles(actor, player)

            transaction(gradeway.database) {
                val playerRoleEntity = player.roles.loaded().find { it.roleId == role.id }
                if (playerRoleEntity == null) {
                    fail(PlayerService.RemoveRoleError.NotExists)
                }
                if (playerRoleEntity !is CommonPlayerRoleEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPlayerRoleEntity")
                    fail(PlayerService.RemoveRoleError.Unexpected(throwable))
                }
                fireCancellable(
                    gradeway,
                    PlayerRoleRemoveEvent(actor, player, role),
                    PlayerService.RemoveRoleError.Cancelled,
                )
                try {
                    audit.deleted(playerRoleEntity)
                    audit.emit(PlayerRoleRemovedEvent(actor, player.id, role.id))
                    playerRoleEntity.row.delete()
                } catch (throwable: Throwable) {
                    fail(PlayerService.RemoveRoleError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.DELETED)
            )
        }

    override fun removeRole(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        resulted<_, PlayerService.RemoveRoleError>(PlayerService.RemoveRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.RemoveRoleError.EntityNotFound)
            removeRole(actor, player, roleId).bind()
        }

    override fun removeRole(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.RemoveRoleError> =
        resulted<_, PlayerService.RemoveRoleError>(PlayerService.RemoveRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.RemoveRoleError.EntityNotFound)
            removeRole(actor, player, role).bind()
        }

    override fun setRoleUntilAt(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        resulted<_, PlayerService.SetRoleUntilAtError>(PlayerService.SetRoleUntilAtError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetRoleUntilAtError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetRoleUntilAtError.TargetNotFound)
            setRoleUntilAt(actor, player, role, untilAt).bind()
        }

    override fun setRoleUntilAt(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        resulted<_, PlayerService.SetRoleUntilAtError>(PlayerService.SetRoleUntilAtError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetRoleUntilAtError.TargetNotFound)
            setRoleUntilAt(actor, player, role, untilAt).bind()
        }

    override fun setRoleUntilAt(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        resulted<_, PlayerService.SetRoleUntilAtError>(PlayerService.SetRoleUntilAtError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetRoleUntilAtError.EntityNotFound)
            setRoleUntilAt(actor, player, role, untilAt).bind()
        }

    override fun setRoleUntilAt(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        gradeway.audited<_, PlayerService.SetRoleUntilAtError>(
            actor = actor,
            onException = PlayerService.SetRoleUntilAtError::Unexpected,
        ) { audit ->
            removeExpiredRoles(actor, player)

            if (untilAt < gradeway.now()) {
                fail(PlayerService.SetRoleUntilAtError.UntilInPast)
            }

            transaction(gradeway.database) {
                val playerRoleEntity = player.roles.loaded().find { it.roleId == role.id }
                if (playerRoleEntity == null) {
                    fail(PlayerService.SetRoleUntilAtError.RelationNotFound)
                }
                if (playerRoleEntity !is CommonPlayerRoleEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPlayerRoleEntity")
                    fail(PlayerService.SetRoleUntilAtError.Unexpected(throwable))
                }
                fireCancellable(
                    gradeway,
                    PlayerRoleExpiryChangeEvent(actor, player, role, untilAt),
                    PlayerService.SetRoleUntilAtError.Cancelled,
                )
                try {
                    val before = playerRoleEntity.snapshot()
                    val previousUntilAt = playerRoleEntity.untilAt
                    playerRoleEntity.row.untilAt = untilAt
                    audit.emit(
                        PlayerRoleExpiryChangedEvent(actor, player.id, role.id, previousUntilAt, untilAt)
                    )
                    playerRoleEntity.row.flush()
                    audit.updated(playerRoleEntity, before)
                } catch (throwable: Throwable) {
                    fail(PlayerService.SetRoleUntilAtError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.UPDATED)
            )
        }

    override fun setRoleUntilAt(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        resulted<_, PlayerService.SetRoleUntilAtError>(PlayerService.SetRoleUntilAtError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetRoleUntilAtError.EntityNotFound)
            setRoleUntilAt(actor, player, roleId, untilAt).bind()
        }

    override fun setRoleUntilAt(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
        untilAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRoleUntilAtError> =
        resulted<_, PlayerService.SetRoleUntilAtError>(PlayerService.SetRoleUntilAtError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetRoleUntilAtError.EntityNotFound)
            setRoleUntilAt(actor, player, role, untilAt).bind()
        }

    override fun setRolePausedAt(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        resulted<_, PlayerService.SetRolePausedAtError>(PlayerService.SetRolePausedAtError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetRolePausedAtError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetRolePausedAtError.TargetNotFound)
            setRolePausedAt(actor, player, role, pausedAt).bind()
        }

    override fun setRolePausedAt(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        resulted<_, PlayerService.SetRolePausedAtError>(PlayerService.SetRolePausedAtError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetRolePausedAtError.EntityNotFound)
            setRolePausedAt(actor, player, role, pausedAt).bind()
        }

    override fun setRolePausedAt(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        resulted<_, PlayerService.SetRolePausedAtError>(PlayerService.SetRolePausedAtError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetRolePausedAtError.TargetNotFound)
            setRolePausedAt(actor, player, role, pausedAt).bind()
        }

    override fun setRolePausedAt(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        gradeway.audited<_, PlayerService.SetRolePausedAtError>(
            actor = actor,
            onException = PlayerService.SetRolePausedAtError::Unexpected,
        ) { audit ->
            removeExpiredRoles(actor, player)

            if (pausedAt < gradeway.now()) {
                fail(PlayerService.SetRolePausedAtError.PauseInPast)
            }

            transaction(gradeway.database) {
                val playerRoleEntity = player.roles.loaded().find { it.roleId == role.id }
                if (playerRoleEntity == null) {
                    fail(PlayerService.SetRolePausedAtError.RelationNotFound)
                }
                if (playerRoleEntity !is CommonPlayerRoleEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPlayerRoleEntity")
                    fail(PlayerService.SetRolePausedAtError.Unexpected(throwable))
                }
                fireCancellable(
                    gradeway,
                    PlayerRolePauseEvent(actor, player, role, pausedAt),
                    PlayerService.SetRolePausedAtError.Cancelled,
                )
                try {
                    val before = playerRoleEntity.snapshot()
                    playerRoleEntity.row.pausedAt = pausedAt
                    audit.emit(PlayerRolePausedEvent(actor, player.id, role.id, pausedAt))
                    playerRoleEntity.row.flush()
                    audit.updated(playerRoleEntity, before)
                } catch (throwable: Throwable) {
                    fail(PlayerService.SetRolePausedAtError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.UPDATED)
            )
        }

    override fun setRolePausedAt(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        resulted<_, PlayerService.SetRolePausedAtError>(PlayerService.SetRolePausedAtError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetRolePausedAtError.EntityNotFound)
            setRolePausedAt(actor, player, roleId, pausedAt).bind()
        }

    override fun setRolePausedAt(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
        pausedAt: Instant,
    ): GradewayResult<Unit, PlayerService.SetRolePausedAtError> =
        resulted<_, PlayerService.SetRolePausedAtError>(PlayerService.SetRolePausedAtError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetRolePausedAtError.EntityNotFound)
            setRolePausedAt(actor, player, role, pausedAt).bind()
        }

    override fun pauseRole(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        resulted<_, PlayerService.PauseRoleError>(PlayerService.PauseRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.PauseRoleError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.PauseRoleError.TargetNotFound)
            pauseRole(actor, player, role).bind()
        }

    override fun pauseRole(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        resulted<_, PlayerService.PauseRoleError>(PlayerService.PauseRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.PauseRoleError.EntityNotFound)
            pauseRole(actor, player, role).bind()
        }

    override fun pauseRole(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        resulted<_, PlayerService.PauseRoleError>(PlayerService.PauseRoleError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.PauseRoleError.TargetNotFound)
            pauseRole(actor, player, role).bind()
        }

    override fun pauseRole(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        gradeway.audited<_, PlayerService.PauseRoleError>(actor, PlayerService.PauseRoleError::Unexpected) { audit ->
            removeExpiredRoles(actor, player)

            transaction(gradeway.database) {
                val playerRoleEntity = player.roles.loaded().find { it.roleId == role.id }
                if (playerRoleEntity == null) {
                    fail(PlayerService.PauseRoleError.RelationNotFound)
                }
                if (playerRoleEntity.pausedAt != null) {
                    fail(PlayerService.PauseRoleError.AlreadyPaused)
                }
                if (playerRoleEntity !is CommonPlayerRoleEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPlayerRoleEntity")
                    fail(PlayerService.PauseRoleError.Unexpected(throwable))
                }
                val pausedAt = gradeway.now()
                fireCancellable(
                    gradeway,
                    PlayerRolePauseEvent(actor, player, role, pausedAt),
                    PlayerService.PauseRoleError.Cancelled,
                )
                try {
                    val before = playerRoleEntity.snapshot()
                    playerRoleEntity.row.pausedAt = pausedAt
                    audit.emit(PlayerRolePausedEvent(actor, player.id, role.id, pausedAt))
                    playerRoleEntity.row.flush()
                    audit.updated(playerRoleEntity, before)
                } catch (throwable: Throwable) {
                    fail(PlayerService.PauseRoleError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.UPDATED)
            )
        }

    override fun pauseRole(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        resulted<_, PlayerService.PauseRoleError>(PlayerService.PauseRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.PauseRoleError.EntityNotFound)
            pauseRole(actor, player, roleId).bind()
        }

    override fun pauseRole(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.PauseRoleError> =
        resulted<_, PlayerService.PauseRoleError>(PlayerService.PauseRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.PauseRoleError.EntityNotFound)
            pauseRole(actor, player, role).bind()
        }

    override fun resumeRole(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        resulted<_, PlayerService.ResumeRoleError>(PlayerService.ResumeRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.ResumeRoleError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.ResumeRoleError.TargetNotFound)
            resumeRole(actor, player, role).bind()
        }

    override fun resumeRole(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        resulted<_, PlayerService.ResumeRoleError>(PlayerService.ResumeRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.ResumeRoleError.EntityNotFound)
            resumeRole(actor, player, role).bind()
        }

    override fun resumeRole(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        resulted<_, PlayerService.ResumeRoleError>(PlayerService.ResumeRoleError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.ResumeRoleError.TargetNotFound)
            resumeRole(actor, player, role).bind()
        }

    override fun resumeRole(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        gradeway.audited<_, PlayerService.ResumeRoleError>(actor, PlayerService.ResumeRoleError::Unexpected) { audit ->
            removeExpiredRoles(actor, player)

            transaction(gradeway.database) {
                val playerRoleEntity = player.roles.loaded().find { it.roleId == role.id }
                if (playerRoleEntity == null) {
                    fail(PlayerService.ResumeRoleError.RelationNotFound)
                }

                val pausedAt = playerRoleEntity.pausedAt ?: fail(PlayerService.ResumeRoleError.NotPaused)

                if (playerRoleEntity !is CommonPlayerRoleEntity) {
                    val throwable = Throwable("Entity is not a type of CommonPlayerRoleEntity")
                    fail(PlayerService.ResumeRoleError.Unexpected(throwable))
                }

                fireCancellable(
                    gradeway,
                    PlayerRoleResumeEvent(actor, player, role),
                    PlayerService.ResumeRoleError.Cancelled,
                )

                try {
                    val before = playerRoleEntity.snapshot()
                    val untilAt = playerRoleEntity.untilAt
                    if (untilAt != null) {
                        playerRoleEntity.row.untilAt = untilAt + Duration.between(pausedAt, gradeway.now())
                    }
                    playerRoleEntity.row.pausedAt = null
                    audit.emit(PlayerRoleResumedEvent(actor, player.id, role.id, playerRoleEntity.untilAt))
                    playerRoleEntity.row.flush()
                    audit.updated(playerRoleEntity, before)
                } catch (throwable: Throwable) {
                    fail(PlayerService.ResumeRoleError.Unexpected(throwable))
                }
            }
        }.onSuccess {
            gradeway.messaging.publish(
                PlayerRoleChangedPayload(player.id.toString(), role.id.toString(), MessagingAction.UPDATED)
            )
        }

    override fun resumeRole(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        resulted<_, PlayerService.ResumeRoleError>(PlayerService.ResumeRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.ResumeRoleError.EntityNotFound)
            resumeRole(actor, player, roleId).bind()
        }

    override fun resumeRole(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.ResumeRoleError> =
        resulted<_, PlayerService.ResumeRoleError>(PlayerService.ResumeRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.ResumeRoleError.EntityNotFound)
            resumeRole(actor, player, role).bind()
        }

    override fun setPrimaryRole(
        actor: Actor,
        playerId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        resulted<_, PlayerService.SetPrimaryRoleError>(PlayerService.SetPrimaryRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetPrimaryRoleError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetPrimaryRoleError.TargetNotFound)
            setPrimaryRole(actor, player, role).bind()
        }

    override fun setPrimaryRole(
        actor: Actor,
        playerId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        resulted<_, PlayerService.SetPrimaryRoleError>(PlayerService.SetPrimaryRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.SetPrimaryRoleError.EntityNotFound)
            setPrimaryRole(actor, player, role).bind()
        }

    override fun setPrimaryRole(
        actor: Actor,
        player: PlayerEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        resulted<_, PlayerService.SetPrimaryRoleError>(PlayerService.SetPrimaryRoleError::Unexpected) {
            val role = gradeway.roles.findById(roleId) ?: fail(PlayerService.SetPrimaryRoleError.TargetNotFound)
            setPrimaryRole(actor, player, role).bind()
        }

    override fun setPrimaryRole(
        actor: Actor,
        player: PlayerEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        gradeway.audited<_, PlayerService.SetPrimaryRoleError>(
            actor = actor,
            onException = PlayerService.SetPrimaryRoleError::Unexpected,
        ) { audit ->
            removeExpiredRoles(actor, player)

            if (player.primaryRoleId == role.id) {
                fail(PlayerService.SetPrimaryRoleError.AlreadyPrimary)
            }

            if (player !is CommonPlayerEntity) {
                val throwable = Throwable("Entity is not a type of CommonPlayerEntity")
                fail(PlayerService.SetPrimaryRoleError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PlayerPrimaryRoleChangeEvent(actor, player, role),
                PlayerService.SetPrimaryRoleError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = player.snapshot()
                audit.emit(
                    PlayerPrimaryRoleChangedEvent(actor, player.id, player.primaryRoleId, role.id)
                )
                player.row.primaryRoleId = EntityID(role.id, RolesTable)
                player.row.flush()
                audit.updated(player, before)
            }
        }

    override fun setPrimaryRole(
        actor: Actor,
        playerIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        resulted<_, PlayerService.SetPrimaryRoleError>(PlayerService.SetPrimaryRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetPrimaryRoleError.EntityNotFound)
            setPrimaryRole(actor, player, roleId).bind()
        }

    override fun setPrimaryRole(
        actor: Actor,
        playerIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PlayerService.SetPrimaryRoleError> =
        resulted<_, PlayerService.SetPrimaryRoleError>(PlayerService.SetPrimaryRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.SetPrimaryRoleError.EntityNotFound)
            setPrimaryRole(actor, player, role).bind()
        }

    override fun clearPrimaryRole(
        actor: Actor,
        playerId: UUID,
    ): GradewayResult<Unit, PlayerService.ClearPrimaryRoleError> =
        resulted<_, PlayerService.ClearPrimaryRoleError>(PlayerService.ClearPrimaryRoleError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.ClearPrimaryRoleError.EntityNotFound)
            clearPrimaryRole(actor, player).bind()
        }

    override fun clearPrimaryRole(
        actor: Actor,
        player: PlayerEntity,
    ): GradewayResult<Unit, PlayerService.ClearPrimaryRoleError> =
        gradeway.audited<_, PlayerService.ClearPrimaryRoleError>(
            actor = actor,
            onException = PlayerService.ClearPrimaryRoleError::Unexpected,
        ) { audit ->
            if (player.primaryRoleId == null) {
                fail(PlayerService.ClearPrimaryRoleError.NoPrimaryRole)
            }

            if (player !is CommonPlayerEntity) {
                val throwable = Throwable("Entity is not a type of CommonPlayerEntity")
                fail(PlayerService.ClearPrimaryRoleError.Unexpected(throwable))
            }
            fireCancellable(
                gradeway,
                PlayerPrimaryRoleChangeEvent(actor, player, null),
                PlayerService.ClearPrimaryRoleError.Cancelled,
            )

            transaction(gradeway.database) {
                val before = player.snapshot()
                audit.emit(PlayerPrimaryRoleChangedEvent(actor, player.id, player.primaryRoleId, null))
                player.row.primaryRoleId = null
                player.row.flush()
                audit.updated(player, before)
            }
        }

    override fun applyDefaultRole(
        actor: Actor,
        playerId: UUID,
        firstJoin: Boolean,
    ): GradewayResult<RoleEntity?, PlayerService.ApplyDefaultRoleError> =
        resulted<_, PlayerService.ApplyDefaultRoleError>(PlayerService.ApplyDefaultRoleError::Unexpected) {
            val config = gradeway.configs.gradewayEntry.config.defaultRole
            val player = findById(playerId) ?: fail(PlayerService.ApplyDefaultRoleError.EntityNotFound)

            val shouldAssign = (firstJoin && config.assignOnFirstJoin) ||
                    (config.assignWhenNoPrimaryRole && player.primaryRoleId == null)
            if (!shouldAssign) {
                return@resulted null
            }

            val role = gradeway.roles.getDefaultRole() ?: return@resulted null

            addRole(actor, player, role).onFailure { error ->
                if (error is PlayerService.AddRoleError.Cancelled) {
                    fail(PlayerService.ApplyDefaultRoleError.Cancelled)
                }
                if (error !is PlayerService.AddRoleError.AlreadyExists) {
                    fail(PlayerService.ApplyDefaultRoleError.Unexpected(defaultRoleFailure("add", role, error)))
                }
            }
            setPrimaryRole(actor, player, role).onFailure { error ->
                if (error is PlayerService.SetPrimaryRoleError.Cancelled) {
                    fail(PlayerService.ApplyDefaultRoleError.Cancelled)
                }
                if (error !is PlayerService.SetPrimaryRoleError.AlreadyPrimary) {
                    fail(PlayerService.ApplyDefaultRoleError.Unexpected(defaultRoleFailure("set primary", role, error)))
                }
            }

            role
        }

    private fun defaultRoleFailure(action: String, role: RoleEntity, error: Any): Throwable =
        (error as? PlayerService.AddRoleError.Unexpected)?.throwable
            ?: (error as? PlayerService.SetPrimaryRoleError.Unexpected)?.throwable
            ?: IllegalStateException("Failed to $action default role ${role.id}: ${error::class.simpleName}")

    override fun clearPrimaryRole(
        actor: Actor,
        playerIdOrName: String,
    ): GradewayResult<Unit, PlayerService.ClearPrimaryRoleError> =
        resulted<_, PlayerService.ClearPrimaryRoleError>(PlayerService.ClearPrimaryRoleError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.ClearPrimaryRoleError.EntityNotFound)
            clearPrimaryRole(actor, player).bind()
        }

    /**
     * Deletes the given already-expired player-role rows and returns the `(playerId, role)` pair for
     * each one removed. Single choke point for physically removing expired role assignments, which
     * emits a [PlayerRoleExpiredEvent] for each of them.
     */
    private fun deleteExpiredPlayerRoleRows(
        actor: Actor,
        audit: AuditRecorder,
        rows: List<CommonPlayerRoleEntity>
    ): List<Pair<UUID, RoleEntity>> {
        return rows.map { playerRoleEntity ->
            val playerId = playerRoleEntity.playerId
            val role = playerRoleEntity.role
            audit.deleted(playerRoleEntity)
            audit.emit(
                PlayerRoleExpiredEvent(actor, playerId, role.id, playerRoleEntity.untilAt ?: gradeway.now())
            )
            playerRoleEntity.row.delete()

            gradeway.messaging.publish(
                PlayerRoleChangedPayload(playerId.toString(), role.id.toString(), MessagingAction.DELETED)
            )

            playerId to role
        }
    }

    override fun removeExpiredRoles(
        actor: Actor,
        playerId: UUID,
    ): GradewayResult<List<RoleEntity>, PlayerService.RemoveExpiredRolesError> =
        resulted<_, PlayerService.RemoveExpiredRolesError>(PlayerService.RemoveExpiredRolesError::Unexpected) {
            val player = findById(playerId) ?: fail(PlayerService.RemoveExpiredRolesError.EntityNotFound)
            removeExpiredRoles(actor, player).bind()
        }

    override fun removeExpiredRoles(
        actor: Actor,
        player: PlayerEntity,
    ): GradewayResult<List<RoleEntity>, PlayerService.RemoveExpiredRolesError> =
        gradeway.audited<_, PlayerService.RemoveExpiredRolesError>(
            actor = actor,
            onException = PlayerService.RemoveExpiredRolesError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val expiredPlayerRoleEntities = player.roles.loaded()
                    .filter { it.pausedAt == null && it.untilAt != null && it.untilAt!! <= gradeway.now() }
                    .filterIsInstance<CommonPlayerRoleEntity>()

                try {
                    deleteExpiredPlayerRoleRows(actor, audit, expiredPlayerRoleEntities).map { it.second }
                } catch (throwable: Throwable) {
                    fail(PlayerService.RemoveExpiredRolesError.Unexpected(throwable))
                }
            }
        }

    override fun removeExpiredRoles(
        actor: Actor,
        playerIdOrName: String,
    ): GradewayResult<List<RoleEntity>, PlayerService.RemoveExpiredRolesError> =
        resulted<_, PlayerService.RemoveExpiredRolesError>(PlayerService.RemoveExpiredRolesError::Unexpected) {
            val player = findByIdOrName(playerIdOrName) ?: fail(PlayerService.RemoveExpiredRolesError.EntityNotFound)
            removeExpiredRoles(actor, player).bind()
        }

    override fun removeExpiredRoles(
        actor: Actor,
        playerIds: Collection<UUID>,
    ): GradewayResult<List<Pair<UUID, RoleEntity>>, PlayerService.RemoveExpiredRolesError> =
        gradeway.audited<_, PlayerService.RemoveExpiredRolesError>(
            actor = actor,
            onException = PlayerService.RemoveExpiredRolesError::Unexpected,
        ) { audit ->
            if (playerIds.isEmpty()) {
                return@audited emptyList()
            }

            transaction(gradeway.database) {
                val expiredPlayerRoleEntities = PlayerRoleRow.find {
                    (PlayerRolesTable.playerId inList playerIds) and
                            PlayerRolesTable.pausedAt.isNull() and
                            (PlayerRolesTable.untilAt less gradeway.now())
                }.map { it.toApi(gradeway) }

                try {
                    deleteExpiredPlayerRoleRows(actor, audit, expiredPlayerRoleEntities)
                } catch (throwable: Throwable) {
                    fail(PlayerService.RemoveExpiredRolesError.Unexpected(throwable))
                }
            }
        }

    override fun removeExpiredRoles(
        actor: Actor,
    ): GradewayResult<List<Pair<UUID, RoleEntity>>, PlayerService.RemoveExpiredRolesError> =
        gradeway.audited<_, PlayerService.RemoveExpiredRolesError>(
            actor = actor,
            onException = PlayerService.RemoveExpiredRolesError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val expiredPlayerRoleEntities = PlayerRoleRow.find {
                    PlayerRolesTable.pausedAt.isNull() and (PlayerRolesTable.untilAt less gradeway.now())
                }.map { it.toApi(gradeway) }

                try {
                    deleteExpiredPlayerRoleRows(actor, audit, expiredPlayerRoleEntities)
                } catch (throwable: Throwable) {
                    fail(PlayerService.RemoveExpiredRolesError.Unexpected(throwable))
                }
            }
        }

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ) = gradeway.attributes.addPlayerAttribute(actor, id, attribute)

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        entity: PlayerEntity,
        attribute: Attribute<TValue>,
    ) = gradeway.attributes.addPlayerAttribute(actor, entity, attribute)

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ) = gradeway.attributes.addPlayerAttribute(actor, idOrName, attribute)

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ) = gradeway.attributes.updatePlayerAttribute(actor, id, key, value)

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
        value: TValue,
    ) = gradeway.attributes.updatePlayerAttribute(actor, entity, key, value)

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ) = gradeway.attributes.updatePlayerAttribute(actor, idOrName, key, value)

    override fun removeAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ) = gradeway.attributes.removePlayerAttribute(actor, id, key)

    override fun removeAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
    ) = gradeway.attributes.removePlayerAttribute(actor, entity, key)

    override fun removeAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ) = gradeway.attributes.removePlayerAttribute(actor, idOrName, key)

    override fun clearAttributes(
        actor: Actor,
        id: UUID,
    ) = gradeway.attributes.clearPlayerAttributes(actor, id)

    override fun clearAttributes(
        actor: Actor,
        entity: PlayerEntity,
    ) = gradeway.attributes.clearPlayerAttributes(actor, entity)

    override fun clearAttributes(
        actor: Actor,
        idOrName: String,
    ) = gradeway.attributes.clearPlayerAttributes(actor, idOrName)

    override fun hasAttribute(id: UUID, key: Key) =
        gradeway.attributes.hasPlayerAttribute(id, key)

    override fun hasAttribute(entity: PlayerEntity, key: Key) =
        gradeway.attributes.hasPlayerAttribute(entity, key)

    override fun hasAttribute(idOrName: String, key: Key) =
        gradeway.attributes.hasPlayerAttribute(idOrName, key)

    override fun getAttribute(id: UUID, key: Key) =
        gradeway.attributes.getPlayerAttribute(id, key)

    override fun getAttribute(entity: PlayerEntity, key: Key) =
        gradeway.attributes.getPlayerAttribute(entity, key)

    override fun getAttribute(idOrName: String, key: Key) =
        gradeway.attributes.getPlayerAttribute(idOrName, key)

    override fun getEffectiveAttribute(id: UUID, key: Key) =
        gradeway.attributes.getEffectivePlayerAttribute(id, key)

    override fun getEffectiveAttribute(entity: PlayerEntity, key: Key) =
        gradeway.attributes.getEffectivePlayerAttribute(entity, key)

    override fun getEffectiveAttribute(idOrName: String, key: Key) =
        gradeway.attributes.getEffectivePlayerAttribute(idOrName, key)

    override fun getEffectiveAttributes(id: UUID) =
        gradeway.attributes.getEffectivePlayerAttributes(id)

    override fun getEffectiveAttributes(entity: PlayerEntity) =
        gradeway.attributes.getEffectivePlayerAttributes(entity)

    override fun getEffectiveAttributes(idOrName: String) =
        gradeway.attributes.getEffectivePlayerAttributes(idOrName)

    override fun setPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setPlayerPermission(actor, id, permission, enabled)

    override fun setPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setPlayerPermission(actor, entity, permission, enabled)

    override fun setPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ) = gradeway.permissions.setPlayerPermission(actor, idOrName, permission, enabled)

    override fun setPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setPlayerPermissions(actor, id, permissions)

    override fun setPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setPlayerPermissions(actor, entity, permissions)

    override fun setPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ) = gradeway.permissions.setPlayerPermissions(actor, idOrName, permissions)

    override fun unsetPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ) = gradeway.permissions.unsetPlayerPermission(actor, id, permission)

    override fun unsetPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
    ) = gradeway.permissions.unsetPlayerPermission(actor, entity, permission)

    override fun unsetPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ) = gradeway.permissions.unsetPlayerPermission(actor, idOrName, permission)

    override fun unsetPermissions(
        actor: Actor,
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.unsetPlayerPermissions(actor, id, permissions)

    override fun unsetPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: List<String>,
    ) = gradeway.permissions.unsetPlayerPermissions(actor, entity, permissions)

    override fun unsetPermissions(
        actor: Actor,
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.unsetPlayerPermissions(actor, idOrName, permissions)

    override fun clearPermissions(
        actor: Actor,
        id: UUID,
    ) = gradeway.permissions.clearPlayerPermissions(actor, id)

    override fun clearPermissions(
        actor: Actor,
        entity: PlayerEntity,
    ) = gradeway.permissions.clearPlayerPermissions(actor, entity)

    override fun clearPermissions(
        actor: Actor,
        idOrName: String,
    ) = gradeway.permissions.clearPlayerPermissions(actor, idOrName)

    override fun hasPermission(
        id: UUID,
        permission: String,
    ) = gradeway.permissions.hasPlayerPermission(id, permission)

    override fun hasPermission(
        entity: PlayerEntity,
        permission: String,
    ) = gradeway.permissions.hasPlayerPermission(entity, permission)

    override fun hasPermission(
        idOrName: String,
        permission: String,
    ) = gradeway.permissions.hasPlayerPermission(idOrName, permission)

    override fun hasAnyPermissions(
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAnyPermissions(id, permissions)

    override fun hasAnyPermissions(
        entity: PlayerEntity,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAnyPermissions(entity, permissions)

    override fun hasAnyPermissions(
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAnyPermissions(idOrName, permissions)

    override fun hasAllPermissions(
        id: UUID,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAllPermissions(id, permissions)

    override fun hasAllPermissions(
        entity: PlayerEntity,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAllPermissions(entity, permissions)

    override fun hasAllPermissions(
        idOrName: String,
        permissions: List<String>,
    ) = gradeway.permissions.hasPlayerAllPermissions(idOrName, permissions)

    override fun getPermissions(
        id: UUID,
    ) = gradeway.permissions.getPlayerPermissions(id)

    override fun getPermissions(
        entity: PlayerEntity,
    ) = gradeway.permissions.getPlayerPermissions(entity)

    override fun getPermissions(
        idOrName: String,
    ) = gradeway.permissions.getPlayerPermissions(idOrName)
}
