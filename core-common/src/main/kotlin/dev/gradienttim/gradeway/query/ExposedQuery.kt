/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.option.OrderDirection
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import org.jetbrains.exposed.v1.jdbc.Query as JdbcQuery

/**
 * A [Query] that runs against a single Exposed [table].
 *
 * Instances are immutable: every builder method returns a new query, so a query can be reused as a base for others.
 * Multiple filters are combined with `AND`. Terminal operations run in their own transaction on a virtual thread,
 * unless the calling thread already is in one. They join it then, because waiting for a second connection could block
 * forever (SQLite only has one).
 *
 * @param columns the queryable columns, keyed by [Field.name]
 * @param defaultOrders the order used as long as no other one is requested
 * @param toModel maps a row containing all columns of [table] to a model, called inside the transaction
 */
class ExposedQuery<TModel> private constructor(
    private val gradeway: CommonGradeway<*>,
    private val table: Table,
    private val columns: Map<String, Column<*>>,
    private val defaultOrders: List<Pair<Column<*>, SortOrder>>,
    private val toModel: (ResultRow) -> TModel,
    private val state: State,
) : ExposedFilterable<TModel, Query<TModel>>(columns), Query<TModel> {
    constructor(
        gradeway: CommonGradeway<*>,
        table: Table,
        columns: Map<String, Column<*>>,
        condition: Op<Boolean>? = null,
        defaultOrders: List<Pair<Column<*>, SortOrder>> = emptyList(),
        toModel: (ResultRow) -> TModel,
    ) : this(gradeway, table, columns, defaultOrders, toModel, State(filters = listOfNotNull(condition)))

    override fun orderBy(
        field: Field<TModel, *>,
        direction: OrderDirection,
    ): Query<TModel> {
        val order = when (direction) {
            OrderDirection.ASCENDING -> SortOrder.ASC
            OrderDirection.DESCENDING -> SortOrder.DESC
        }
        return copy(state.copy(orders = state.orders + (columnOf(field) to order)))
    }

    override fun limit(limit: Int): Query<TModel> {
        require(limit > 0) { "Limit must be greater than 0, got: $limit" }
        return copy(state.copy(limit = limit))
    }

    override fun offset(offset: Long): Query<TModel> {
        require(offset >= 0) { "Offset must be greater than or equal to 0, got: $offset" }
        return copy(state.copy(offset = offset))
    }

    override fun first(): CompletableFuture<TModel?> = execute {
        select(limit = 1, offset = state.offset).firstOrNull()?.let(toModel)
    }

    override fun last(): CompletableFuture<TModel?> = execute {
        val remaining = countFiltered() - state.offset
        val size = pageSize(remaining)

        if (size == 0L) {
            null
        } else {
            select(limit = 1, offset = remaining - size, reversed = true).firstOrNull()?.let(toModel)
        }
    }

    override fun items(): CompletableFuture<Collection<TModel>> = execute { selectItems() }

    override fun count(): CompletableFuture<Long> = execute {
        pageSize(remaining = countFiltered() - state.offset)
    }

    override fun exists(): CompletableFuture<Boolean> = execute {
        select(limit = 1, offset = state.offset).any()
    }

    /** Loads the items on the calling thread, joining its current transaction if there is any. */
    internal fun loadItems(): List<TModel> = transaction(gradeway.database) { selectItems() }

    private fun selectItems(): List<TModel> = select(limit = state.limit, offset = state.offset).map(toModel)

    private fun <TResult> execute(block: () -> TResult): CompletableFuture<TResult> {
        if (TransactionManager.currentOrNull()?.db != gradeway.database) {
            return CompletableFuture.supplyAsync({ transaction(gradeway.database) { block() } }, EXECUTOR)
        }
        return try {
            CompletableFuture.completedFuture(transaction(gradeway.database) { block() })
        } catch (throwable: Throwable) {
            CompletableFuture.failedFuture(throwable)
        }
    }

    private fun filtered(): JdbcQuery {
        val query = table.selectAll()
        if (state.filters.isNotEmpty()) {
            query.where { state.filters.compoundAnd() }
        }
        return query
    }

    private fun countFiltered(): Long = filtered().count()

    private fun pageSize(remaining: Long): Long =
        remaining.coerceIn(0, state.limit?.toLong() ?: Long.MAX_VALUE)

    private fun select(limit: Int?, offset: Long, reversed: Boolean = false): JdbcQuery {
        val query = filtered()
        effectiveOrders().forEach { [column, order] ->
            query.orderBy(column, if (reversed) order.reversed() else order)
        }

        if (offset > 0) {
            // MySQL and SQLite don't support OFFSET without LIMIT.
            query.limit(limit ?: Int.MAX_VALUE).offset(offset)
        } else if (limit != null) {
            query.limit(limit)
        }
        return query
    }

    /**
     * The requested orders followed by the primary key, which keeps paging stable when the ordered values are equal.
     * Every column appears only once because SQL Server rejects duplicates in `ORDER BY`.
     */
    private fun effectiveOrders(): List<Pair<Column<*>, SortOrder>> {
        val keyOrders = table.primaryKey?.columns.orEmpty().map { it to SortOrder.ASC }
        return (state.orders.ifEmpty { defaultOrders } + keyOrders).distinctBy { [column] -> column }
    }

    private fun SortOrder.reversed(): SortOrder = if (this == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC

    override fun filter(condition: Op<Boolean>): Query<TModel> = copy(state.copy(filters = state.filters + condition))

    private fun copy(state: State): Query<TModel> =
        ExposedQuery(gradeway, table, columns, defaultOrders, toModel, state)

    private data class State(
        val filters: List<Op<Boolean>> = emptyList(),
        val orders: List<Pair<Column<*>, SortOrder>> = emptyList(),
        val limit: Int? = null,
        val offset: Long = 0,
    )

    private companion object {
        val EXECUTOR = Executor { task -> Thread.ofVirtual().name("gradeway-query").start(task) }
    }
}

/**
 * Loads all items on the calling thread, see [ExposedQuery.loadItems].
 */
internal fun <TModel> Query<TModel>.loaded(): Collection<TModel> =
    if (this is ExposedQuery<TModel>) loadItems() else items().join()
