/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.ProjectMeta
import dev.gradienttim.gradeway.platform.Scheduler
import dev.gradienttim.gradeway.update.GitHubReleaseSource
import dev.gradienttim.gradeway.update.ReleaseSource
import dev.gradienttim.gradeway.update.UpdateMessages
import dev.gradienttim.gradeway.utilities.SemVer
import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.onSuccess
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class CommonUpdateManager(
    private val gradeway: CommonGradeway<*>,
    override val currentVersion: SemVer = SemVer.parse(ProjectMeta.VERSION),
    private val releaseSource: ReleaseSource = GitHubReleaseSource(
        repository = REPOSITORY,
        userAgent = "Gradeway/${ProjectMeta.VERSION}",
    ),
) : UpdateManager {
    @Volatile
    override var latestRelease: UpdateManager.Release? = null
        private set

    @Volatile
    private var announcedVersion: SemVer? = null
    private var task: Scheduler.Task? = null

    override fun enable(): LifecycleResult = lifecycle {
        val config = gradeway.configs.gradewayEntry.config.updateChecker
        if (!config.enabled) {
            return@lifecycle
        }

        task = gradeway.scheduler.runTaskTimer(
            interval = config.intervalHours.coerceAtLeast(1),
            intervalUnit = TimeUnit.HOURS,
        ) {
            check()
        }
    }

    override fun disable(): LifecycleResult = lifecycle {
        task?.cancel()
        task = null
    }

    override fun reload(): LifecycleResult = lifecycle {
        disable().bind()
        enable().bind()
    }

    override fun check(): CompletableFuture<GradewayResult<UpdateManager.Release, Throwable>> =
        releaseSource.fetchLatest().thenApply { result ->
            result
                .onSuccess { release ->
                    latestRelease = release
                    announceIfNewer(release)
                }
                .onFailure { throwable ->
                    gradeway.logger.warn("Failed to check for Gradeway updates: ${throwable.localizedMessage}")
                }
        }

    private fun announceIfNewer(release: UpdateManager.Release) {
        if (release.version <= currentVersion || release.version == announcedVersion) {
            return
        }
        announcedVersion = release.version
        gradeway.logger.info("A new Gradeway version is available: $currentVersion -> ${release.version}")
        UpdateMessages.DOWNLOAD_PAGES.forEach { (name, url) -> gradeway.logger.info("  $name: $url") }
    }

    companion object {
        const val REPOSITORY = "GradientTim/gradeway"
    }
}
