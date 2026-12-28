/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.audit

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A single field that differs between an audit notification's before and after snapshot, with its
 * values already converted to display text.
 *
 * @property before The previous value, or null if the field was added (e.g. on create).
 * @property after The new value, or null if the field was removed (e.g. on delete).
 */
data class AuditFieldChange(
  val field: String,
  val before: String?,
  val after: String?,
) {
  companion object {
    /**
     * Timestamp fields every snapshot carries; `updatedAt` changes on every update, so both are
     * noise.
     */
    private val IGNORED_FIELDS = setOf("createdAt", "updatedAt")

    /**
     * Lists the fields that differ between two snapshots, in snapshot order, without the
     * `createdAt`/`updatedAt` timestamps.
     *
     * @param before The state before the change. If it is null (a creation), every field of [after]
     *   is listed with a null [AuditFieldChange.before].
     * @param after The state after the change. If it is null (a deletion), every field of [before]
     *   is listed with a null [AuditFieldChange.after].
     * @return The changed fields.
     */
    @JvmStatic
    fun between(before: JsonObject?, after: JsonObject?): List<AuditFieldChange> {
      val beforeFields = before.orEmpty()
      val afterFields = after.orEmpty()

      return (beforeFields.keys + afterFields.keys)
        .filter { field -> field !in IGNORED_FIELDS }
        .mapNotNull { field ->
          val beforeValue = beforeFields[field]
          val afterValue = afterFields[field]
          if (beforeValue == afterValue) {
            null
          } else {
            AuditFieldChange(field, beforeValue?.toDisplayString(), afterValue?.toDisplayString())
          }
        }
    }

    private fun JsonElement.toDisplayString(): String =
      when (this) {
        is JsonNull -> "null"
        is JsonPrimitive -> content
        else -> toString()
      }
  }
}
