package com.jarvis.assistant.voice;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class OfflineVoiceHelper {
    private static final String TAG = "OfflineVoiceHelper";
    private static volatile long lastHandledMs = 0;
    private static volatile String lastText = "";

    private OfflineVoiceHelper() {
    }

    public static boolean isOfflineError(String str) {
        if (str == null) {
            return false;
        }
        String lowerCase = str.toLowerCase(Locale.US);
        return lowerCase.contains("unable to resolve host") || lowerCase.contains("network is unreachable") || lowerCase.contains("no address associated") || lowerCase.contains("failed to connect");
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) {
            return false;
        }
        try {
            ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService("connectivity");
            if (connectivityManager == null) {
                return false;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                Network activeNetwork = connectivityManager.getActiveNetwork();
                if (activeNetwork == null) {
                    return false;
                }
                NetworkCapabilities networkCapabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
                return networkCapabilities != null && networkCapabilities.hasCapability(12);
            }
            NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
            return activeNetworkInfo != null && activeNetworkInfo.isConnected();
        } catch (Throwable th) {
            return false;
        }
    }

    public static boolean maybeHandleOfflineSpeech(Context context, TextToSpeech textToSpeech, String str) {
        String str2 = null;
        if (context == null || str == null || str.trim().isEmpty()) {
            return false;
        }
        if (isNetworkAvailable(context)) {
            return false;
        }
        String lowerCase = str.trim().toLowerCase(Locale.US);
        long jCurrentTimeMillis = System.currentTimeMillis();
        if (lowerCase.equals(lastText) && jCurrentTimeMillis - lastHandledMs < 3500) {
            return true;
        }
        try {
            if (lowerCase.contains("flashlight on") || lowerCase.contains("torch on") || lowerCase.contains("light on") || lowerCase.contains("batti on") || lowerCase.contains("flash on")) {
                YunayFeaturesHelper.setFlashlight(context, true);
                str2 = "Flashlight on kar di hai.";
            } else if (lowerCase.contains("flashlight off") || lowerCase.contains("torch off") || lowerCase.contains("light off") || lowerCase.contains("batti off") || lowerCase.contains("flash off")) {
                YunayFeaturesHelper.setFlashlight(context, false);
                str2 = "Flashlight off kar di hai.";
            } else if (lowerCase.contains("next song") || lowerCase.contains("next music") || lowerCase.contains("agla")) {
                YunayFeaturesHelper.executeUtilityAction(context, "music_next", null);
                str2 = "Agla gaana chala diya.";
            } else if (lowerCase.contains("previous song") || lowerCase.contains("previous music") || lowerCase.contains("pichla")) {
                YunayFeaturesHelper.executeUtilityAction(context, "music_prev", null);
                str2 = "Pichhla gaana chala diya.";
            } else if (lowerCase.contains("play music") || lowerCase.contains("pause music") || lowerCase.contains("stop music") || lowerCase.contains("play song") || lowerCase.contains("pause song")) {
                YunayFeaturesHelper.executeUtilityAction(context, "music_play_pause", null);
                str2 = "Music control kar diya.";
            } else if (lowerCase.contains("timer")) {
                int firstNumber = parseFirstNumber(lowerCase, 60);
                if (lowerCase.contains("minute") || lowerCase.contains("min")) {
                    firstNumber *= 60;
                }
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("seconds", firstNumber);
                jSONObject.put("label", "Yunay Offline Timer");
                YunayFeaturesHelper.executeUtilityAction(context, "set_timer", jSONObject);
                str2 = "Timer set kar diya hai.";
            } else if (lowerCase.contains("alarm")) {
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("hour", 7);
                jSONObject2.put("minute", 0);
                jSONObject2.put("label", "Yunay Offline Alarm");
                YunayFeaturesHelper.executeUtilityAction(context, "set_alarm", jSONObject2);
                str2 = "Alarm set kar diya hai.";
            } else if (lowerCase.contains("time") || lowerCase.contains("clock") || lowerCase.contains("samay") || lowerCase.contains("some a") || lowerCase.contains("budget")) {
                str2 = "Abhi samay hai " + new SimpleDateFormat("hh:mm a", Locale.US).format(new Date());
            } else if (lowerCase.contains("date") || lowerCase.contains("today") || lowerCase.contains("tareekh")) {
                str2 = "Aaj ki tareekh hai " + new SimpleDateFormat("dd MMMM yyyy", Locale.US).format(new Date());
            } else if (lowerCase.contains("emergency stop") || lowerCase.equals("stop") || lowerCase.contains("ruko")) {
                YunayFeaturesHelper.emergencyStopAll(context);
                str2 = "Emergency stop kar diya.";
            } else if (lowerCase.contains("hello") || lowerCase.contains("hi ") || lowerCase.equals("hi") || lowerCase.contains("you nay") || lowerCase.contains("yunay") || lowerCase.contains("sun")) {
                if (!VoiceGenderHelper.isMaleVoice(context)) {
                    str2 = "Haan, main offline mode mein sun pa rahi hoon. Internet band hai, par flashlight, timer, alarm, music ya time bol sakte hain.";
                } else {
                    str2 = "Haan, main offline mode mein sun pa raha hoon. Internet band hai, par flashlight, timer, alarm, music ya time bol sakte hain.";
                }
            }
        } catch (Throwable th) {
            Log.w(TAG, "Offline command error", th);
        }
        if (str2 == null) {
            return false;
        }
        lastHandledMs = jCurrentTimeMillis;
        lastText = lowerCase;
        speakOffline(context, textToSpeech, str2);
        return true;
    }

    private static void speakOffline(Context context, TextToSpeech textToSpeech, String str) {
        if (textToSpeech != null && str != null) {
            try {
                textToSpeech.setPitch(VoiceGenderHelper.isMaleVoice(context) ? false : true ? 1.12f : 0.9f);
                textToSpeech.setSpeechRate(1.0f);
                textToSpeech.speak(str, 0, null, "yunay_offline_reply");
                Log.i(TAG, "Offline TTS spoke: " + str);
            } catch (Throwable th) {
                Log.w(TAG, "speakOffline failed", th);
            }
        }
    }

    private static int parseFirstNumber(String str, int i) {
        try {
            Matcher matcher = Pattern.compile("\\d+").matcher(str);
            if (matcher.find()) {
                return Math.max(1, Integer.parseInt(matcher.group()));
            }
            return i;
        } catch (Throwable th) {
            return i;
        }
    }
}
