/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.player

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.player.*
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.entity.track.TrackEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.query.*
import kotlinx.serialization.json.JsonObject
import net.kyori.adventure.key.Key
import java.time.Instant
import java.util.*

class CommonPlayerEntity(
    gradeway: CommonGradeway<*>,
    row: PlayerRow,
) : CommonEntity<PlayerRow>(gradeway, row), PlayerEntity {
    override val target: Target get() = Target.player(id)

    override val id: UUID get() = row.id.value
    override val name: String get() = row.name
    override val weight: Int get() = row.weight
    override val primaryRoleId: UUID? get() = row.primaryRoleId?.value
    override val createdAt: Instant get() = row.createdAt
    override val updatedAt: Instant get() = row.updatedAt

    override val primaryRole: RoleEntity? get() = load { primaryRole?.toApi(gradeway) }
    override val roles: Query<PlayerRoleEntity>
        get() = gradeway.playerRoleQuery(PlayerRolesTable.playerId eqId id)
    override val attributes: Query<PlayerAttributeEntity>
        get() = gradeway.playerAttributeQuery(PlayerAttributesTable.playerId eqId id)
    override val permissions: Query<PlayerPermissionEntity>
        get() = gradeway.playerPermissionQuery(PlayerPermissionsTable.playerId eqId id)
    override val permissionTemplates: Query<PlayerPermissionTemplateEntity>
        get() = gradeway.playerPermissionTemplateQuery(PlayerPermissionTemplatesTable.playerId eqId id)

    override fun snapshot(): JsonObject = PlayerRow.serialize(row)

    override fun setName(actor: Actor, name: String) = gradeway.players.setName(actor, this, name)
    override fun setWeight(actor: Actor, weight: Int) = gradeway.players.setWeight(actor, this, weight)

    override fun <TValue : Any> addAttribute(actor: Actor, attribute: Attribute<TValue>) =
        gradeway.attributes.addPlayerAttribute(actor, this, attribute)

    override fun <TValue : Any> updateAttribute(actor: Actor, key: Key, value: TValue) =
        gradeway.attributes.updatePlayerAttribute(actor, this, key, value)

    override fun removeAttribute(actor: Actor, key: Key) = gradeway.attributes.removePlayerAttribute(actor, this, key)
    override fun clearAttributes(actor: Actor) = gradeway.attributes.clearPlayerAttributes(actor, this)

    override fun hasAttribute(key: Key) = gradeway.attributes.hasPlayerAttribute(this, key)
    override fun getAttribute(key: Key) = gradeway.attributes.getPlayerAttribute(this, key)

    override fun setPermission(actor: Actor, permission: String, enabled: Boolean) =
        gradeway.permissions.setPlayerPermission(actor, this, permission, enabled)

    override fun setPermissions(actor: Actor, permissions: Map<String, Boolean>) =
        gradeway.permissions.setPlayerPermissions(actor, this, permissions)

    override fun unsetPermission(
        actor: Actor,
        permission: String,
    ) = gradeway.permissions.unsetPlayerPermission(actor, this, permission)

    override fun unsetPermissions(actor: Actor, permissions: Collection<String>) =
        gradeway.permissions.unsetPlayerPermissions(actor, this, permissions)

    override fun clearPermissions(actor: Actor) = gradeway.permissions.clearPlayerPermissions(actor, this)

    override fun hasPermission(permission: String) = gradeway.permissions.hasPlayerPermission(this, permission)
    override fun hasAnyPermissions(permissions: Collection<String>) =
        gradeway.permissions.hasPlayerAnyPermissions(this, permissions)

    override fun hasAllPermissions(permissions: Collection<String>) =
        gradeway.permissions.hasPlayerAllPermissions(this, permissions)

    override fun linkTemplate(actor: Actor, id: UUID) = gradeway.permissions.linkTemplateToPlayer(actor, id, this)
    override fun linkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.linkTemplateToPlayer(actor, entity, this)

    override fun unlinkTemplate(actor: Actor, id: UUID) = gradeway.permissions.unlinkTemplateFromPlayer(actor, id, this)
    override fun unlinkTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.unlinkTemplateFromPlayer(actor, entity, this)

    override fun applyTemplate(actor: Actor, id: UUID) = gradeway.permissions.applyTemplateToPlayer(actor, id, this)
    override fun applyTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.applyTemplateToPlayer(actor, entity, this)

    override fun revokeTemplate(actor: Actor, id: UUID) = gradeway.permissions.revokeTemplateFromPlayer(actor, id, this)
    override fun revokeTemplate(actor: Actor, entity: PermissionTemplateEntity) =
        gradeway.permissions.revokeTemplateFromPlayer(actor, entity, this)

    override fun promote(actor: Actor, trackId: UUID) = gradeway.tracks.promotePlayer(actor, this, trackId)
    override fun promote(actor: Actor, track: TrackEntity) = gradeway.tracks.promotePlayer(actor, this, track)

    override fun demote(actor: Actor, trackId: UUID) = gradeway.tracks.demotePlayer(actor, this, trackId)
    override fun demote(actor: Actor, track: TrackEntity) = gradeway.tracks.demotePlayer(actor, this, track)

    override fun findCurrentStage(trackId: UUID) = gradeway.tracks.findPlayersCurrentStage(this, trackId)
    override fun findCurrentStage(track: TrackEntity) = gradeway.tracks.findPlayersCurrentStage(this, track)

    override fun findNextStage(trackId: UUID) = gradeway.tracks.findPlayersNextStage(this, trackId)
    override fun findNextStage(track: TrackEntity) = gradeway.tracks.findPlayersNextStage(this, track)

    override fun findPreviousStage(trackId: UUID) = gradeway.tracks.findPlayersPreviousStage(this, trackId)
    override fun findPreviousStage(track: TrackEntity) = gradeway.tracks.findPlayersPreviousStage(this, track)

    override fun isOnTrack(trackId: UUID) = gradeway.tracks.isPlayerOnTrack(this, trackId)
    override fun isOnTrack(track: TrackEntity) = gradeway.tracks.isPlayerOnTrack(this, track)
}

fun PlayerRow.toApi(gradeway: CommonGradeway<*>): CommonPlayerEntity = CommonPlayerEntity(gradeway, this)
