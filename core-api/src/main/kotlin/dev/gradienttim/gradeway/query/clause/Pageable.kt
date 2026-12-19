/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.clause

/**
 * Something whose results can be limited to a page.
 *
 * Implementations are immutable. Every method returns a new instance, so its result must be used.
 *
 * @param TSelf the type returned by every paging method
 */
interface Pageable<TSelf : Pageable<TSelf>> {
    /**
     * Limits the maximum number of models returned by the query.
     *
     * @param limit the maximum number of models to return, must be greater than 0
     * @return a new instance with the result limit applied
     */
    fun limit(limit: Int): TSelf

    /**
     * Skips the specified number of models from the beginning of the query results.
     *
     * @param offset the number of models to skip
     * @return a new instance with the result offset applied
     */
    fun offset(offset: Long): TSelf

    /**
     * Applies pagination to this query by limiting the number of returned models and skipping
     * the specified number of models from the beginning of the results.
     *
     * @param limit the maximum number of models to return
     * @param offset the number of models to skip
     * @return a new instance with the result limit and offset applied
     */
    fun page(limit: Int, offset: Long): TSelf =
        limit(limit).offset(offset)
}
