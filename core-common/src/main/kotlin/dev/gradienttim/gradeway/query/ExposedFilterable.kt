/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

import dev.gradienttim.gradeway.query.clause.FilterGroup
import dev.gradienttim.gradeway.query.clause.Filterable
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.option.WhereOperator
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.vendors.currentDialect

/**
 * Translates the filters of a [Filterable] to Exposed conditions.
 *
 * @param columns the queryable columns, keyed by [Field.name]
 */
abstract class ExposedFilterable<TModel, TSelf> internal constructor(
    private val columns: Map<String, Column<*>>,
) : Filterable<TModel, TSelf> {
    /** Returns a new instance with the [condition] added. */
    protected abstract fun filter(condition: Op<Boolean>): TSelf

    override fun <TValue : Any> where(
        field: Field<TModel, TValue>,
        value: TValue,
    ): TSelf {
        val column = columnOf(field)
        return filter(column eq column.toColumnValue(value))
    }

    override fun <TValue : Any> where(
        field: Field.Comparable<TModel, TValue>,
        operator: WhereOperator,
        value: TValue,
    ): TSelf {
        val column = columnOf(field)
        val parameter = column.parameter(value)

        return when (operator) {
            WhereOperator.EQUALS -> where(field, value)
            WhereOperator.NOT_EQUALS -> whereNot(field, value)
            WhereOperator.LESS_THAN -> filter(LessOp(column, parameter))
            WhereOperator.LESS_THAN_OR_EQUALS -> filter(LessEqOp(column, parameter))
            WhereOperator.GREATER_THAN -> filter(GreaterOp(column, parameter))
            WhereOperator.GREATER_THAN_OR_EQUALS -> filter(GreaterEqOp(column, parameter))
        }
    }

    override fun <TValue : Any> whereNot(
        field: Field<TModel, TValue>,
        value: TValue,
    ): TSelf {
        val column = columnOf(field)
        return filter(column neq column.toColumnValue(value))
    }

    override fun <TValue : Any> whereIn(
        field: Field<TModel, TValue>,
        values: Collection<TValue>,
    ): TSelf {
        val column = columnOf(field)
        return filter(column inList values.map { column.toColumnValue(it) })
    }

    override fun <TValue : Any> whereNotIn(
        field: Field<TModel, TValue>,
        values: Collection<TValue>,
    ): TSelf {
        val column = columnOf(field)
        return filter(column notInList values.map { column.toColumnValue(it) })
    }

    override fun whereNull(field: Field<TModel, *>): TSelf = filter(columnOf(field).isNull())

    override fun whereNotNull(field: Field<TModel, *>): TSelf = filter(columnOf(field).isNotNull())

    override fun <TValue : Any> whereBetween(
        field: Field.Comparable<TModel, TValue>,
        from: TValue,
        to: TValue,
    ): TSelf {
        val column = columnOf(field)
        return filter(Between(column, column.parameter(from), column.parameter(to)))
    }

    override fun whereEqualsIgnoreCase(field: Field.Text<TModel>, value: String): TSelf =
        filter(EqOp(LowerCase(textColumnOf(field)), LowerCase(stringParam(value))))

    override fun whereStartsWith(field: Field.Text<TModel>, prefix: String): TSelf =
        filter(LikeIgnoreCaseOp(textColumnOf(field), prefix, suffix = "%"))

    override fun whereEndsWith(field: Field.Text<TModel>, suffix: String): TSelf =
        filter(LikeIgnoreCaseOp(textColumnOf(field), suffix, prefix = "%"))

    override fun whereContains(field: Field.Text<TModel>, text: String): TSelf =
        filter(LikeIgnoreCaseOp(textColumnOf(field), text, prefix = "%", suffix = "%"))

    override fun whereAny(builder: FilterGroup.Builder<TModel>): TSelf {
        val group = builder.build(ExposedFilterGroup(columns))
        require(group is ExposedFilterGroup<TModel>) { "The builder must return the group it was given" }
        return filter(group.toCondition())
    }

    @Suppress("UNCHECKED_CAST")
    protected fun columnOf(field: Field<TModel, *>): Column<Any> =
        requireNotNull(columns[field.name]) {
            "Unknown field '${field.name}', expected one of: ${columns.keys.joinToString()}"
        } as Column<Any>

    @Suppress("UNCHECKED_CAST")
    private fun textColumnOf(field: Field.Text<TModel>): Column<String> = columnOf(field) as Column<String>

    private fun Column<Any>.parameter(value: Any): QueryParameter<Any> =
        QueryParameter(toColumnValue(value), columnType)

    /** Fields expose plain ids, while Exposed expects them wrapped in an [EntityID] for id and reference columns. */
    @Suppress("UNCHECKED_CAST")
    private fun Column<Any>.toColumnValue(value: Any): Any {
        val type = columnType as? EntityIDColumnType<*>
        if (type == null || value is EntityID<*>) return value
        return EntityID(value, type.idColumn.table as IdTable<Any>)
    }
}

private class ExposedFilterGroup<TModel>(
    private val columns: Map<String, Column<*>>,
    private val conditions: List<Op<Boolean>> = emptyList(),
) : ExposedFilterable<TModel, FilterGroup<TModel>>(columns), FilterGroup<TModel> {
    override fun filter(condition: Op<Boolean>): FilterGroup<TModel> =
        ExposedFilterGroup(columns, conditions + condition)

    fun toCondition(): Op<Boolean> = if (conditions.isEmpty()) Op.FALSE else conditions.compoundOr()
}

/**
 * Matches [column] against the literal [text] surrounded by the [prefix] and [suffix] patterns.
 *
 * Both sides are lowercased by the database because the case sensitivity of `LIKE` depends on it. The pattern is built
 * while rendering, since the characters to escape depend on the dialect, which is only known inside a transaction.
 */
private class LikeIgnoreCaseOp(
    private val column: Column<String>,
    private val text: String,
    private val prefix: String = "",
    private val suffix: String = "",
) : Op<Boolean>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) {
        val pattern = stringParam(prefix + escapedText() + suffix)
        LikeEscapeOp(LowerCase(column), LowerCase(pattern), true, ESCAPE_CHAR).toQueryBuilder(queryBuilder)
    }

    private fun escapedText(): String {
        val specialChars = currentDialect.likePatternSpecialChars.keys + ESCAPE_CHAR
        return buildString {
            text.forEach { char ->
                if (char in specialChars) append(ESCAPE_CHAR)
                append(char)
            }
        }
    }

    private companion object {
        // Not a backslash, which MySQL and MariaDB also treat as an escape character in string literals.
        const val ESCAPE_CHAR = '!'
    }
}
