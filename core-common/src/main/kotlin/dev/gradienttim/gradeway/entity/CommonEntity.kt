/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity

import dev.gradienttim.gradeway.CommonGradeway
import org.jetbrains.exposed.v1.dao.Entity
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Base of every API entity that is backed by a database [row], keeping Exposed types out of the API.
 *
 * It only references the row and never copies its values, so changes written to the row are visible
 * immediately. Several instances can exist for the same row, which is why equality is based on its id.
 */
abstract class CommonEntity<TRow : Entity<*>>(
    protected val gradeway: CommonGradeway<*>,
    internal val row: TRow,
) {
    /**
     * Reads a single related entity of the [row] inside a transaction, reusing the current one if there is any.
     */
    protected fun <TResult> load(block: TRow.() -> TResult): TResult =
        transaction(gradeway.database) { row.block() }

    override fun equals(other: Any?): Boolean =
        this === other || (other is CommonEntity<*> && javaClass == other.javaClass && row.id == other.row.id)

    override fun hashCode(): Int = row.id.hashCode()
}
