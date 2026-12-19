/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.track

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.role.RoleRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import java.util.*

object TrackStagesTable : UUIDTable(name = TableConstants.TRACK_STAGES_TABLE_NAME) {
    val trackId = reference(
        name = "track_id",
        refColumn = TracksTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val roleId = reference(
        name = "role_id",
        refColumn = RolesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val position = integer("position").default(0)

    init {
        uniqueIndex(trackId, position)
        uniqueIndex(trackId, roleId)
    }
}

class TrackStageRow(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<TrackStageRow>(TrackStagesTable),
        JsonSerializable<TrackStageRow> {
        override fun serialize(data: TrackStageRow): JsonObject = buildJsonObject {
            put("id", data.id.value.toString())
            put("trackId", data.trackId.value.toString())
            put("roleId", data.roleId.value.toString())
            put("position", data.position)
        }

        override fun deserialize(json: JsonObject): TrackStageRow {
            val id = UUID.fromString(json.getValue("id").jsonPrimitive.content)

            return new(id) {
                trackId = EntityID(
                    id = UUID.fromString(json.getValue("trackId").jsonPrimitive.content),
                    table = TracksTable
                )

                roleId = EntityID(
                    id = UUID.fromString(json.getValue("roleId").jsonPrimitive.content),
                    table = RolesTable
                )

                position = json.getValue("position").jsonPrimitive.int
            }
        }
    }

    var trackId by TrackStagesTable.trackId
    var roleId by TrackStagesTable.roleId

    var position by TrackStagesTable.position

    val track by TrackRow referencedOn TrackStagesTable.trackId
    val role by RoleRow referencedOn TrackStagesTable.roleId
}
