/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.player.PlayerPermissionTemplateEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.util.*

/**
 * The queryable fields of a [PlayerPermissionTemplateEntity].
 */
object PlayerPermissionTemplateFields : Fields<PlayerPermissionTemplateEntity>() {
    /** The identifier of the player. */
    @JvmField
    val playerId: Field.Value<PlayerPermissionTemplateEntity, UUID> = field("playerId")

    /** The identifier of the permission template. */
    @JvmField
    val permissionTemplateId: Field.Value<PlayerPermissionTemplateEntity, UUID> = field("permissionTemplateId")
}
