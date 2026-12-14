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
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.frikimusic.data.repository.DiscordSettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

 











@AndroidEntryPoint
class DiscordLoginActivity : ComponentActivity() {
    @Inject lateinit var discordSettings: DiscordSettingsRepository

    private var webView: WebView? = null
    @Volatile private var completed = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(WebView(this).apply {
            webView = this
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportZoom(true)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    maybeCaptureToken(request)
                    return super.shouldInterceptRequest(view, request)
                }
            }
            loadUrl(LOGIN_URL)
        })
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })
    }

     
    private fun maybeCaptureToken(request: WebResourceRequest) {
        if (completed) return
        val host = request.url.host ?: return
        val path = request.url.path ?: return
        if (!host.endsWith("discord.com") || !path.startsWith("/api/")) return

        val token = request.requestHeaders.entries
            .firstOrNull { it.key.equals("authorization", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() && !it.startsWith("Bearer ", ignoreCase = true) }
            ?: return

        completed = true
        runOnUiThread {
            discordSettings.setToken(token)
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    private fun handleBack() {
        if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else {
            if (!completed) setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    private companion object {
        const val LOGIN_URL = "https://discord.com/login"
    }
}
