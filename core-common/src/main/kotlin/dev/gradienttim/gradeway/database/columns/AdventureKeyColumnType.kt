/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.columns

import dev.gradienttim.gradeway.constants.TableConstants
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ColumnType
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.VarCharColumnType

class AdventureKeyColumnType : ColumnType<Key>() {
    override fun sqlType(): String = VarCharColumnType(TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH).sqlType()

    override fun valueToDB(value: Key?): Any? {
        if (value == null) return null
        return value.asString()
    }

    /** Exposed also passes already converted values when it reads the same row again within a transaction. */
    override fun valueFromDB(value: Any): Key? = when (value) {
        is Key -> value
        is String -> Key.key(value)
        else -> null
    }
}

fun Table.adventureKey(name: String): Column<Key> = registerColumn(name, AdventureKeyColumnType())
