/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.clause

import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.option.OrderDirection

/**
 * Something that can be ordered by the fields of a model.
 *
 * Multiple orders are applied in the sequence they were added. Implementations are immutable. Every method returns a
 * new instance, so its result must be used.
 *
 * @param TModel the type of model being ordered
 * @param TSelf the type returned by every order method
 */
interface Orderable<TModel, TSelf> {
    /**
     * Adds ascending ordering by the specified field.
     *
     * @param field the field to order by
     * @return a new instance with the ascending ordering applied
     */
    fun orderBy(
        field: Field<TModel, *>,
    ): TSelf = orderBy(field, direction = OrderDirection.ASCENDING)

    /**
     * Adds descending ordering by the specified field.
     *
     * @param field the field to order by
     * @return a new instance with the descending ordering applied
     */
    fun orderByDescending(
        field: Field<TModel, *>,
    ): TSelf = orderBy(field, direction = OrderDirection.DESCENDING)

    /**
     * Adds ordering by the specified field in the given direction.
     *
     * @param field the field to order by
     * @param direction the direction to order results
     * @return a new instance with the ordering applied
     */
    fun orderBy(
        field: Field<TModel, *>,
        direction: OrderDirection,
    ): TSelf
}
