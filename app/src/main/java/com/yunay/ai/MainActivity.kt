package com.yunay.ai

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            mediaPlaybackRequiresUserGesture = false
        }

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(YunayBridge(), "YunayNative")

        webView.loadUrl("file:///android_asset/hud/index.html")
    }

    inner class YunayBridge {
        @JavascriptInterface
        fun isAgentEnabled(): Boolean {
            return YunayAccessibilityService.instance != null
        }

        @JavascriptInterface
        fun openAccessibilitySettings() {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        @JavascriptInterface
        fun performAction(action: String): String {
            val svc = YunayAccessibilityService.instance
                ?: return "ERROR: Accessibility Service band hai"
            return when (action.lowercase()) {
                "home" -> if (svc.goHome()) "OK: Home" else "FAIL"
                "back" -> if (svc.goBack()) "OK: Back" else "FAIL"
                "recents" -> if (svc.openRecents()) "OK: Recents" else "FAIL"
                else -> "UNKNOWN_ACTION: $action"
            }
        }

        @JavascriptInterface
        fun getScreenSummary(): String {
            val svc = YunayAccessibilityService.instance
                ?: return "Accessibility Service off hai"
            return svc.captureScreenText()
        }
    }
}
