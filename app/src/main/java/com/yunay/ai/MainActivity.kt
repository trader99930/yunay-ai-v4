package com.yunay.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.jarvis.assistant.builder.AgentBridge
import org.json.JSONObject
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var webView: WebView
    private lateinit var prefs: SharedPreferences
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var micMuted = false
    private lateinit var geminiLive: GeminiLiveClient

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("yunay_prefs", Context.MODE_PRIVATE)
        tts = TextToSpeech(this, this)
        geminiLive = GeminiLiveClient { status -> toast(status) }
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
        webView.addJavascriptInterface(JarvisSettingsBridge(), "JarvisSettingsBridge")
        webView.addJavascriptInterface(OfflineIntentEngine(), "OfflineIntentEngine")
        webView.addJavascriptInterface(AgentBridge(this), "YunayAgent")

        webView.loadUrl("file:///android_asset/hud/index.html")
    }

    private fun requestAudioPermissionIfNeeded() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1001)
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
        geminiLive.stop()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun openSettingsPage() {
        runOnUiThread {
            webView.loadUrl("file:///android_asset/settings/settings.html")
        }
    }

    private fun openHudPage() {
        runOnUiThread {
            webView.loadUrl("file:///android_asset/hud/index.html")
        }
    }

    private fun readClipboard(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        return if (clip.itemCount > 0) clip.getItemAt(0).text?.toString()?.trim() ?: "" else ""
    }

    private fun toast(msg: String) {
        runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun openSettings() {
            openSettingsPage()
        }
    }

    inner class JarvisSettingsBridge {
        @JavascriptInterface
        fun getInitialSettings(): String {
            return prefs.getString("settings_json", "{}") ?: "{}"
        }

        @JavascriptInterface
        fun saveSettings(json: String) {
            prefs.edit().putString("settings_json", json).apply()
            try {
                val obj = JSONObject(json)
                val key = obj.optString("apiKey", obj.optString("geminiApiKey", ""))
                if (key.isNotBlank()) {
                    prefs.edit().putString("gemini_api_key", key).apply()
                }
            } catch (_: Exception) {}
            toast("Settings & API Key saved!")
            if (ttsReady) {
                tts?.speak("Settings save ho gayi, Yunay ready hai.", TextToSpeech.QUEUE_FLUSH, null, "yunay_save")
            }
            openHudPage()
        }

        @JavascriptInterface
        fun onBackClicked() {
            openHudPage()
        }

        @JavascriptInterface
        fun pasteApiKey(): String = readClipboard()

        @JavascriptInterface
        fun pasteYouTubeKey(): String = readClipboard()

        @JavascriptInterface
        fun requestAllPermissions() {
            runOnUiThread {
                requestAudioPermissionIfNeeded()
                toast("Mic & Camera permissions requested")
            }
        }

        @JavascriptInterface
        fun requestPermission(name: String) {
            runOnUiThread {
                when (name.lowercase()) {
                    "accessibility" -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    "overlay" -> startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                    else -> requestAudioPermissionIfNeeded()
                }
            }
        }

        @JavascriptInterface
        fun clearMemories() {
            prefs.edit().remove("memories_json").apply()
            toast("Memories cleared")
        }

        @JavascriptInterface
        fun viewMemories(): String = prefs.getString("memories_json", "[]") ?: "[]"

        @JavascriptInterface
        fun validateYouTubeKey(key: String): Boolean = key.trim().length > 10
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
            if (!micMuted && ttsReady && text.isNotBlank()) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yunay_tts")
            }
        }
    }

    inner class YunayBridge {
        @JavascriptInterface
        fun isAgentEnabled(): Boolean = YunayAccessibilityService.instance != null

        @JavascriptInterface
        fun toggleMute(): Boolean {
            micMuted = !micMuted
            geminiLive.setMuted(micMuted)
            if (micMuted) tts?.stop()
            toast(if (micMuted) "Mic muted" else "Mic unmuted")
            return micMuted
        }

        @JavascriptInterface
        fun startLiveVoice() {
            val key = prefs.getString("gemini_api_key", "") ?: ""
            if (key.isBlank()) {
                toast("Pehle Settings me Gemini API Key save karein")
                openSettingsPage()
                return
            }
            geminiLive.start(key)
        }

        @JavascriptInterface
        fun stopLiveVoice() {
            geminiLive.stop()
            toast("Live voice stopped")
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
