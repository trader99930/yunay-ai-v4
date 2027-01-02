package com.yunay.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.webkit.JavascriptInterface
import androidx.core.content.ContextCompat

/**
 * Clean Phone Control JS Bridge for Yunay AI v4 (`window.YunayPhone`).
 * Supports: openApp, makeCall, setTorch, adjustVolume, setBrightness, openWhatsApp.
 */
class PhoneControlBridge(private val ctx: Context) {

    @JavascriptInterface
    fun openApp(nameOrPkg: String): String {
        val raw = nameOrPkg.trim().lowercase()
        val pkg = when (raw) {
            "youtube" -> "com.google.android.youtube"
            "whatsapp" -> "com.whatsapp"
            "chrome" -> "com.android.chrome"
            "instagram" -> "com.instagram.android"
            "telegram" -> "org.telegram.messenger"
            "settings" -> "com.android.settings"
            "maps" -> "com.google.android.apps.maps"
            "camera" -> "com.android.camera"
            else -> nameOrPkg.trim()
        }
        return try {
            val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
                ?: return "ERROR: App nahi mila ($raw)"
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launch)
            "OK: $raw open ho gaya"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    @JavascriptInterface
    fun makeCall(phoneNumber: String): String {
        val num = phoneNumber.replace(Regex("[^0-9+]"), "")
        if (num.isEmpty()) return "ERROR: Invalid number"
        return try {
            val hasPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
            val action = if (hasPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
            val intent = Intent(action, Uri.parse("tel:$num")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            "OK: Calling $num"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    @JavascriptInterface
    fun setTorch(on: Boolean): String {
        return try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull() ?: return "ERROR: Camera nahi mila"
            cm.setTorchMode(id, on)
            if (on) "OK: Flashlight ON" else "OK: Flashlight OFF"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    @JavascriptInterface
    fun adjustVolume(direction: String): String {
        return try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (direction.trim().lowercase()) {
                "up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "unmute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                else -> return "ERROR: Unknown direction ($direction)"
            }
            "OK: Volume $direction"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    @JavascriptInterface
    fun setBrightness(level: Int): String {
        return try {
            if (!Settings.System.canWrite(ctx)) {
                return "ERROR: Modify System Settings permission allow karein"
            }
            val safe = level.coerceIn(10, 255)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, safe)
            "OK: Brightness set to $safe"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    @JavascriptInterface
    fun openWhatsApp(phone: String, message: String): String {
        return try {
            val digits = phone.replace(Regex("[^0-9]"), "")
            val encoded = Uri.encode(message)
            val url = if (digits.isNotEmpty()) "https://wa.me/$digits?text=$encoded" else "https://wa.me/?text=$encoded"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            "OK: WhatsApp open ho gaya"
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }
}
