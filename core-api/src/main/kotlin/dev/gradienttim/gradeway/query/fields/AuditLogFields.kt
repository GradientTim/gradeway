/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.fields

import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.field.Fields
import java.time.Instant
import java.util.*

/**
 * The queryable fields of an [AuditLogEntity].
 */
object AuditLogFields : Fields<AuditLogEntity>() {
    /** The unique identifier of the entry. */
    @JvmField
    val id: Field.Value<AuditLogEntity, UUID> = field("id")

    /** The type of the actor that performed the action. */
    @JvmField
    val actorType: Field.Text<AuditLogEntity> = textField("actorType")

    /** The identifier of the actor, null if it has none. */
    @JvmField
    val actorIdentifier: Field.Text<AuditLogEntity> = textField("actorIdentifier")

    /** The type of the target the action was performed on. */
    @JvmField
    val targetType: Field.Text<AuditLogEntity> = textField("targetType")

    /** The identifier of the target. */
    @JvmField
    val targetId: Field.Value<AuditLogEntity, UUID> = field("targetId")

    /** The secondary identifier of the target, null if it has none. */
    @JvmField
    val targetSecondaryId: Field.Value<AuditLogEntity, UUID> = field("targetSecondaryId")

    /** The time at which the action was performed. */
    @JvmField
    val timestamp: Field.Comparable<AuditLogEntity, Instant> = comparableField("timestamp")

    /** The action that was performed. */
    @JvmField
    val action: Field.Text<AuditLogEntity> = textField("action")
}
