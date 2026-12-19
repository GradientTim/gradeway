/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.field

/**
 * Describes a queryable field of a model with a strongly typed value.
 *
 * A field identifies a model attribute by its [name] and carries type information
 * used by query operations to ensure that comparisons and filter values match the
 * field value type.
 *
 * Implementations distinguish the kinds of operations supported by the field:
 * [Value] represents a general field value, [Comparable] represents a field
 * intended for comparison-based operations, and [Text] represents a field that can be searched by text.
 *
 * @param TModel the model type that owns this field
 * @param TValue the non-null value type represented by this field
 */
sealed interface Field<TModel, TValue : Any> {
    /**
     * The model attribute name represented by this field.
     */
    val name: String

    data class Value<TModel, TValue : Any>(
        override val name: String,
    ) : Field<TModel, TValue>

    data class Comparable<TModel, TValue : Any>(
        override val name: String,
    ) : Field<TModel, TValue>

    data class Text<TModel>(
        override val name: String,
    ) : Field<TModel, String>
}
