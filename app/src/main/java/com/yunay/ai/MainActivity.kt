package com.yunay.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)
        requestAudioPermissionIfNeeded()

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
        }

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread { request.grant(request.resources) }
            }
        }

        webView.addJavascriptInterface(YunayBridge(), "YunayNative")
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.addJavascriptInterface(JarvisBridge(), "JarvisBridge")
        webView.addJavascriptInterface(OfflineIntentEngine(), "OfflineIntentEngine")

        webView.loadUrl("file:///android_asset/hud/index.html")
    }

    private fun requestAudioPermissionIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1001)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
            ttsReady = true
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun openSettingsPage() {
        runOnUiThread {
            webView.loadUrl("file:///android_asset/settings/settings.html")
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun openSettings() {
            openSettingsPage()
        }
    }

    inner class JarvisBridge {
        @JavascriptInterface
        fun onSettingsClicked() {
            openSettingsPage()
        }

        @JavascriptInterface
        fun getSelectedVoiceJson(): String = """{"voice":"hi-IN","label":"Hindi (India)"}"""

        @JavascriptInterface
        fun getUpdaterConfigJson(): String = """{"repo":"trader99930/yunay-ai-v4","currentVersion":"4.0.0"}"""

        @JavascriptInterface
        fun getVideoAvatarConfigJson(): String = """{"enabled":false,"fitMode":"cover"}"""

        @JavascriptInterface
        fun scanAvatarVideosJson(): String = "[]"

        @JavascriptInterface
        fun setAvatarVideoFitMode(mode: String) {}

        @JavascriptInterface
        fun clearAvatarVideo() {}

        @JavascriptInterface
        fun importAvatarVideo() {}

        @JavascriptInterface
        fun setUpdateRepo(repo: String) {}

        @JavascriptInterface
        fun checkGitHubUpdate() {}

        @JavascriptInterface
        fun startUpdateDownload() {}
    }

    inner class OfflineIntentEngine {
        @JavascriptInterface
        fun speak(text: String) {
            if (ttsReady && text.isNotBlank()) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yunay_tts")
            }
        }
    }

    inner class YunayBridge {
        @JavascriptInterface
        fun isAgentEnabled(): Boolean = YunayAccessibilityService.instance != null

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
