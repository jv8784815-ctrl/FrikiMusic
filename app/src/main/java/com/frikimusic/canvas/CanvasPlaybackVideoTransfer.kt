/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal object CanvasPlaybackVideoTransfer {
    private const val BUFFER_BYTES = 64 * 1024
    private const val ATTEMPT_LIMIT = 4
    private const val RETRY_STEP_MS = 750L
    private const val AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"

    private val calls = ConcurrentHashMap<Job, Call>()
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(3, TimeUnit.MINUTES)
            .addInterceptor { chain ->
                val source = chain.request().tag(CanvasSource::class.java)
                    ?: throw IOException("Canvas download has no provider identity")
                CanvasNetworkAccess.intercept(chain, source)
            }
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", AGENT).build())
            }
            .build()
    }

    fun cancel(job: Job) {
        calls.remove(job)?.cancel()
    }

    fun cancelAll() {
        calls.values.forEach(Call::cancel)
        calls.clear()
    }

    suspend fun saveVideo(
        url: String,
        partialFile: File,
        source: CanvasSource,
        maxBytes: Long,
    ) {
        currentCoroutineContext().ensureActive()
        partialFile.parentFile?.mkdirs()
        var lastFailure: Throwable? = null

        for (attempt in 1..ATTEMPT_LIMIT) {
            currentCoroutineContext().ensureActive()
            try {
                appendRemoteBytes(url, partialFile, source, maxBytes)
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                lastFailure = failure
                if (attempt == ATTEMPT_LIMIT) break
                CanvasLog.w(failure, "Canvas transfer paused; retrying")
                delay(RETRY_STEP_MS * attempt)
            }
        }
        throw IOException("Canvas video could not be downloaded after $ATTEMPT_LIMIT attempts", lastFailure)
    }

    private suspend fun appendRemoteBytes(
        url: String,
        partialFile: File,
        source: CanvasSource,
        maxBytes: Long,
    ) {
        CanvasNetworkAccess.check(source)
        val previousBytes = partialFile.takeIf(File::isFile)?.length()?.coerceAtLeast(0L) ?: 0L
        val request = Request.Builder()
            .url(url)
            .tag(CanvasSource::class.java, source)
            .header("Accept", "video/mp4,video/*;q=0.9,*/*;q=0.8")
            .apply { if (previousBytes > 0L) header("Range", "bytes=$previousBytes-") }
            .build()
        val call = client.newCall(request)
        val job = currentCoroutineContext()[Job] ?: error("Canvas transfer requires a coroutine job")
        synchronized(calls) {
            job.ensureActive()
            calls[job] = call
        }

        try {
            call.execute().use { response ->
                if (previousBytes > 0L && response.code == 416) return
                if (!response.isSuccessful) throw IOException("Canvas request failed with HTTP ${response.code}")

                val continueFile = previousBytes > 0L && response.code == 206
                if (previousBytes > 0L && !continueFile && !partialFile.delete() && partialFile.exists()) {
                    throw IOException("Unable to restart the canvas transfer")
                }

                val body = response.body ?: throw IOException("Canvas response did not include a body")
                rejectNonVideo(body.contentType()?.toString().orEmpty())
                body.byteStream().use { input ->
                    FileOutputStream(partialFile, continueFile).use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            CanvasNetworkAccess.checkTransfer(source)
                            val count = input.read(buffer)
                            if (count == -1) break
                            if (partialFile.length() + count > maxBytes) throw IOException("Canvas exceeds the configured cache limit")
                            output.write(buffer, 0, count)
                        }
                    }
                }
            }
        } finally {
            calls.remove(job, call)
            call.cancel()
        }
    }

    private fun rejectNonVideo(rawType: String) {
        val type = rawType.lowercase(Locale.ROOT)
        val isPlaylist = type.contains("mpegurl") || type.contains("m3u8")
        val isTextual = type.startsWith("text/") || type.startsWith("image/") || type.contains("json")
        if (isPlaylist || isTextual) throw IOException("Canvas response is not a video resource: $type")
    }
}
