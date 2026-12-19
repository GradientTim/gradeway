/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.database.models.track.TrackRow
import dev.gradienttim.gradeway.database.models.track.TrackStageRow
import dev.gradienttim.gradeway.database.models.track.TrackStagesTable
import dev.gradienttim.gradeway.database.models.track.TracksTable
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.track.*
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.track.*
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.extensions.eqUuidStr
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.extensions.isNameValid
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.TrackChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.TrackStageChangedPayload
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.trackQuery
import dev.gradienttim.gradeway.services.track.PlayerTrackService
import dev.gradienttim.gradeway.spec.TrackCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.util.*

@Suppress("LargeClass")
class CommonTrackService(
    val gradeway: CommonGradeway<*>
) : TrackService {
    override fun query(): Query<TrackEntity> = gradeway.trackQuery()

    override fun createTrack(
        actor: Actor,
        slug: String,
        builder: TrackCreateSpec.() -> Unit,
    ): GradewayResult<CommonTrackEntity, TrackService.CreateTrackError> =
        gradeway.audited<_, TrackService.CreateTrackError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    TrackService.CreateTrackError.EntityAlreadyExists
                } else {
                    TrackService.CreateTrackError.Unexpected(throwable)
                }
            },
        ) { audit ->
            val spec = TrackCreateSpec(slug).apply(builder)
            fireCancellable(gradeway, TrackCreateEvent(actor, spec), TrackService.CreateTrackError.Cancelled)
            if (!spec.slug.isNameValid(TableConstants.TRACKS_TABLE_MAX_SLUG_LENGTH)) {
                fail(TrackService.CreateTrackError.InvalidSlug)
            }
            transaction(gradeway.database) {
                TrackRow.new {
                    this.slug = spec.slug
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(TrackCreatedEvent(actor, it.id, it.slug))
                }
            }
        }.onSuccess { track ->
            gradeway.messaging.publish(TrackChangedPayload(track.id.toString(), MessagingAction.CREATED))
        }

    override fun deleteTrack(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, TrackService.DeleteTrackError> =
        resulted<_, TrackService.DeleteTrackError>(TrackService.DeleteTrackError::Unexpected) {
            val entity = findTrackById(id) ?: fail(TrackService.DeleteTrackError.EntityNotFound)
            deleteTrack(actor, entity).bind()
        }

    override fun deleteTrack(
        actor: Actor,
        track: TrackEntity,
    ): GradewayResult<Unit, TrackService.DeleteTrackError> =
        gradeway.audited<_, TrackService.DeleteTrackError>(actor, TrackService.DeleteTrackError::Unexpected) { audit ->
            if (track !is CommonTrackEntity) {
                val throwable = Throwable("Entity is not a type of CommonTrackEntity")
                fail(TrackService.DeleteTrackError.Unexpected(throwable))
            }
            fireCancellable(gradeway, TrackDeleteEvent(actor, track), TrackService.DeleteTrackError.Cancelled)
            transaction(gradeway.database) {
                audit.deleted(track)
                audit.emit(TrackDeletedEvent(actor, track.id, track.slug))
                track.row.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(TrackChangedPayload(track.id.toString(), MessagingAction.DELETED))
        }

    override fun deleteTrack(
        actor: Actor,
        idOrSlug: String,
    ): GradewayResult<Unit, TrackService.DeleteTrackError> =
        resulted<_, TrackService.DeleteTrackError>(TrackService.DeleteTrackError::Unexpected) {
            val entity = findTrackByIdOrSlug(idOrSlug) ?: fail(TrackService.DeleteTrackError.EntityNotFound)
            deleteTrack(actor, entity).bind()
        }

    override fun setSlug(
        actor: Actor,
        id: UUID,
        slug: String,
    ): GradewayResult<Unit, TrackService.SetSlugError> =
        resulted<_, TrackService.SetSlugError>(TrackService.SetSlugError::Unexpected) {
            val entity = findTrackById(id) ?: fail(TrackService.SetSlugError.EntityNotFound)
            setSlug(actor, entity, slug).bind()
        }

    override fun setSlug(
        actor: Actor,
        track: TrackEntity,
        slug: String,
    ): GradewayResult<Unit, TrackService.SetSlugError> =
        gradeway.audited<_, TrackService.SetSlugError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    TrackService.SetSlugError.SlugAlreadyExists
                } else {
                    TrackService.SetSlugError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (!slug.isNameValid(TableConstants.TRACKS_TABLE_MAX_SLUG_LENGTH)) {
                fail(TrackService.SetSlugError.InvalidSlug)
            }
            if (track.slug == slug) {
                fail(TrackService.SetSlugError.SlugAlreadySet)
            }
            if (track !is CommonTrackEntity) {
                val throwable = Throwable("Entity is not a type of CommonTrackEntity")
                fail(TrackService.SetSlugError.Unexpected(throwable))
            }
            fireCancellable(gradeway, TrackSlugChangeEvent(actor, track, slug), TrackService.SetSlugError.Cancelled)
            transaction(gradeway.database) {
                val before = track.snapshot()
                audit.emit(TrackSlugChangedEvent(actor, track.id, track.slug, slug))
                track.row.slug = slug
                track.row.flush()
                audit.updated(track, before)
            }
        }.onSuccess {
            gradeway.messaging.publish(TrackChangedPayload(track.id.toString(), MessagingAction.UPDATED))
        }

    override fun setSlug(
        actor: Actor,
        idOrSlug: String,
        slug: String,
    ): GradewayResult<Unit, TrackService.SetSlugError> =
        resulted<_, TrackService.SetSlugError>(TrackService.SetSlugError::Unexpected) {
            val entity = findTrackByIdOrSlug(idOrSlug) ?: fail(TrackService.SetSlugError.EntityNotFound)
            setSlug(actor, entity, slug).bind()
        }

    override fun addStage(
        actor: Actor,
        trackId: UUID,
        roleId: UUID,
    ): GradewayResult<TrackStageEntity, TrackService.AddStageError> =
        resulted<_, TrackService.AddStageError>(TrackService.AddStageError::Unexpected) {
            val track = findTrackById(trackId) ?: fail(TrackService.AddStageError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(TrackService.AddStageError.TargetNotFound)
            addStage(actor, track, role).bind()
        }

    override fun addStage(
        actor: Actor,
        track: TrackEntity,
        role: RoleEntity,
    ): GradewayResult<CommonTrackStageEntity, TrackService.AddStageError> =
        gradeway.audited<_, TrackService.AddStageError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    TrackService.AddStageError.AlreadyExists
                } else {
                    TrackService.AddStageError.Unexpected(throwable)
                }
            },
        ) { audit ->
            fireCancellable(gradeway, TrackStageAddEvent(actor, track, role), TrackService.AddStageError.Cancelled)
            transaction(gradeway.database) {
                val maxPosition = TrackStagesTable.position.max()
                val nextPosition = TrackStagesTable
                    .select(maxPosition)
                    .where { TrackStagesTable.trackId eqId track.id }
                    .single()[maxPosition]
                    ?.plus(1) ?: 0
                TrackStageRow.new {
                    this.trackId = EntityID(track.id, TracksTable)
                    this.roleId = EntityID(role.id, RolesTable)
                    this.position = nextPosition
                }.toApi(gradeway).also {
                    audit.created(it)
                    audit.emit(TrackStageAddedEvent(actor, track.id, it.id, role.id, nextPosition))
                }
            }
        }.onSuccess { stage ->
            gradeway.messaging.publish(
                TrackStageChangedPayload(track.id.toString(), stage.id.toString(), MessagingAction.CREATED)
            )
        }

    override fun addStage(
        actor: Actor,
        trackIdOrSlug: String,
        roleId: UUID,
    ): GradewayResult<TrackStageEntity, TrackService.AddStageError> =
        resulted<_, TrackService.AddStageError>(TrackService.AddStageError::Unexpected) {
            val track = findTrackByIdOrSlug(trackIdOrSlug) ?: fail(TrackService.AddStageError.EntityNotFound)
            val role = gradeway.roles.findById(roleId) ?: fail(TrackService.AddStageError.TargetNotFound)
            addStage(actor, track, role).bind()
        }

    override fun removeStage(
        actor: Actor,
        stageId: UUID,
    ): GradewayResult<Unit, TrackService.RemoveStageError> =
        resulted<_, TrackService.RemoveStageError>(TrackService.RemoveStageError::Unexpected) {
            val entity = findStageById(stageId) ?: fail(TrackService.RemoveStageError.EntityNotFound)
            removeStage(actor, entity).bind()
        }

    override fun removeStage(
        actor: Actor,
        stage: TrackStageEntity,
    ): GradewayResult<Unit, TrackService.RemoveStageError> =
        gradeway.audited<_, TrackService.RemoveStageError>(actor, TrackService.RemoveStageError::Unexpected) { audit ->
            if (stage !is CommonTrackStageEntity) {
                val throwable = Throwable("Entity is not a type of CommonTrackStageEntity")
                fail(TrackService.RemoveStageError.Unexpected(throwable))
            }
            fireCancellable(gradeway, TrackStageRemoveEvent(actor, stage), TrackService.RemoveStageError.Cancelled)
            transaction(gradeway.database) {
                audit.deleted(stage)
                audit.emit(TrackStageRemovedEvent(actor, stage.trackId, stage.id, stage.roleId))
                stage.row.delete()
            }
        }.onSuccess {
            gradeway.messaging.publish(
                TrackStageChangedPayload(
                    stage.trackId.toString(),
                    stage.id.toString(),
                    MessagingAction.DELETED,
                )
            )
        }

    override fun moveStage(
        actor: Actor,
        stageId: UUID,
        index: Int,
    ): GradewayResult<TrackStageEntity, TrackService.MoveStageError> =
        resulted<_, TrackService.MoveStageError>(TrackService.MoveStageError::Unexpected) {
            val entity = findStageById(stageId) ?: fail(TrackService.MoveStageError.EntityNotFound)
            moveStage(actor, entity, index).bind()
        }

    override fun moveStage(
        actor: Actor,
        stage: TrackStageEntity,
        index: Int,
    ): GradewayResult<TrackStageEntity, TrackService.MoveStageError> =
        gradeway.audited<_, TrackService.MoveStageError>(actor, TrackService.MoveStageError::Unexpected) { audit ->
            transaction(gradeway.database) {
                val stageIds = TrackStagesTable
                    .select(TrackStagesTable.id)
                    .where { TrackStagesTable.trackId eqId stage.trackId }
                    .orderBy(TrackStagesTable.position to SortOrder.ASC)
                    .map { it[TrackStagesTable.id].value }
                    .toMutableList()

                val currentIndex = stageIds.indexOf(stage.id)
                if (currentIndex == -1) {
                    fail(TrackService.MoveStageError.EntityNotFound)
                }
                if (index !in stageIds.indices) {
                    fail(TrackService.MoveStageError.InvalidPosition(stageIds.size))
                }
                if (index == currentIndex) {
                    fail(TrackService.MoveStageError.AlreadyAtPosition)
                }
                fireCancellable(
                    gradeway,
                    TrackStageMoveEvent(actor, stage, index),
                    TrackService.MoveStageError.Cancelled,
                )
                audit.emit(TrackStageMovedEvent(actor, stage.trackId, stage.id, currentIndex, index))

                stageIds.add(index, stageIds.removeAt(currentIndex))

                // Positions are rewritten through DSL updates that bypass the DAO cache, so every stage of the
                // track is snapshotted first and refreshed afterwards to record each one that actually moved.
                val stages = TrackStageRow
                    .find { TrackStagesTable.trackId eqId stage.trackId }
                    .map { it.toApi(gradeway) }
                val before = stages.associateWith { it.snapshot() }

                stageIds.forEachIndexed { position, id ->
                    TrackStagesTable.update({ TrackStagesTable.id eq id }) { it[this.position] = -(position + 1) }
                }
                stageIds.forEachIndexed { position, id ->
                    TrackStagesTable.update({ TrackStagesTable.id eq id }) { it[this.position] = position }
                }

                stages.forEach { movedStage ->
                    movedStage.row.refresh()
                    audit.updated(movedStage, before.getValue(movedStage))
                }

                TrackStageRow.findById(stage.id)?.also { it.refresh() }?.toApi(gradeway)
                    ?: fail(TrackService.MoveStageError.EntityNotFound)
            }
        }.onSuccess { moved ->
            gradeway.messaging.publish(
                TrackStageChangedPayload(
                    moved.trackId.toString(),
                    moved.id.toString(),
                    MessagingAction.UPDATED,
                )
            )
        }

    override fun findTrackById(id: UUID): CommonTrackEntity? {
        return transaction(gradeway.database) {
            TrackRow.findById(id)?.toApi(gradeway)
        }
    }

    override fun findTrackBySlug(slug: String): CommonTrackEntity? {
        if (!slug.isNameValid(TableConstants.TRACKS_TABLE_MAX_SLUG_LENGTH)) {
            return null
        }
        return transaction(gradeway.database) {
            TrackRow.find { TracksTable.slug eq slug }.limit(1).firstOrNull()?.toApi(gradeway)
        }
    }

    override fun findTrackByIdOrSlug(value: String): CommonTrackEntity? {
        if (
            value.length <= TableConstants.TRACKS_TABLE_MAX_SLUG_LENGTH &&
            !value.isNameValid(TableConstants.TRACKS_TABLE_MAX_SLUG_LENGTH)
        ) {
            return null
        }
        return transaction(gradeway.database) {
            TrackRow.find {
                (TracksTable.id eqUuidStr value) or (TracksTable.slug eq value)
            }.limit(1).firstOrNull()?.toApi(gradeway)
        }
    }

    override fun findStageById(id: UUID): CommonTrackStageEntity? {
        return transaction(gradeway.database) {
            TrackStageRow.findById(id)?.toApi(gradeway)
        }
    }

    override fun findStageByRole(trackId: UUID, roleId: UUID): CommonTrackStageEntity? {
        return transaction(gradeway.database) {
            TrackStageRow.find {
                (TrackStagesTable.trackId eqId trackId) and (TrackStagesTable.roleId eqId roleId)
            }.limit(1).firstOrNull()?.toApi(gradeway)
        }
    }

    override fun promotePlayer(
        actor: Actor,
        playerId: UUID,
        trackId: UUID,
    ): GradewayResult<Unit, PlayerTrackService.PromotePlayerError> =
        resulted<_, PlayerTrackService.PromotePlayerError>(PlayerTrackService.PromotePlayerError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PlayerTrackService.PromotePlayerError.EntityNotFound)
            val track = findTrackById(trackId) ?: fail(PlayerTrackService.PromotePlayerError.TargetNotFound)
            promotePlayer(actor, player, track).bind()
        }

    override fun promotePlayer(
        actor: Actor,
        playerId: UUID,
        track: TrackEntity,
    ): GradewayResult<Unit, PlayerTrackService.PromotePlayerError> =
        resulted<_, PlayerTrackService.PromotePlayerError>(PlayerTrackService.PromotePlayerError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PlayerTrackService.PromotePlayerError.EntityNotFound)
            promotePlayer(actor, player, track).bind()
        }

    override fun promotePlayer(
        actor: Actor,
        player: PlayerEntity,
        trackId: UUID,
    ): GradewayResult<Unit, PlayerTrackService.PromotePlayerError> =
        resulted<_, PlayerTrackService.PromotePlayerError>(PlayerTrackService.PromotePlayerError::Unexpected) {
            val track = findTrackById(trackId) ?: fail(PlayerTrackService.PromotePlayerError.TargetNotFound)
            promotePlayer(actor, player, track).bind()
        }

    override fun promotePlayer(
        actor: Actor,
        player: PlayerEntity,
        track: TrackEntity,
    ): GradewayResult<Unit, PlayerTrackService.PromotePlayerError> =
        gradeway.audited<_, PlayerTrackService.PromotePlayerError>(
            actor = actor,
            onException = { throwable ->
                if (throwable is StageChangeCancelledException) {
                    PlayerTrackService.PromotePlayerError.Cancelled
                } else {
                    PlayerTrackService.PromotePlayerError.Unexpected(throwable)
                }
            },
        ) { audit ->
            transaction(gradeway.database) {
                val currentStage = findPlayersCurrentStage(player, track)
                val targetStage = if (currentStage == null) {
                    findFirstStage(track) ?: fail(PlayerTrackService.PromotePlayerError.NoStages)
                } else {
                    findPlayersNextStage(player, track)
                        ?: fail(PlayerTrackService.PromotePlayerError.MaximumStageReached)
                }
                fireCancellable(
                    gradeway,
                    PlayerPromoteEvent(actor, player, track, currentStage?.role, targetStage.role),
                    PlayerTrackService.PromotePlayerError.Cancelled,
                )
                moveToStage(actor, player, currentStage, targetStage)
                audit.emit(
                    PlayerPromotedEvent(
                        actor,
                        player.id,
                        track.id,
                        currentStage?.roleId,
                        targetStage.roleId,
                    )
                )
            }
        }

    override fun demotePlayer(
        actor: Actor,
        playerId: UUID,
        trackId: UUID,
    ): GradewayResult<Unit, PlayerTrackService.DemotePlayerError> =
        resulted<_, PlayerTrackService.DemotePlayerError>(PlayerTrackService.DemotePlayerError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PlayerTrackService.DemotePlayerError.EntityNotFound)
            val track = findTrackById(trackId) ?: fail(PlayerTrackService.DemotePlayerError.TargetNotFound)
            demotePlayer(actor, player, track).bind()
        }

    override fun demotePlayer(
        actor: Actor,
        playerId: UUID,
        track: TrackEntity,
    ): GradewayResult<Unit, PlayerTrackService.DemotePlayerError> =
        resulted<_, PlayerTrackService.DemotePlayerError>(PlayerTrackService.DemotePlayerError::Unexpected) {
            val player = gradeway.players.findById(playerId)
                ?: fail(PlayerTrackService.DemotePlayerError.EntityNotFound)
            demotePlayer(actor, player, track).bind()
        }

    override fun demotePlayer(
        actor: Actor,
        player: PlayerEntity,
        trackId: UUID,
    ): GradewayResult<Unit, PlayerTrackService.DemotePlayerError> =
        resulted<_, PlayerTrackService.DemotePlayerError>(PlayerTrackService.DemotePlayerError::Unexpected) {
            val track = findTrackById(trackId) ?: fail(PlayerTrackService.DemotePlayerError.TargetNotFound)
            demotePlayer(actor, player, track).bind()
        }

    override fun demotePlayer(
        actor: Actor,
        player: PlayerEntity,
        track: TrackEntity,
    ): GradewayResult<Unit, PlayerTrackService.DemotePlayerError> =
        gradeway.audited<_, PlayerTrackService.DemotePlayerError>(
            actor = actor,
            onException = { throwable ->
                if (throwable is StageChangeCancelledException) {
                    PlayerTrackService.DemotePlayerError.Cancelled
                } else {
                    PlayerTrackService.DemotePlayerError.Unexpected(throwable)
                }
            },
        ) { audit ->
            transaction(gradeway.database) {
                val currentStage = findPlayersCurrentStage(player, track)
                    ?: fail(PlayerTrackService.DemotePlayerError.MinimumStageReached)
                val targetStage = findPlayersPreviousStage(player, track)
                    ?: fail(PlayerTrackService.DemotePlayerError.MinimumStageReached)
                fireCancellable(
                    gradeway,
                    PlayerDemoteEvent(actor, player, track, currentStage.role, targetStage.role),
                    PlayerTrackService.DemotePlayerError.Cancelled,
                )
                moveToStage(actor, player, currentStage, targetStage)
                audit.emit(
                    PlayerDemotedEvent(
                        actor,
                        player.id,
                        track.id,
                        currentStage.roleId,
                        targetStage.roleId,
                    )
                )
            }
        }

    override fun findPlayersCurrentStage(
        playerId: UUID,
        trackId: UUID
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        val track = findTrackById(trackId) ?: return null
        return findPlayersCurrentStage(player, track)
    }

    override fun findPlayersCurrentStage(
        playerId: UUID,
        track: TrackEntity
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        return findPlayersCurrentStage(player, track)
    }

    override fun findPlayersCurrentStage(
        player: PlayerEntity,
        trackId: UUID
    ): TrackStageEntity? {
        val track = findTrackById(trackId) ?: return null
        return findPlayersCurrentStage(player, track)
    }

    override fun findPlayersCurrentStage(
        player: PlayerEntity,
        track: TrackEntity
    ): CommonTrackStageEntity? {
        val primaryRoleId = player.primaryRoleId ?: return null
        return findStageByRole(track.id, primaryRoleId)
    }

    override fun findPlayersNextStage(
        playerId: UUID,
        trackId: UUID
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        val track = findTrackById(trackId) ?: return null
        return findPlayersNextStage(player, track)
    }

    override fun findPlayersNextStage(
        playerId: UUID,
        track: TrackEntity
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        return findPlayersNextStage(player, track)
    }

    override fun findPlayersNextStage(
        player: PlayerEntity,
        trackId: UUID
    ): TrackStageEntity? {
        val track = findTrackById(trackId) ?: return null
        return findPlayersNextStage(player, track)
    }

    override fun findPlayersNextStage(
        player: PlayerEntity,
        track: TrackEntity
    ): CommonTrackStageEntity? =
        findAdjacentStage(player, track, forward = true)

    override fun findPlayersPreviousStage(
        playerId: UUID,
        trackId: UUID
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        val track = findTrackById(trackId) ?: return null
        return findPlayersPreviousStage(player, track)
    }

    override fun findPlayersPreviousStage(
        playerId: UUID,
        track: TrackEntity
    ): TrackStageEntity? {
        val player = gradeway.players.findById(playerId) ?: return null
        return findPlayersPreviousStage(player, track)
    }

    override fun findPlayersPreviousStage(
        player: PlayerEntity,
        trackId: UUID
    ): TrackStageEntity? {
        val track = findTrackById(trackId) ?: return null
        return findPlayersPreviousStage(player, track)
    }

    override fun findPlayersPreviousStage(
        player: PlayerEntity,
        track: TrackEntity
    ): CommonTrackStageEntity? =
        findAdjacentStage(player, track, forward = false)

    override fun queryPlayerTracks(playerId: UUID): Query<TrackEntity> = gradeway.trackQuery(
        TracksTable.id inSubQuery TrackStagesTable
            .select(TrackStagesTable.trackId)
            .where {
                TrackStagesTable.roleId inSubQuery PlayersTable
                    .select(PlayersTable.primaryRoleId)
                    .where { PlayersTable.id eqId playerId }
            }
    )

    override fun queryPlayerTracks(player: PlayerEntity): Query<TrackEntity> = queryPlayerTracks(player.id)

    private fun findFirstStage(track: TrackEntity): CommonTrackStageEntity? {
        return transaction(gradeway.database) {
            TrackStageRow.find { TrackStagesTable.trackId eqId track.id }
                .orderBy(TrackStagesTable.position to SortOrder.ASC)
                .limit(1)
                .firstOrNull()?.toApi(gradeway)
        }
    }

    private fun findAdjacentStage(
        player: PlayerEntity,
        track: TrackEntity,
        forward: Boolean
    ): CommonTrackStageEntity? {
        val currentStage = findPlayersCurrentStage(player, track) ?: return null
        val condition: Op<Boolean> = if (forward) {
            TrackStagesTable.position greater currentStage.position
        } else {
            TrackStagesTable.position less currentStage.position
        }
        val sortOrder = if (forward) SortOrder.ASC else SortOrder.DESC
        return transaction(gradeway.database) {
            TrackStageRow.find { (TrackStagesTable.trackId eqId track.id) and condition }
                .orderBy(TrackStagesTable.position to sortOrder)
                .limit(1)
                .firstOrNull()?.toApi(gradeway)
        }
    }

    private fun moveToStage(
        actor: Actor,
        player: PlayerEntity,
        currentStage: TrackStageEntity?,
        targetStage: TrackStageEntity,
    ) {
        val targetRole = targetStage.role
        gradeway.players.addRole(actor, player, targetRole).throwUnless(
            message = "Failed to add role ${targetRole.id}",
            isTolerated = { it is PlayerService.AddRoleError.AlreadyExists },
            cause = { (it as? PlayerService.AddRoleError.Unexpected)?.throwable }
        )
        gradeway.players.setPrimaryRole(actor, player, targetRole).throwUnless(
            message = "Failed to set primary role ${targetRole.id}",
            isTolerated = { it is PlayerService.SetPrimaryRoleError.AlreadyPrimary },
            cause = { (it as? PlayerService.SetPrimaryRoleError.Unexpected)?.throwable }
        )
        if (currentStage == null) {
            return
        }
        val currentRole = currentStage.role
        gradeway.players.removeRole(actor, player, currentRole).throwUnless(
            message = "Failed to remove role ${currentRole.id}",
            isTolerated = { it is PlayerService.RemoveRoleError.NotExists },
            cause = { (it as? PlayerService.RemoveRoleError.Unexpected)?.throwable }
        )
    }

    private inline fun <E : Any> GradewayResult<*, E>.throwUnless(
        message: String,
        isTolerated: (E) -> Boolean,
        cause: (E) -> Throwable?
    ) {
        onFailure { failure ->
            if (failure is EventCancelledError) {
                throw StageChangeCancelledException()
            }
            if (!isTolerated(failure)) {
                throw cause(failure) ?: IllegalStateException("$message: ${failure::class.simpleName}")
            }
        }
    }
}

/**
 * Thrown when a role change made while moving a player along a track was canceled by a listener.
 */
private class StageChangeCancelledException : RuntimeException("A role change of the stage move was cancelled")
