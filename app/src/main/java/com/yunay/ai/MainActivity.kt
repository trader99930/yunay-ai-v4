package com.yunay.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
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
        webView.addJavascriptInterface(PhoneControlBridge(this), "YunayPhone")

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
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val resHi = tts?.setLanguage(Locale("hi", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
            if (resHi == TextToSpeech.LANG_MISSING_DATA || resHi == TextToSpeech.LANG_NOT_SUPPORTED) {
                val resEn = tts?.setLanguage(Locale("en", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                if (resEn == TextToSpeech.LANG_MISSING_DATA || resEn == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
            }
            ttsReady = true
            toast("TTS Ready")
        } else {
            ttsReady = false
            toast("TTS Init Failed (status=$status)")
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

    private fun buildPermissionsJson(): JSONObject {
        val mic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val contacts = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        val settingsOk = Settings.System.canWrite(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val batteryOk = pm?.isIgnoringBatteryOptimizations(packageName) == true
        val accEnabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains(packageName) == true
        return JSONObject()
            .put("mic", mic)
            .put("notification", notification)
            .put("battery", batteryOk)
            .put("contacts", contacts)
            .put("settings", settingsOk)
            .put("accessibility", accEnabled)
    }

    override fun onResume() {
        super.onResume()
        try {
            val json = buildPermissionsJson().toString()
            webView.post {
                webView.evaluateJavascript("if (typeof updatePermissions === 'function') updatePermissions($json);", null)
            }
        } catch (_: Exception) {}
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
            val base = prefs.getString("settings_json", "{}") ?: "{}"
            return try {
                val obj = JSONObject(base)
                obj.put("permissions", buildPermissionsJson())
                obj.toString()
            } catch (_: Exception) {
                JSONObject().put("permissions", buildPermissionsJson()).toString()
            }
        }

        @JavascriptInterface
        fun getPermissionsStatus(): String = buildPermissionsJson().toString()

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
                val perms = mutableListOf(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.CAMERA,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                val needed = perms.filter {
                    ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
                }
                if (needed.isNotEmpty()) {
                    ActivityCompat.requestPermissions(this@MainActivity, needed.toTypedArray(), 200)
                } else {
                    toast("Sabhi runtime permissions pehle se allowed hain!")
                }
            }
        }

        @JavascriptInterface
        fun requestPermission(type: String) {
            runOnUiThread {
                try {
                    when (type.lowercase(Locale.ROOT)) {
                        "mic", "microphone", "audio" -> {
                            ActivityCompat.requestPermissions(
                                this@MainActivity,
                                arrayOf(Manifest.permission.RECORD_AUDIO),
                                201
                            )
                        }
                        "camera" -> {
                            ActivityCompat.requestPermissions(
                                this@MainActivity,
                                arrayOf(Manifest.permission.CAMERA),
                                202
                            )
                        }
                        "contacts", "call" -> {
                            ActivityCompat.requestPermissions(
                                this@MainActivity,
                                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE),
                                203
                            )
                        }
                        "notification", "notifications" -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                ActivityCompat.requestPermissions(
                                    this@MainActivity,
                                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                                    204
                                )
                            } else {
                                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                })
                            }
                        }
                        "battery", "autostart" -> {
                            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:$packageName")
                            })
                        }
                        "write_settings", "system", "settings" -> {
                            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                data = Uri.parse("package:$packageName")
                            })
                        }
                        "accessibility" -> {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        "overlay" -> {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        }
                        else -> {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:$packageName")
                            })
                        }
                    }
                } catch (_: Exception) {
                    toast("Settings screen open nahi ho saki: $type")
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
            runOnUiThread {
                when {
                    text.isBlank() -> return@runOnUiThread
                    micMuted -> toast("TTS Skipped: Mic/Audio Muted")
                    !ttsReady -> toast("TTS Not Ready yet")
                    else -> {
                        val r = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yunay_tts")
                        if (r != TextToSpeech.SUCCESS) {
                            toast("TTS speak error (code=$r)")
                        }
                    }
                }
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
        fun onMicClick() {
            runOnUiThread { startSpeechToGemini() }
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

    private fun startSpeechToGemini() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestAudioPermissionIfNeeded()
            toast("Pehle Microphone permission allow karein")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Speech Recognition available nahi hai")
            return
        }
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    toast("Sun rahi hoon...")
                    sendHudState("listening")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { sendHudState("thinking") }
                override fun onError(error: Int) {
                    toast("Mic error: $error (dubara bolein)")
                    sendHudState("idle")
                    recognizer.destroy()
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty()
                    recognizer.destroy()
                    if (spoken.isEmpty()) {
                        sendHudState("idle")
                        return
                    }
                    addHudMessage("you", spoken)
                    askGeminiAndSpeak(spoken)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizer.startListening(intent)
        } catch (e: Exception) {
            toast("Mic start fail: ${e.message}")
            sendHudState("idle")
        }
    }

    private fun askGeminiAndSpeak(prompt: String) {
        val apiKey = prefs.getString("gemini_api_key", "") ?: ""
        if (apiKey.isBlank()) {
            val msg = "Pehle Settings me apni Gemini API Key save karein, Sushil sir."
            addHudMessage("jarvis", msg)
            speakNow(msg)
            sendHudState("idle")
            return
        }
        Thread {
            try {
                val url = java.net.URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 20000
                }
                val body = JSONObject().put(
                    "contents",
                    org.json.JSONArray().put(
                        JSONObject().put(
                            "parts",
                            org.json.JSONArray().put(
                                JSONObject().put("text", "Reply concisely in friendly Hinglish as Yunay AI Assistant to Sushil sir: $prompt")
                            )
                        )
                    )
                )
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val respStr = stream?.bufferedReader()?.readText().orEmpty()
                val reply = try {
                    JSONObject(respStr)
                        .getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")
                        .trim()
                } catch (_: Exception) {
                    "API Error (${conn.responseCode}): reply nahi mila."
                }
                runOnUiThread {
                    sendHudState("speaking")
                    addHudMessage("jarvis", reply)
                    speakNow(reply)
                    sendHudState("idle")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    val err = "Network error: ${e.message}"
                    addHudMessage("jarvis", err)
                    sendHudState("idle")
                }
            }
        }.start()
    }

    private fun speakNow(text: String) {
        if (!micMuted && ttsReady && text.isNotBlank()) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yunay_tts")
        }
    }

    private fun addHudMessage(role: String, text: String) {
        val escaped = JSONObject.quote(text)
        webView.post {
            webView.evaluateJavascript("if (typeof addMessage === 'function') addMessage('$role', $escaped);", null)
        }
    }

    private fun sendHudState(state: String) {
        webView.post {
            webView.evaluateJavascript("if (typeof setState === 'function') setState('$state');", null)
        }
    }
}
