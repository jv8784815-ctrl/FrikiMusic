/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */



package com.frikimusic.canvas

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class CanvasPlaybackRequest(
    val mediaId: String,
    val title: String,
    val artist: String,
    val storefront: String,
    val requireVertical: Boolean,
)

class CanvasPlaybackUseCase @Inject constructor(
    private val repository: CanvasArtworkRepository,
) {
    val policy = CanvasNetworkAccess.policy
    val revision = repository.revision
    val spotifyConnected = repository.spotifyConnected

    suspend fun load(request: CanvasPlaybackRequest, policy: CanvasPolicy): CanvasVideo? {
        if (!canLoad(policy)) return null
        val artwork = repository.resolve(request, policy) ?: return null
        return artwork.asPlaybackVideo()
    }

    suspend fun refresh(request: CanvasPlaybackRequest): Boolean = coroutineScope {
        val snapshot = policy.value
        if (!snapshot.networkAllowed) return@coroutineScope false

        val refreshJob = async {
            repository.resolve(request, snapshot, forceRefresh = true) != null
        }
        val policyObserver = launch {
            policy.first { latest -> latest != snapshot }
            refreshJob.cancel()
        }
        try {
            refreshJob.await()
        } finally {
            policyObserver.cancel()
        }
    }

    private fun canLoad(snapshot: CanvasPolicy): Boolean =
        snapshot.ready && snapshot.configuration.enabled
}

private fun CanvasArtwork.asPlaybackVideo(): CanvasVideo? {
    val selectedSource = source ?: return null
    return CanvasVideo(
        source = selectedSource,
        static = static,
        animated = animated,
        videoUrl = videoUrl,
        animatedVertical = animatedVertical,
        videoUrlVertical = videoUrlVertical,
    )
}
