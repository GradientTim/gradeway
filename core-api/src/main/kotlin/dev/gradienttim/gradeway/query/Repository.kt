/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query

/**
 * A repository acts as an entry point for creating instances that can
 * retrieve and inspect models from the underlying data source.
 *
 * @param TModel the type of model managed by this repository
 */
interface Repository<TModel> {
    /**
     * Creates a query for retrieving and inspecting models managed by this repository.
     *
     * @return a query for models of type [TModel]
     */
    fun query(): Query<TModel>
}
