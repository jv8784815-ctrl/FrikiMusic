/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

object CanvasNetworkAccess {
    private val currentPolicy = MutableStateFlow(CanvasPolicy())
    private val activeRequests = ConcurrentHashMap<Call, CanvasSource>()

    val policy = currentPolicy.asStateFlow()

    @Volatile
    internal var connectivity: () -> CanvasConnectivity = { CanvasConnectivity() }

    internal fun update(policy: CanvasPolicy) {
        currentPolicy.value = policy
        activeRequests.forEach { (call, provider) ->
            if (!policy.permits(provider)) {
                call.cancel()
                activeRequests.remove(call, provider)
            }
        }
    }

    fun check(source: CanvasSource? = null) {
        val snapshot = currentPolicy.value.copy(connectivity = connectivity())
        snapshot.ensureNetworkPermission(source)
    }

    fun checkTransfer(source: CanvasSource) {
        currentPolicy.value.ensureNetworkPermission(source)
    }

    fun intercept(chain: Interceptor.Chain, source: CanvasSource): Response {
        val call = chain.call()
        check(source)
        activeRequests[call] = source
        try {
            check(source)
            val response = chain.proceed(chain.request())
            val body = response.body ?: return response.also { release(call) }
            return response.newBuilder()
                .body(body.guardTransfer(call, source))
                .build()
        } catch (failure: Exception) {
            release(call)
            throw failure
        }
    }

    private fun CanvasPolicy.permits(source: CanvasSource): Boolean =
        networkAllowed && configuration.source.accepts(source)

    private fun CanvasPolicy.ensureNetworkPermission(source: CanvasSource?) {
        if (!networkAllowed || (source != null && !configuration.source.accepts(source))) {
            throw IOException("Canvas network access is disabled by the current policy")
        }
    }

    private fun ResponseBody.guardTransfer(call: Call, provider: CanvasSource): ResponseBody {
        val original = this
        val observedSource = object : ForwardingSource(source()) {
            override fun read(sink: Buffer, byteCount: Long): Long {
                return try {
                    checkTransfer(provider)
                    val read = super.read(sink, byteCount)
                    checkTransfer(provider)
                    if (read == -1L) release(call)
                    read
                } catch (failure: Exception) {
                    call.cancel()
                    release(call)
                    throw failure
                }
            }

            override fun close() {
                try {
                    super.close()
                } finally {
                    release(call)
                }
            }
        }.buffer()

        return object : ResponseBody() {
            override fun contentType() = original.contentType()
            override fun contentLength(): Long = original.contentLength()
            override fun source(): BufferedSource = observedSource
        }
    }

    private fun release(call: Call) {
        activeRequests.remove(call)
    }
}
