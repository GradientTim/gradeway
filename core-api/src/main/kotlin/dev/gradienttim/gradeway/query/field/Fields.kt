/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.field

/**
 * Base registry for queryable fields that belong to a model type.
 *
 * Subclasses can declare strongly typed field descriptors through the protected
 * factory functions. Each created descriptor is automatically added to the
 * registry maintained by this instance, allowing all declared fields for the
 * model to be inspected as a collection.
 *
 * @param TModel the model type whose fields are described by this registry
 */
abstract class Fields<TModel> {
    /**
     * Registered queryable field descriptors for the model type.
     *
     * Contains the fields created by this registry's factory functions, preserving
     * the declared descriptors as a collection for inspection by query-building code.
     */
    val fields: List<Field<TModel, *>>
        field = mutableListOf()

    /**
     * Creates a general queryable field descriptor for the specified model attribute and registers it in this registry.
     *
     * @param TValue the non-null value type represented by the field
     * @param name the model attribute name represented by the field
     * @return the created field descriptor
     */
    protected fun <TValue : Any> field(name: String): Field.Value<TModel, TValue> =
        Field.Value<TModel, TValue>(name).also { fields.add(it) }

    /**
     * Creates a comparable queryable field descriptor for the specified model attribute and registers it in this registry.
     *
     * @param TValue the non-null value type represented by the field
     * @param name the model attribute name represented by the field
     * @return the created comparable field descriptor
     */
    protected fun <TValue : Any> comparableField(name: String): Field.Comparable<TModel, TValue> =
        Field.Comparable<TModel, TValue>(name).also { fields.add(it) }

    /**
     * Creates a text field descriptor for the specified model attribute and registers it in this registry.
     *
     * @param name the model attribute name represented by the field
     * @return the created text field descriptor
     */
    protected fun textField(name: String): Field.Text<TModel> =
        Field.Text<TModel>(name).also { fields.add(it) }
}
