/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback.potoken

import android.webkit.CookieManager
import com.frikimusic.ytplayback.Timber
import com.frikimusic.ytplayback.YtEngineSession
import com.frikimusic.util.MemoryProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.Instant

class PoTokenGenerator {
    private val TAG = "PoTokenGenerator"

    private val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
    private var webViewBadImpl = false

    private val webPoTokenGenLock = Mutex()
    private var webPoTokenSessionId: String? = null
    private var webPoTokenStreamingPot: String? = null
    private var webPoTokenGenerator: PoTokenWebView? = null

     
    private var webPoTokenExpiry: Instant? = null

    @Volatile
    private var idleReleaseJob: Job? = null

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Volatile
    private var lastFailureAt = 0L

    private fun inBackoff(): Boolean =
        lastFailureAt != 0L && System.currentTimeMillis() - lastFailureAt < FAILURE_BACKOFF_MS

    fun initialize() {
        if (!webViewSupported || webViewBadImpl) return
        initScope.launch {
            try {
                webPoTokenGenLock.withLock {
                    if (webPoTokenGenerator == null) {
                        Timber.tag(TAG).d("Pre-initializing PoTokenWebView in background...")
                        webPoTokenSessionId = "init-" + System.currentTimeMillis()
                        webPoTokenGenerator =
                            PoTokenWebView.getNewPoTokenGenerator(YtEngineSession.appContext)
                        webPoTokenStreamingPot = webPoTokenGenerator!!.generatePoToken(webPoTokenSessionId!!)
                        webPoTokenExpiry = webPoTokenGenerator!!.expiresAt
                    }
                }
            } catch (e: Exception) {
                lastFailureAt = System.currentTimeMillis()
                webPoTokenGenerator = null
                webPoTokenStreamingPot = null
                webPoTokenSessionId = null
                webPoTokenExpiry = null
                Timber.tag(TAG).e(e, "Failed to pre-initialize PoTokenWebView")
            }
        }
    }

     



    fun release() {
        cancelIdleRelease()
        closeWebView()
    }

    private fun closeWebView() {
        initScope.launch {
            webPoTokenGenLock.withLock {
                val generator = webPoTokenGenerator ?: return@withLock
                try {
                    generator.close()
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Exception closing PoTokenWebView on release")
                }
                webPoTokenGenerator = null
            }
        }
    }

    private fun cancelIdleRelease() {
        idleReleaseJob?.cancel()
        idleReleaseJob = null
    }

     
    private fun scheduleIdleRelease() {
        if (!MemoryProfile.isLow) return
        idleReleaseJob?.cancel()
        idleReleaseJob = initScope.launch {
            delay(LOW_RAM_IDLE_RELEASE_MS)
            closeWebView()
        }
    }

    suspend fun getWebClientPoToken(videoId: String, sessionId: String): PoTokenResult? {
        cancelIdleRelease()
        try {
            return fetchWebClientPoToken(videoId, sessionId)
        } finally {
            scheduleIdleRelease()
        }
    }

    private suspend fun fetchWebClientPoToken(videoId: String, sessionId: String): PoTokenResult? {
        Timber.tag(TAG).d("getWebClientPoToken called: videoId=$videoId, sessionId=$sessionId")
        Timber.tag(TAG).d("WebView state: supported=$webViewSupported, badImpl=$webViewBadImpl")
        if (!webViewSupported || webViewBadImpl) {
            Timber.tag(TAG)
                .d("WebView not available: supported=$webViewSupported, badImpl=$webViewBadImpl")
            return null
        }
        if (inBackoff()) {
            Timber.tag(TAG).w("poToken generation is in backoff after a recent failure; proceeding without PoToken")
            return null
        }

        return try {
            Timber.tag(TAG)
                .d("Generating poToken without blocking the resolver thread (timeout=${POTOKEN_TIMEOUT_MS}ms)...")
            withTimeout(POTOKEN_TIMEOUT_MS) {
                getWebClientPoToken(videoId, sessionId, forceRecreate = false)
            }
        } catch (e: TimeoutCancellationException) {
            lastFailureAt = System.currentTimeMillis()
            Timber.tag(TAG)
                .w("poToken generation timed out after ${POTOKEN_TIMEOUT_MS}ms; proceeding without PoToken")
            webPoTokenGenLock.withLock {
                try {
                    withContext(Dispatchers.Main) { webPoTokenGenerator?.close() }
                } catch (closeEx: Exception) {
                    Timber.tag(TAG).e(closeEx, "Exception closing PoTokenWebView during timeout cleanup")
                }
                webPoTokenGenerator = null
                webPoTokenStreamingPot = null
                webPoTokenSessionId = null
                webPoTokenExpiry = null
            }
            null
        } catch (e: Exception) {
            lastFailureAt = System.currentTimeMillis()
            Timber.tag(TAG).e(e, "poToken generation exception: ${e.javaClass.simpleName}: ${e.message}")
            when (e) {
                is BadWebViewException -> {
                    Timber.tag(TAG).e(e, "Could not obtain poToken because WebView is broken")
                    webViewBadImpl = true
                    null
                }
                else -> throw e
            }
        }
    }

    private companion object {
        const val POTOKEN_TIMEOUT_MS = 8_000L
        const val FAILURE_BACKOFF_MS = 5 * 60_000L
        const val LOW_RAM_IDLE_RELEASE_MS = 20_000L
    }

    private suspend fun getWebClientPoToken(
        videoId: String,
        sessionId: String,
        forceRecreate: Boolean
    ): PoTokenResult {
        Timber.tag(TAG).d("Web poToken requested: videoId=$videoId, sessionId=$sessionId")

         
         
        webPoTokenGenLock.withLock {
            val cached = webPoTokenStreamingPot
            val expiry = webPoTokenExpiry
            if (!forceRecreate &&
                webPoTokenGenerator == null &&
                cached != null &&
                webPoTokenSessionId == sessionId &&
                expiry != null &&
                Instant.now().isBefore(expiry)
            ) {
                Timber.tag(TAG).d("Reusing cached poToken (WebView released)")
                return PoTokenResult(
                    playerRequestPoToken = cached,
                    streamingDataPoToken = cached,
                )
            }
        }

        val (poTokenGenerator, streamingPot, hasBeenRecreated) =
            webPoTokenGenLock.withLock {
                val shouldRecreate =
                    forceRecreate ||
                        webPoTokenGenerator == null ||
                        webPoTokenGenerator!!.isExpired ||
                        webPoTokenSessionId != sessionId

                if (shouldRecreate) {
                    Timber.tag(TAG).d("Creating new PoTokenWebView (forceRecreate=$forceRecreate)")
                    webPoTokenSessionId = sessionId

                    withContext(Dispatchers.Main) { webPoTokenGenerator?.close() }

                    webPoTokenGenerator = PoTokenWebView.getNewPoTokenGenerator(YtEngineSession.appContext)

                    webPoTokenStreamingPot = webPoTokenGenerator!!.generatePoToken(webPoTokenSessionId!!)
                    webPoTokenExpiry = webPoTokenGenerator!!.expiresAt
                    Timber.tag(TAG)
                        .d("Streaming poToken generated for sessionId=${webPoTokenSessionId?.take(20)}...")
                }

                Triple(webPoTokenGenerator!!, webPoTokenStreamingPot!!, shouldRecreate)
            }

        val playerPot =
            try {
                poTokenGenerator.generatePoToken(videoId)
            } catch (throwable: Throwable) {
                if (hasBeenRecreated) {
                    throw throwable
                } else {
                    Timber.tag(TAG).e(throwable, "Failed to obtain poToken, retrying")
                    return getWebClientPoToken(videoId = videoId, sessionId = sessionId, forceRecreate = true)
                }
            }

        Timber.tag(TAG)
            .d("poToken generated successfully: session=${streamingPot.take(20)}..., video=${playerPot.take(20)}...")

        return PoTokenResult(
            playerRequestPoToken = playerPot,
            streamingDataPoToken = streamingPot,
        )
    }
}
