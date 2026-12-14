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
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.frikimusic.spotify.SpotifyAuth
import com.frikimusic.data.repository.SpotifyRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

 
@AndroidEntryPoint
class SpotifyAuthActivity : ComponentActivity() {
    @Inject lateinit var repository: SpotifyRepository
    private var webView: WebView? = null
    private var captured = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = WebView(this)
        webView = view
        configure(view)
        setContentView(view)
        view.loadUrl(SpotifyAuth.LOGIN_URL)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(view: WebView) {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/140.0.0.0 Mobile Safari/537.36"
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(v: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                val popup = WebView(this@SpotifyAuthActivity)
                configure(popup)
                popup.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(v: WebView, url: String?) { captureCookies(url) }
                }
                (v.parent as? android.view.ViewGroup)?.addView(popup)
                (resultMsg.obj as? WebView.WebViewTransport)?.webView = popup
                resultMsg.sendToTarget()
                return true
            }
        }
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView, url: String?, favicon: android.graphics.Bitmap?) { captureCookies(url) }
            override fun onPageFinished(v: WebView, url: String?) { captureCookies(url) }
        }
    }

    private fun captureCookies(url: String?) {
        if (captured) return
        val target = url ?: return
        if (!target.contains("spotify.com")) return
        val cookies = CookieManager.getInstance().getCookie(target).orEmpty()
        val spDc = cookies.split(';').map { it.trim() }.firstOrNull { it.startsWith("sp_dc=") }?.substringAfter('=')
        val spKey = cookies.split(';').map { it.trim() }.firstOrNull { it.startsWith("sp_key=") }?.substringAfter('=')
        if (spDc.isNullOrBlank()) return
        captured = true
        CookieManager.getInstance().flush()
        lifecycleScope.launch {
            val result = repository.connectWithCookies(spDc, spKey.orEmpty())
            if (result.isSuccess) setResult(Activity.RESULT_OK) else setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onDestroy() {
        webView?.stopLoading()
        webView?.destroy()
        webView = null
        super.onDestroy()
    }
}
