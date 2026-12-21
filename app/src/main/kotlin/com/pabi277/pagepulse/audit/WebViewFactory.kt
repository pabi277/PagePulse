package com.pabi277.pagepulse.audit

import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * The one audit WebView configuration — used by the run screen and by the
 * scheduled re-audit worker (headless), so both see identical settings.
 */
object WebViewFactory {

    fun create(context: Context, onReady: (WebView) -> Unit): WebView =
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webViewClient = WebViewClient()
            onReady(this)
        }
}
