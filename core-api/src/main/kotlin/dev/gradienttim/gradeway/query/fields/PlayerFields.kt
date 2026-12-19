/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [PlayerEntity].
 */
object PlayerFields : Fields<PlayerEntity>() {
    /** The unique identifier of the player. */
    @JvmField
    val id: Field.Value<PlayerEntity, UUID> = field("id")

    /** The name of the player. */
    @JvmField
    val name: Field.Text<PlayerEntity> = textField("name")

    /** The configured weight of the player, `-1` if it is derived from the player's roles. */
    @JvmField
    val weight: Field.Comparable<PlayerEntity, Int> = comparableField("weight")

    /** The identifier of the player's primary role, null if none is set. */
    @JvmField
    val primaryRoleId: Field.Value<PlayerEntity, UUID> = field("primaryRoleId")

    /** The time at which the player was created. */
    @JvmField
    val createdAt: Field.Comparable<PlayerEntity, Instant> = comparableField("createdAt")

    /** The time at which the player was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<PlayerEntity, Instant> = comparableField("updatedAt")
}
