/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.throwables.database

class ColumnValuesTooLongThrowable(
    val table: String,
    val column: String,
    val maxLength: Int,
    val count: Long,
    message: String = "$count row(s) in '$table' have a '$column' longer than $maxLength characters, which the " +
            "current schema no longer allows. Shorten or delete them, then start Gradeway again."
) : Throwable(message)
