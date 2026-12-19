/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

import dev.gradienttim.gradeway.query.clause.Filterable
import dev.gradienttim.gradeway.query.clause.Orderable
import dev.gradienttim.gradeway.query.clause.Pageable
import java.util.concurrent.CompletableFuture

/**
 * Represents a fluent, asynchronous query for retrieving and inspecting models of type [TModel].
 *
 * A query is built by applying filtering, ordering, pagination, and terminal operations.
 * Queries are immutable: builder methods return a new [Query], so their result must be used. Multiple filters are
 * combined with `AND`, use [whereAny] for `OR`.
 *
 * Terminal operations return [CompletableFuture] instances and may execute the accumulated
 * query against the underlying data source when invoked.
 *
 * @param TModel the type of model returned by this query
 */
interface Query<TModel> :
    Filterable<TModel, Query<TModel>>,
    Orderable<TModel, Query<TModel>>,
    Pageable<Query<TModel>> {
    /**
     * Retrieves the first model matching this query.
     *
     * @return a future completed with the first matching model, or null if no model matches
     */
    fun first(): CompletableFuture<TModel?>

    /**
     * Retrieves the last model matching this query.
     *
     * @return a future completed with the last matching model, or null if no model matches
     */
    fun last(): CompletableFuture<TModel?>

    /**
     * Retrieves all models matching this query.
     *
     * @return a future completed with the collection of matching models
     */
    fun items(): CompletableFuture<Collection<TModel>>

    /**
     * Counts the models matching this query, respecting its limit and offset.
     *
     * @return a future completed with the number of matching models
     */
    fun count(): CompletableFuture<Long>

    /**
     * Determines whether any model matches this query.
     *
     * @return a future completed with true if at least one matching model exists, or false otherwise
     */
    fun exists(): CompletableFuture<Boolean>
}
