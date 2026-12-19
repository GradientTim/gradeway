/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.player.PlayerRoleEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [PlayerRoleEntity].
 */
object PlayerRoleFields : Fields<PlayerRoleEntity>() {
    /** The identifier of the player. */
    @JvmField
    val playerId: Field.Value<PlayerRoleEntity, UUID> = field("playerId")

    /** The identifier of the role. */
    @JvmField
    val roleId: Field.Value<PlayerRoleEntity, UUID> = field("roleId")

    /** The time at which the assignment expires, null if it is permanent. */
    @JvmField
    val untilAt: Field.Comparable<PlayerRoleEntity, Instant> = comparableField("untilAt")

    /** The time at which the assignment was paused, null if it is active. */
    @JvmField
    val pausedAt: Field.Comparable<PlayerRoleEntity, Instant> = comparableField("pausedAt")

    /** The time at which the assignment was created. */
    @JvmField
    val createdAt: Field.Comparable<PlayerRoleEntity, Instant> = comparableField("createdAt")

    /** The time at which the assignment was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<PlayerRoleEntity, Instant> = comparableField("updatedAt")
}
