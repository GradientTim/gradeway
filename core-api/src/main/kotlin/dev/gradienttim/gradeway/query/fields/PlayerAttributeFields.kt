/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import net.kyori.adventure.key.Key
import java.time.Instant
import java.util.*

/**
 * The queryable fields of a [PlayerAttributeEntity].
 */
object PlayerAttributeFields : Fields<PlayerAttributeEntity>() {
    /** The unique identifier of the attribute. */
    @JvmField
    val id: Field.Value<PlayerAttributeEntity, UUID> = field("id")

    /** The identifier of the player. */
    @JvmField
    val playerId: Field.Value<PlayerAttributeEntity, UUID> = field("playerId")

    /** The key of the attribute. */
    @JvmField
    val key: Field.Value<PlayerAttributeEntity, Key> = field("key")

    /** The time at which the attribute was created. */
    @JvmField
    val createdAt: Field.Comparable<PlayerAttributeEntity, Instant> = comparableField("createdAt")

    /** The time at which the attribute was last updated. */
    @JvmField
    val updatedAt: Field.Comparable<PlayerAttributeEntity, Instant> = comparableField("updatedAt")
}
