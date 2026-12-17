/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.managers.ConfirmationManager.*
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.resulted
import java.util.*
import java.util.concurrent.TimeUnit

class CommonConfirmationManager(val gradeway: CommonGradeway<*>) : ConfirmationManager {
    override val jobs = mutableSetOf<Job>()

    override fun disable(): LifecycleResult = lifecycle {
        jobs.forEach { it.cancel() }
        jobs.clear()
    }

    override fun request(
        sender: UUID,
        handler: Runnable,
        onTimeout: ConfirmationManager.TimeoutHandler
    ): GradewayResult<String, RequestJobError> = resulted<_, RequestJobError>(RequestJobError::Unexpected) {
        val id = generateJobId()

        val task = gradeway.scheduler.runTaskLater(
            delay = 1L,
            unit = TimeUnit.MINUTES
        ) {
            onTimeout.onTimeout(id)
            cancel(sender, id)
        }

        if (!jobs.add(Job(id, task, handler, sender))) {
            task.cancel()
            fail(RequestJobError.FailedToRegister)
        }

        id
    }

    override fun confirm(sender: UUID, id: String): GradewayResult<Unit, ConfirmJobError> =
        resulted<_, ConfirmJobError>(ConfirmJobError::Unexpected) {
            val job = find(id) ?: fail(ConfirmJobError.NotRegistered)

            if (job.sender != sender) {
                fail(ConfirmJobError.WrongSender)
            }

            job.cancel()
            job.handler.run()
            jobs.remove(job)
        }

    override fun cancel(sender: UUID, id: String): GradewayResult<Unit, CancelJobError> =
        resulted<_, CancelJobError>(CancelJobError::Unexpected) {
            val job = find(id) ?: fail(CancelJobError.NotRegistered)

            if (job.sender != sender) {
                fail(CancelJobError.WrongSender)
            }

            job.cancel()
            jobs.remove(job)
        }

    private fun generateJobId(): String {
        var id: String
        do {
            id = (1..JOB_ID_LENGTH)
                .map { JOB_ID_ALPHABET.random() }
                .joinToString("")
        } while (find(id) != null)

        return id
    }

    companion object {
        /**
         * The characters eligible for use in a generated job identifier.
         *
         * Ambiguous characters (`0`/`O`, `1`/`I`/`l`) are excluded so that identifiers
         * remain easy to read and re-type when a user confirms or cancels a job.
         */
        private const val JOB_ID_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val JOB_ID_LENGTH = 6
    }
}
