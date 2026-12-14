/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback.potoken

import android.content.Context
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import com.frikimusic.BuildConfig
import com.frikimusic.ytengine.innertube.YouTube
import com.frikimusic.ytplayback.Timber
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Headers.Companion.toHeaders
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody

class PoTokenWebView
private constructor(
    context: Context,
    private val continuation: Continuation<PoTokenWebView>,
) {
    private val webView = WebView(context)
    private val scope = MainScope()
    private val poTokenContinuations = ConcurrentHashMap<String, Continuation<String>>()
    private val initializationFinished = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    @Volatile private var bridgeFailure: Throwable? = null
    private val exceptionHandler = CoroutineExceptionHandler { _, t ->
        onInitializationErrorCloseAndCancel(t)
    }
    private lateinit var expirationInstant: Instant

    init {
        val webViewSettings = webView.settings

        webViewSettings.javaScriptEnabled = true
        webViewSettings.userAgentString = USER_AGENT
        webViewSettings.blockNetworkLoads = true

        webView.addJavascriptInterface(this, JS_INTERFACE)

        webView.webChromeClient =
            object : WebChromeClient() {
                override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                    val msg = m.message()

                    when (m.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> Timber.tag(TAG).e("JS: $msg")
                        ConsoleMessage.MessageLevel.WARNING -> Timber.tag(TAG).w("JS: $msg")
                        else -> Timber.tag(TAG).d("JS: $msg")
                    }

                    if (msg.contains("Uncaught")) {
                        val fmt = "\"msg\" source: ${m.sourceId()} (${m.lineNumber()})"
                        val exception = BadWebViewException(fmt)
                        Timber.tag(TAG).e("This WebView implementation is broken: $fmt")

                        onInitializationErrorCloseAndCancel(exception)
                    }
                    return super.onConsoleMessage(m)
                }
            }
    }

    private fun loadHtmlAndObtainBotguard() {
        Timber.tag(TAG).d("loadHtmlAndObtainBotguard() called")

        scope.launch(exceptionHandler) {
            val html =
                withContext(Dispatchers.IO) {
                    webView.context.assets.open("po_token.html").bufferedReader().use { it.readText() }
                }

            val data = html.replaceFirst("</script>", "\n$JS_INTERFACE.downloadAndRunBotguard()</script>")
            webView.loadDataWithBaseURL("https://www.youtube.com", data, "text/html", "utf-8", null)
        }
    }

    @JavascriptInterface
    fun downloadAndRunBotguard() {
        Timber.tag(TAG).d("downloadAndRunBotguard() called")

        makeBotguardServiceRequest(
            "https://www.youtube.com/api/jnn/v1/Create",
            "[ \"$REQUEST_KEY\" ]",
        ) { responseBody ->
            val parsedChallengeData = parseChallengeData(responseBody)
            webView.evaluateJavascript(
                """try {
                    data = $parsedChallengeData
                    runBotGuard(data).then(function (result) {
                        this.webPoSignalOutput = result.webPoSignalOutput
                        $JS_INTERFACE.onRunBotguardResult(result.botguardResponse)
                    }, function (error) {
                        $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                    })
                } catch (error) {
                    $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                }""",
                null
            )
        }
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        if (BuildConfig.DEBUG) {
            Timber.tag(TAG).e("Initialization error from JavaScript: $error")
        }
        onInitializationErrorCloseAndCancel(buildExceptionForJsError(error))
    }

    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        Timber.tag(TAG).d("botguardResponse: $botguardResponse")
        makeBotguardServiceRequest(
            "https://www.youtube.com/api/jnn/v1/GenerateIT",
            "[ \"$REQUEST_KEY\", \"$botguardResponse\" ]",
        ) { responseBody ->
            Timber.tag(TAG).d("GenerateIT response: $responseBody")
            try {
                val (integrityToken, expirationTimeInSeconds) = parseIntegrityTokenData(responseBody)
                Timber.tag(TAG)
                    .d("Parsed integrityToken (${integrityToken.take(50)}...), expires in $expirationTimeInSeconds sec")

                expirationInstant =
                    Instant.now().plusSeconds(expirationTimeInSeconds).minus(10, ChronoUnit.MINUTES)

                webView.evaluateJavascript(
                    """try {
                        this.integrityToken = $integrityToken
                        createPoTokenMinter(webPoSignalOutput, integrityToken).then(function() {
                            $JS_INTERFACE.onMinterCreated()
                        }).catch(function(error) {
                            $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''))
                        })
                    } catch (error) {
                        $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                    }""",
                    null
                )
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to parse integrity token data: ${e.message}")
                onInitializationErrorCloseAndCancel(
                    PoTokenException("parseIntegrityTokenData failed: ${e.message}")
                )
            }
        }
    }

    @JavascriptInterface
    fun onMinterCreated() {
        Timber.tag(TAG).d("poToken minter created successfully, initialization complete")
        if (initializationFinished.compareAndSet(false, true)) continuation.resume(this)
    }

    suspend fun generatePoToken(identifier: String): String {
        bridgeFailure?.let { throw it }
        check(!closed.get()) { "PoToken WebView has already been closed" }
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val requestKey = UUID.randomUUID().toString()
                Timber.tag(TAG).d("Generating token for request $requestKey")
                addPoTokenEmitter(requestKey, cont)
                cont.invokeOnCancellation { poTokenContinuations.remove(requestKey, cont) }
                val safeIdentifier = JsonPrimitive(identifier).toString()
                val safeRequestKey = JsonPrimitive(requestKey).toString()
                webView.evaluateJavascript(
                    """try {
                        const identifier = $safeIdentifier
                        const requestKey = $safeRequestKey
                        u8Identifier = ${stringToU8(identifier)}
                        obtainPoToken(u8Identifier).then(function(poTokenU8) {
                            const result = poTokenU8.join(",")
                            $JS_INTERFACE.onObtainPoTokenResult(requestKey, result)
                        }).catch(function(error) {
                            $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + (error.stack || ''))
                        })
                    } catch (error) {
                        $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + error.stack)
                    }""",
                    null
                )
            }
        }
    }

    @JavascriptInterface
    fun onObtainPoTokenError(requestKey: String, error: String) {
        if (BuildConfig.DEBUG) {
            Timber.tag(TAG).e("obtainPoToken error from JavaScript: $error")
        }
        popPoTokenContinuation(requestKey)?.resumeWithException(buildExceptionForJsError(error))
    }

    @JavascriptInterface
    fun onObtainPoTokenResult(requestKey: String, poTokenU8: String) {
        Timber.tag(TAG)
            .d("Generated token bytes for request $requestKey")
        val poToken =
            try {
                u8ToBase64(poTokenU8)
            } catch (t: Throwable) {
                popPoTokenContinuation(requestKey)?.resumeWithException(t)
                return
            }

        Timber.tag(TAG).d("Generated token for request $requestKey")
        popPoTokenContinuation(requestKey)?.resume(poToken)
    }

    val isExpired: Boolean
        get() = Instant.now().isAfter(expirationInstant)

     
    val expiresAt: Instant?
        get() = if (::expirationInstant.isInitialized) expirationInstant else null

    private fun addPoTokenEmitter(identifier: String, continuation: Continuation<String>) {
        poTokenContinuations[identifier] = continuation
    }

    private fun popPoTokenContinuation(identifier: String): Continuation<String>? {
        return poTokenContinuations.remove(identifier)
    }

    private fun popAllPoTokenContinuations(): Map<String, Continuation<String>> {
        val pending = HashMap<String, Continuation<String>>()
        poTokenContinuations.forEach { (key, value) ->
            if (poTokenContinuations.remove(key, value)) pending[key] = value
        }
        return pending
    }

    private fun makeBotguardServiceRequest(
        url: String,
        data: String,
        handleResponseBody: (String) -> Unit,
    ) {
        scope.launch(exceptionHandler) {
            val requestBuilder =
                okhttp3.Request.Builder()
                    .post(data.toRequestBody())
                    .headers(
                        mapOf(
                                "User-Agent" to USER_AGENT,
                                "Accept" to "application/json",
                                "Content-Type" to "application/json+protobuf",
                                "x-goog-api-key" to GOOGLE_API_KEY,
                                "x-user-agent" to "grpc-web-javascript/0.1",
                            )
                            .toHeaders()
                    )
                    .url(url)
            val responseBody = withContext(Dispatchers.IO) {
                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.code != 200) throw PoTokenException("Invalid response code: ${response.code}")
                    response.body?.string() ?: throw PoTokenException("Botguard response body is empty")
                }
            }
            handleResponseBody(responseBody)
        }
    }

    private fun onInitializationErrorCloseAndCancel(error: Throwable) {
        bridgeFailure = error
        if (initializationFinished.compareAndSet(false, true)) {
            close()
            continuation.resumeWithException(error)
            return
        }
        popAllPoTokenContinuations().values.forEach { pending ->
            pending.resumeWithException(error)
        }
        close()
    }

    @MainThread
    fun close() {
        if (!closed.compareAndSet(false, true)) return
        scope.cancel()
        val cleanup = {
            webView.clearHistory()
            webView.clearCache(true)
            webView.loadUrl("about:blank")
            webView.onPause()
            webView.removeAllViews()
            webView.destroy()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) cleanup() else Handler(Looper.getMainLooper()).post(cleanup)
    }

    companion object {
        private const val TAG = "PoTokenWebView"
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val JS_INTERFACE = "PoTokenWebView"

        private val httpClient = OkHttpClient.Builder().proxy(YouTube.proxy).build()

        suspend fun getNewPoTokenGenerator(context: Context): PoTokenWebView {
            return withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val potWv = PoTokenWebView(context, cont)
                    cont.invokeOnCancellation {
                        Handler(Looper.getMainLooper()).post { potWv.close() }
                    }
                    potWv.loadHtmlAndObtainBotguard()
                }
            }
        }
    }
}
