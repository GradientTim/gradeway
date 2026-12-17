/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.attribute

import net.kyori.adventure.key.Key
import java.time.Duration
import java.time.Instant
import java.util.*

interface AttributeBuilder {
    /**
     * Creates an instance of `Attribute` for the specified key and value if a matching attribute type is registered.
     *
     * @param key The key associated with the attribute.
     * @param value The value to associate with the key.
     * @return An instance of `Attribute` if the attribute type for the value's class is found, or `null` otherwise.
     */
    fun <TValue : Any> of(key: Key, value: TValue): Attribute<TValue>?

    /**
     * Creates an instance of `Attribute` for the specified key and value, throwing an exception if no matching
     * attribute type is registered for the value's class.
     *
     * @param key The key associated with the attribute.
     * @param value The value to associate with the key.
     * @return An instance of `Attribute` with the specified key and value.
     * @throws IllegalStateException if no matching attribute type is registered for the value's class.
     */
    fun <TValue : Any> ofOrThrow(key: Key, value: TValue): Attribute<TValue>

    /**
     * Creates an instance of `Attribute` for the specified type, key, and value.
     *
     * @param type The attribute type that defines the value's class and serialization/deserialization behavior.
     * @param key The key associated with the attribute.
     * @param value The value to associate with the attribute.
     * @return An instance of `Attribute` with the specified type, key, and value.
     */
    fun <TValue : Any> create(type: AttributeType<TValue>, key: Key, value: TValue): Attribute<TValue>

    /**
     * Creates an `Attribute` instance for the specified type key, key, and value.
     * Validates that the `AttributeType` associated with the `typeKey` matches the runtime type of the provided `value`.
     *
     * @param type The type identifying the attribute type to be used.
     * @param key The key associated with the attribute.
     * @param value The value to associate with the attribute. Must match the type defined by the attribute type.
     * @return An instance of `Attribute` with the specified type key, key, and value.
     * @throws IllegalStateException if no `AttributeType` is registered for the provided `typeKey` or
     *                               if the runtime type of `value` does not match the expected type of the `AttributeType`.
     */
    fun <TValue : Any> create(
        type: String,
        key: Key,
        value: TValue
    ): Attribute<TValue>

    /**
     * Creates an `Attribute` instance for the specified type, key, and value in an unsafe manner.
     * If the attribute type is not registered or if the type casting is invalid, this method
     * will throw an exception at runtime.
     *
     * @param type The string identifier representing the attribute type.
     * @param key The key associated with the attribute.
     * @param value The value to associate with the key.
     * @return An instance of `Attribute` with the specified type, key, and value.
     * @throws IllegalStateException if the attribute type with the provided identifier is not registered.
     */
    fun <TValue : Any> createUnsafe(type: String, key: Key, value: TValue): Attribute<TValue>

    /**
     * Creates an `Attribute` instance for the specified attribute type, key, and value in an unsafe manner.
     * Performs type deserialization if the attribute type is not a string. If deserialization fails, a fallback value is used.
     *
     * @param type The attribute type defining the expected value type and serialization/deserialization behavior.
     * @param key The key associated with the attribute.
     * @param value The value to associate with the specified key and type.
     * @return An instance of `Attribute` containing the specified key and value, potentially transformed by the attribute type.
     */
    fun <TValue : Any> createUnsafe(type: AttributeType<TValue>, key: Key, value: TValue): Attribute<TValue>

    /**
     * Creates an `Attribute` instance for the given key and string value.
     *
     * @param key The key associated with the attribute.
     * @param value The string value to associate with the key.
     * @return An instance of `Attribute` with the specified key and string value.
     */
    fun ofString(key: Key, value: String): Attribute<String>

    /**
     * Creates a boolean `Attribute` instance for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The boolean value to associate with the key.
     * @return An instance of `Attribute` with the specified key and boolean value.
     */
    fun ofBoolean(key: Key, value: Boolean): Attribute<Boolean>

    /**
     * Creates an integer `Attribute` instance for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The integer value to associate with the key.
     * @return An instance of `Attribute` with the specified key and integer value.
     */
    fun ofInteger(key: Key, value: Int): Attribute<Int>

    /**
     * Creates a `Long` attribute for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The long value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and long value.
     */
    fun ofLong(key: Key, value: Long): Attribute<Long>

    /**
     * Creates a `Double` attribute for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The double value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and double value.
     */
    fun ofDouble(key: Key, value: Double): Attribute<Double>

    /**
     * Creates a `Float` attribute for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The float value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and float value.
     */
    fun ofFloat(key: Key, value: Float): Attribute<Float>

    /**
     * Creates a UUID-based `Attribute` instance for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The UUID value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and UUID value.
     */
    fun ofUuid(key: Key, value: UUID): Attribute<UUID>

    /**
     * Creates an `Attribute` instance for the specified key and `Instant` value.
     *
     * @param key The key associated with the attribute.
     * @param value The `Instant` value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and `Instant` value.
     */
    fun ofInstant(key: Key, value: Instant): Attribute<Instant>

    /**
     * Creates a `Duration` attribute for the specified key and value.
     *
     * @param key The key associated with the attribute.
     * @param value The `Duration` value to associate with the specified key.
     * @return An instance of `Attribute` with the specified key and `Duration` value.
     */
    fun ofDuration(key: Key, value: Duration): Attribute<Duration>
}
