/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.frikimusic.data.remote.YouTubeSession
import com.frikimusic.data.remote.YouTubeSessionStore
import com.google.gson.JsonParser
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class YouTubeLoginActivity : ComponentActivity() {
    @Inject lateinit var sessionStore: YouTubeSessionStore

    private val handler = Handler(Looper.getMainLooper())
    private var visitorData: String? = null
    private var dataSyncId: String? = null
    private var poToken: String? = null
    private var completed = false
    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cookies = CookieManager.getInstance().apply { setAcceptCookie(true) }
        setContentView(WebView(this).apply {
            webView = this
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportZoom(true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    if (url.contains("youtube.com", ignoreCase = true)) capturePageState(view)
                    if (url.startsWith("https://music.youtube.com", ignoreCase = true)) {
                        handler.postDelayed({ completeIfAuthenticated(cookies) }, 1_200)
                    }
                }
            }
            loadUrl(LOGIN_URL)
        })
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })
    }

    private fun capturePageState(webView: WebView) {
        webView.evaluateJavascript(
            """(function(){try { var c=window.ytcfg; return JSON.stringify({visitor:(c&&c.get&&c.get('VISITOR_DATA')) || (window.yt&&window.yt.config_&&window.yt.config_.VISITOR_DATA), dataSync:(c&&c.get&&c.get('DATASYNC_ID')) || (window.yt&&window.yt.config_&&window.yt.config_.DATASYNC_ID), poToken:(c&&c.get&&c.get('PO_TOKEN'))}); } catch(e) { return '{}'; } })()"""
        ) { encoded ->
            runCatching {
                val value = JsonParser.parseString(encoded).asString
                JsonParser.parseString(value).asJsonObject
            }.getOrNull()?.let { state ->
                visitorData = state.get("visitor")?.takeIf { !it.isJsonNull }?.asString ?: visitorData
                dataSyncId = state.get("dataSync")?.takeIf { !it.isJsonNull }?.asString ?: dataSyncId
                poToken = state.get("poToken")?.takeIf { !it.isJsonNull }?.asString ?: poToken
            }
        }
    }

    private fun completeIfAuthenticated(cookieManager: CookieManager) {
        if (completed) return
        val cookie = mergeCookies(cookieManager)
        val session = YouTubeSession(cookie, visitorData, dataSyncId, poToken).normalized()
        if (!session.isAuthenticated) return
        sessionStore.save(session)
        completed = true
        setResult(Activity.RESULT_OK)
        finish()
    }

    private fun handleBack() {
        if (webView?.canGoBack() == true) webView?.goBack() else {
            completeIfAuthenticated(CookieManager.getInstance())
            if (!completed) setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    private fun mergeCookies(cookieManager: CookieManager): String = buildMap<String, String> {
        listOf("https://music.youtube.com", "https://www.youtube.com", "https://youtube.com").forEach { url ->
            cookieManager.getCookie(url)?.split(';')?.forEach { raw ->
                val part = raw.trim(); val separator = part.indexOf('=')
                if (separator > 0) put(part.substring(0, separator), part.substring(separator + 1))
            }
        }
    }.entries.joinToString("; ") { (key, value) -> "$key=$value" }

    private companion object {
        const val LOGIN_URL = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
    }
}
