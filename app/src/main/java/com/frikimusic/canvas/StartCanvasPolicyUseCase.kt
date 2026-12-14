/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StartCanvasPolicyUseCase @Inject constructor(
    private val repository: CanvasSettingsRepository,
) {
    private var observer: Job? = null

    @Synchronized
    fun start(scope: CoroutineScope) {
        if (observer?.isActive == true) return
        CanvasNetworkAccess.connectivity = repository::currentConnectivity
        CanvasRequestPolicy.install(
            check = CanvasNetworkAccess::check,
            intercept = CanvasNetworkAccess::intercept,
        )

        observer = scope.launch(Dispatchers.IO) {
            var lastPublished: CanvasPolicy? = null
            var cacheReady = false

            repository.configuration
                .combine(repository.connectivity, ::Pair)
                .retryWhen { cause, _ ->
                    if (cause is CancellationException) throw cause
                    CanvasLog.e(cause, "Canvas configuration observation failed")
                    CanvasNetworkAccess.update(CanvasPolicy(configurationError = true))
                    repository.cancelDownloads()
                    lastPublished = null
                    delay(RETRY_DELAY_MS)
                    true
                }
                .collect { (configuration, connectivity) ->
                    if (configuration.enabled && !cacheReady) {
                        repository.initializeCache()
                        cacheReady = true
                    }

                    val current = CanvasPolicy(
                        configuration = configuration,
                        connectivity = connectivity,
                        ready = !configuration.enabled || cacheReady,
                    )
                    CanvasNetworkAccess.update(current)

                    val previous = lastPublished
                    if (!current.networkAllowed || previous?.configuration?.source != configuration.source) {
                        repository.cancelDownloads()
                    }
                    if (cacheReady && previous?.configuration?.cacheLimitMb != configuration.cacheLimitMb) {
                        repository.applyCacheLimit(configuration.cacheLimitMb)
                    }
                    lastPublished = current
                }
        }
    }

    private companion object {
        const val RETRY_DELAY_MS = 5_000L
    }
}
