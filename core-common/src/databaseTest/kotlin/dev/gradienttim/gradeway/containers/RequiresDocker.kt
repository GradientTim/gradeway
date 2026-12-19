/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.containers

import org.junit.jupiter.api.extension.ConditionEvaluationResult
import org.junit.jupiter.api.extension.ExecutionCondition
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.testcontainers.DockerClientFactory

/**
 * Skips the annotated test class when no Docker daemon is reachable, or fails it instead when the
 * [REQUIRE_DOCKER_ENV] environment variable is `true`, for anyone who wants to make sure the tests really ran.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ExtendWith(DockerAvailableCondition::class)
annotation class RequiresDocker

const val REQUIRE_DOCKER_ENV = "GRADEWAY_REQUIRE_DOCKER"

class DockerAvailableCondition : ExecutionCondition {
    override fun evaluateExecutionCondition(context: ExtensionContext): ConditionEvaluationResult {
        if (dockerAvailable) return ConditionEvaluationResult.enabled("Docker is available")

        check(!System.getenv(REQUIRE_DOCKER_ENV).toBoolean()) {
            "Docker is not available, but $REQUIRE_DOCKER_ENV=true requires the database tests to run"
        }
        return ConditionEvaluationResult.disabled(
            "Docker is not available: skipping database tests. Start Docker to run the service tests against real " +
                    "Postgres, MySQL, MariaDB, SQL Server and Oracle servers.",
        )
    }

    private companion object {
        val dockerAvailable: Boolean by lazy { DockerClientFactory.instance().isDockerAvailable }
    }
}
