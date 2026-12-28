/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.internal

import org.jetbrains.exposed.v1.core.Key
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/** Runs [action] once this transaction is committed, or never if it is rolled back. */
internal fun JdbcTransaction.afterCommit(action: () -> Unit) {
  getOrCreate(AfterCommitActions.KEY) { AfterCommitActions().also { registerInterceptor(it) } }
    .add(action)
}

private class AfterCommitActions : StatementInterceptor {
  private val actions = ArrayDeque<() -> Unit>()

  fun add(action: () -> Unit) {
    actions += action
  }

  override fun keepUserDataInTransactionStoreOnCommit(
    userData: Map<Key<*>, Any?>,
  ): Map<Key<*>, Any?> = userData.filterKeys { it == KEY }

  override fun afterCommit(transaction: Transaction) {
    if (actions.isEmpty()) return
    val pending = actions.toList()
    actions.clear()
    pending.forEach { it() }

    // The transaction is still the current one, so whatever the actions wrote is part of it. This
    // also runs the actions they added.
    (transaction as JdbcTransaction).commit()
  }

  override fun afterRollback(transaction: Transaction) {
    actions.clear()
  }

  companion object {
    val KEY = Key<AfterCommitActions>()
  }
}
