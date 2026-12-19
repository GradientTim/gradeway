/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.clause

import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.option.WhereOperator

/**
 * Something filters can be added to: a [Query], which combines them with `AND`, or a [FilterGroup], which combines
 * them with `OR`.
 *
 * Implementations are immutable. Every method returns a new instance, so its result must be used.
 *
 * As usual in SQL, a null field value only matches [whereNull]. All other filters, including [whereNot] and
 * [whereNotIn], leave such models out.
 *
 * @param TModel the type of model being filtered
 * @param TSelf the type returned by every filter method
 */
interface Filterable<TModel, TSelf> {
    /**
     * Adds an equality filter for the specified field and value.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param value the value that the field must equal
     * @return a new instance with the equality filter applied
     */
    fun <TValue : Any> where(
        field: Field<TModel, TValue>,
        value: TValue,
    ): TSelf

    /**
     * Adds a filter that compares the specified field to a value using the given operator.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param operator the comparison operator to apply
     * @param value the value to compare against
     * @return a new instance with the comparison filter applied
     */
    fun <TValue : Any> where(
        field: Field.Comparable<TModel, TValue>,
        operator: WhereOperator,
        value: TValue,
    ): TSelf

    /**
     * Adds an inequality filter for the specified field and value.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param value the value that the field must not equal
     * @return a new instance with the inequality filter applied
     */
    fun <TValue : Any> whereNot(
        field: Field<TModel, TValue>,
        value: TValue,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value is contained in the given values.
     *
     * @param TValue the non-null type of the field value being matched
     * @param field the field to compare
     * @param values the values that the field may equal
     * @return a new instance with the inclusion filter applied
     */
    fun <TValue : Any> whereIn(
        field: Field<TModel, TValue>,
        values: Collection<TValue>,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value is not contained in the given values.
     *
     * @param TValue the non-null type of the field value being matched
     * @param field the field to compare
     * @param values the values that the field must not equal
     * @return a new instance with the exclusion filter applied
     */
    fun <TValue : Any> whereNotIn(
        field: Field<TModel, TValue>,
        values: Collection<TValue>,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value is null.
     *
     * @param field the field to check for a null value
     * @return a new instance with the null-value filter applied
     */
    fun whereNull(
        field: Field<TModel, *>,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value is not null.
     *
     * @param field the field to check for a non-null value
     * @return a new instance with the non-null-value filter applied
     */
    fun whereNotNull(
        field: Field<TModel, *>,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value is greater than the given value.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param value the exclusive lower bound
     * @return a new instance with the comparison filter applied
     */
    fun <TValue : Any> whereGreaterThan(
        field: Field.Comparable<TModel, TValue>,
        value: TValue,
    ): TSelf = where(field, WhereOperator.GREATER_THAN, value)

    /**
     * Adds a filter that matches models whose specified field value is less than the given value.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param value the exclusive upper bound
     * @return a new instance with the comparison filter applied
     */
    fun <TValue : Any> whereLessThan(
        field: Field.Comparable<TModel, TValue>,
        value: TValue,
    ): TSelf = where(field, WhereOperator.LESS_THAN, value)

    /**
     * Adds a filter that matches models whose specified field value lies between the given bounds.
     *
     * @param TValue the non-null type of the field value being compared
     * @param field the field to compare
     * @param from the inclusive lower bound
     * @param to the inclusive upper bound
     * @return a new instance with the range filter applied
     */
    fun <TValue : Any> whereBetween(
        field: Field.Comparable<TModel, TValue>,
        from: TValue,
        to: TValue,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value equals the given text, ignoring case.
     *
     * The database does the case conversion. SQLite only converts ASCII letters.
     *
     * @param field the field to compare
     * @param value the text that the field must equal
     * @return a new instance with the equality filter applied
     */
    fun whereEqualsIgnoreCase(
        field: Field.Text<TModel>,
        value: String,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value starts with the given text, ignoring case like
     * [whereEqualsIgnoreCase]. Wildcard characters in the text are matched literally.
     *
     * @param field the field to compare
     * @param prefix the text that the field must start with
     * @return a new instance with the prefix filter applied
     */
    fun whereStartsWith(
        field: Field.Text<TModel>,
        prefix: String,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value ends with the given text, ignoring case like
     * [whereEqualsIgnoreCase]. Wildcard characters in the text are matched literally.
     *
     * @param field the field to compare
     * @param suffix the text that the field must end with
     * @return a new instance with the suffix filter applied
     */
    fun whereEndsWith(
        field: Field.Text<TModel>,
        suffix: String,
    ): TSelf

    /**
     * Adds a filter that matches models whose specified field value contains the given text, ignoring case like
     * [whereEqualsIgnoreCase]. Wildcard characters in the text are matched literally.
     *
     * @param field the field to compare
     * @param text the text that the field must contain
     * @return a new instance with the containment filter applied
     */
    fun whereContains(
        field: Field.Text<TModel>,
        text: String,
    ): TSelf

    /**
     * Adds a filter that matches models for which at least one filter of a group matches.
     *
     * ```kotlin
     * player.roles.whereAny { group ->
     *     group.whereNull(PlayerRoleFields.untilAt)
     *         .whereGreaterThan(PlayerRoleFields.untilAt, Instant.now())
     * }
     * ```
     *
     * A group without any filters matches nothing.
     *
     * @param builder adds the filters to an empty group and returns the result
     * @return a new instance with the group applied as a single filter
     */
    fun whereAny(builder: FilterGroup.Builder<TModel>): TSelf
}
