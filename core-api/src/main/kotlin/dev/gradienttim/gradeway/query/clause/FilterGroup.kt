/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.query.clause

/**
 * A group of filters of which at least one has to match, see [Filterable.whereAny].
 *
 * @param TModel the type of model being filtered
 */
interface FilterGroup<TModel> : Filterable<TModel, FilterGroup<TModel>> {
    /**
     * Adds the filters of a group.
     *
     * @param TModel the type of model being filtered
     */
    fun interface Builder<TModel> {
        /**
         * Adds filters to the given group.
         *
         * @param group the empty group to start from
         * @return the group containing all added filters
         */
        fun build(group: FilterGroup<TModel>): FilterGroup<TModel>
    }
}
