/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.util.concurrent.TimeUnit

class NewPipeDownloader private constructor() : Downloader() {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    companion object {
        @Volatile
        private var instance: NewPipeDownloader? = null

        fun getInstance(): NewPipeDownloader {
            return instance ?: synchronized(this) {
                instance ?: NewPipeDownloader().also { instance = it }
            }
        }
    }

    override fun execute(request: Request): Response {
        val okhttpRequest = okhttp3.Request.Builder()
            .url(request.url())
            .apply {

                addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                addHeader("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")

                request.headers().forEach { (key, values) ->
                    values.forEach { value ->
                        addHeader(key, value)
                    }
                }

                if (request.httpMethod() == "POST") {
                    post((request.dataToSend() ?: byteArrayOf()).toRequestBody())
                }
            }
            .build()

        val response = client.newCall(okhttpRequest).execute()

        if (response.code == 429) {
            throw ReCaptchaException("reCaptcha Challenge requested", request.url())
        }

        val body = response.body?.string() ?: ""

        val headersMap: Map<String, List<String>> = response.headers.toMultimap()

        return Response(
            response.code,
            response.message,
            headersMap,
            body,
            response.request.url.toString()
        )
    }
}
