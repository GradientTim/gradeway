/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.attribute

import dev.gradienttim.gradeway.attribute.types.*
import dev.gradienttim.gradeway.registries.AttributeTypeRegistry
import net.kyori.adventure.key.Key
import java.time.Duration
import java.time.Instant
import java.util.*

class Attribute<TValue : Any>(
    val type: AttributeType<TValue>,
    val key: Key,
    val value: TValue
) {
    companion object : AttributeBuilder {
        @JvmStatic
        override fun <TValue : Any> of(key: Key, value: TValue): Attribute<TValue>? {
            @Suppress("UNCHECKED_CAST")
            val type = AttributeTypeRegistry.findByKlass(value::class) as? AttributeType<TValue> ?: return null
            return create(type, key, value)
        }

        @JvmStatic
        override fun <TValue : Any> ofOrThrow(key: Key, value: TValue): Attribute<TValue> =
            of(key, value) ?: error("Attribute type for '${value::class.simpleName}' is not registered.")

        @JvmStatic
        override fun <TValue : Any> create(type: AttributeType<TValue>, key: Key, value: TValue): Attribute<TValue> =
            Attribute(type, key, value)

        @JvmStatic
        override fun <TValue : Any> create(type: String, key: Key, value: TValue): Attribute<TValue> {
            val attributeType = AttributeTypeRegistry.find(type)
                ?: error("Attribute type with key '$type' is not registered.")

            if (attributeType.klass != value::class) {
                error("Attribute type '${type::class.simpleName}' cannot be used for value '$value'.")
            }

            @Suppress("UNCHECKED_CAST")
            return create(attributeType as AttributeType<TValue>, key, value)
        }

        @JvmStatic
        override fun <TValue : Any> createUnsafe(type: String, key: Key, value: TValue): Attribute<TValue> {
            @Suppress("UNCHECKED_CAST")
            val attributeType = AttributeTypeRegistry.find(type) as? AttributeType<TValue>
                ?: error("Attribute type with key '$type' is not registered.")

            return createUnsafe(attributeType, key, value)
        }

        @JvmStatic
        override fun <TValue : Any> createUnsafe(
            type: AttributeType<TValue>,
            key: Key,
            value: TValue
        ): Attribute<TValue> {
            var tempValue = value
            if (type.unsafe) {
                tempValue = type.deserialize(value.toString()) ?: type.fallback(key)
            }

            return create(type, key, tempValue)
        }

        @JvmStatic
        override fun ofString(key: Key, value: String): Attribute<String> = create(StringAttributeType, key, value)

        @JvmStatic
        override fun ofBoolean(key: Key, value: Boolean): Attribute<Boolean> = create(BooleanAttributeType, key, value)

        @JvmStatic
        override fun ofInteger(key: Key, value: Int): Attribute<Int> = create(IntegerAttributeType, key, value)

        @JvmStatic
        override fun ofLong(key: Key, value: Long): Attribute<Long> = create(LongAttributeType, key, value)

        @JvmStatic
        override fun ofDouble(key: Key, value: Double): Attribute<Double> = create(DoubleAttributeType, key, value)

        @JvmStatic
        override fun ofFloat(key: Key, value: Float): Attribute<Float> = create(FloatAttributeType, key, value)

        @JvmStatic
        override fun ofUuid(key: Key, value: UUID): Attribute<UUID> = create(UUIDAttributeType, key, value)

        @JvmStatic
        override fun ofInstant(key: Key, value: Instant): Attribute<Instant> = create(InstantAttributeType, key, value)

        @JvmStatic
        override fun ofDuration(key: Key, value: Duration): Attribute<Duration> =
            create(DurationAttributeType, key, value)
    }
}
