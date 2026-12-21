package com.pabi277.pagepulse.audit

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * The one audit WebView configuration — used by the inspector screen and by
 * the scheduled re-audit worker (headless), so both see identical settings.
 */
object WebViewFactory {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun create(context: Context, onReady: (WebView) -> Unit): WebView =
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = WebViewClient()
            onReady(this)
        }

    /** Switches between desktop Chrome UA and the WebView's default mobile UA. */
    fun applyUserAgent(webView: WebView, desktop: Boolean, defaultUserAgent: String) {
        val target = if (desktop) DESKTOP_USER_AGENT else defaultUserAgent
        if (webView.settings.userAgentString != target) {
            webView.settings.userAgentString = target
        }
    }
}
