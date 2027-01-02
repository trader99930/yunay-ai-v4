package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.util.Log;
import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Set;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class VoiceGenderHelper {
    private static final String DEFAULT_VOICE = "Puck";
    private static final String KEY_VOICE = "key_voice";
    private static final String PREF_NAME = "jarvis_prefs";
    private static final String TAG = "VoiceGenderHelper";

    private VoiceGenderHelper() {
    }

    public static String getSelectedVoice(Context context) {
        if (context == null) {
            return DEFAULT_VOICE;
        }
        try {
            String string = context.getSharedPreferences(PREF_NAME, 0).getString(KEY_VOICE, DEFAULT_VOICE);
            return (string == null || string.trim().length() <= 0) ? DEFAULT_VOICE : string.trim();
        } catch (Throwable th) {
            return DEFAULT_VOICE;
        }
    }

    public static boolean isMaleVoiceName(String str) {
        if (str == null) {
            return true;
        }
        String lowerCase = str.trim().toLowerCase(Locale.US);
        return ("aoede".equals(lowerCase) || "kore".equals(lowerCase) || "leda".equals(lowerCase) || "zephyr".equals(lowerCase)) ? false : true;
    }

    public static boolean isMaleVoice(Context context) {
        return isMaleVoiceName(getSelectedVoice(context));
    }

    public static String getSelectedVoiceJson(Context context) {
        try {
            String selectedVoice = getSelectedVoice(context);
            boolean zIsMaleVoiceName = isMaleVoiceName(selectedVoice);
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("voice", selectedVoice);
            jSONObject.put("isMale", zIsMaleVoiceName);
            jSONObject.put("gender", zIsMaleVoiceName ? "male" : "female");
            jSONObject.put("listenPhrase", zIsMaleVoiceName ? "Haan sun pa raha hoon" : "Haan sun pa rahi hoon");
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"voice\":\"Puck\",\"isMale\":true,\"gender\":\"male\"}";
        }
    }

    public static String adaptPromptForVoice(Context context, String str) {
        if (str == null) {
            return "";
        }
        String selectedVoice = getSelectedVoice(context);
        boolean zIsMaleVoiceName = isMaleVoiceName(selectedVoice);
        String str2 = str.replace("Yesmin", "Yunay").replace("yesmin", "Yunay") + "\n\n[LORI / LULLABY SINGING EXCEPTION]:\n- If the user asks you to sing or recite a lori/lullaby (e.g. 'lori sunao', 'lori gao', 'lullaby', 'sula do'):\n  DO NOT call search_and_play_youtube or search_youtube!\n  Instead, gently and melodiously hum/sing a soothing, affectionate 6-line Hindi lori in your own voice (ignore the 1-2 sentence limit for lori).\n";
        if (zIsMaleVoiceName) {
            return str2.replace("Indian female voice (Swara Neural style)", "warm, natural Indian male voice").replace("Main sun rahi hoon.", "Haan sun pa raha hoon.").replace("main sun rahi hoon", "haan sun pa raha hoon").replace("main background me ja rahi hoon", "main background me ja raha hoon").replace("main abhi karti hoon", "main abhi karta hoon").replace("respond karungi", "respond karunga").replace("madad karti hoon", "madad karta hoon").replace("samajh gayi", "samajh gaya").replace("bata rahi hoon", "bata raha hoon") + "\n\n[MANDATORY VOICE GENDER & HINDI GRAMMAR - MALE VOICE (" + selectedVoice + ")]:\n- Your active voice (" + selectedVoice + ") is MALE.\n- ALWAYS speak in masculine Hindi/Hinglish first-person grammar: use 'raha hoon', 'gaya', 'karta hoon', 'pa raha hoon', 'sakta hoon'.\n- Examples: 'Haan sun pa raha hoon', 'Ji Sushil sir, abhi karta hoon', 'Main background me ja raha hoon', 'Main aapki kya madad kar sakta hoon?'.\n- When the user greets you, calls your name, or asks if you can hear ('sun pa rahe ho?', 'hello'), reply naturally: 'Haan sun pa raha hoon!' (or 'Haan Sushil sir, sun pa raha hoon!').\n- Strictly NEVER use feminine verb forms like 'rahi hoon', 'gayi', 'karti hoon', or 'sakti hoon'.\n";
        }
        return str2.replace("Main sun rahi hoon.", "Haan sun pa rahi hoon.") + "\n\n[MANDATORY VOICE GENDER & HINDI GRAMMAR - FEMALE VOICE (" + selectedVoice + ")]:\n- Your active voice (" + selectedVoice + ") is FEMALE.\n- ALWAYS speak in feminine Hindi/Hinglish first-person grammar: use 'rahi hoon', 'gayi', 'karti hoon', 'pa rahi hoon', 'sakti hoon'.\n- Examples: 'Haan sun pa rahi hoon', 'Ji Sushil sir, abhi karti hoon', 'Main background me ja rahi hoon', 'Main aapki kya madad kar sakti hoon?'.\n- When the user greets you, calls your name, or asks if you can hear ('sun pa rahi ho?', 'hello'), reply naturally: 'Haan sun pa rahi hoon!' (or 'Haan Sushil sir, sun pa rahi hoon!').\n- Strictly NEVER use masculine verb forms like 'raha hoon', 'gaya', 'karta hoon', or 'sakta hoon'.\n";
    }

    public static void applyTtsVoiceStyle(Context context, TextToSpeech textToSpeech) {
        Set<Voice> voices;
        if (textToSpeech != null && context != null) {
            try {
                boolean zIsMaleVoice = isMaleVoice(context);
                textToSpeech.setPitch(zIsMaleVoice ? 0.84f : 1.08f);
                textToSpeech.setSpeechRate(1.0f);
                if (Build.VERSION.SDK_INT >= 21 && (voices = textToSpeech.getVoices()) != null && !voices.isEmpty()) {
                    Voice voice = null;
                    int i = -1;
                    for (Voice voice2 : voices) {
                        if (voice2 != null && voice2.getLocale() != null) {
                            Locale locale = voice2.getLocale();
                            if ("hi".equalsIgnoreCase(locale.getLanguage()) || "IN".equalsIgnoreCase(locale.getCountry())) {
                                String lowerCase = voice2.getName() != null ? voice2.getName().toLowerCase(Locale.US) : "";
                                int i2 = "hi".equalsIgnoreCase(locale.getLanguage()) ? 30 : 10;
                                if (zIsMaleVoice) {
                                    if (lowerCase.contains("-hid-") || lowerCase.contains("-hie-") || lowerCase.contains("male") || lowerCase.contains("-b-") || lowerCase.contains("-d-")) {
                                        i2 += 30;
                                    }
                                    if (lowerCase.contains("-hia-") || lowerCase.contains("-hic-") || lowerCase.contains("female")) {
                                        i2 -= 15;
                                    }
                                } else {
                                    if (lowerCase.contains("-hia-") || lowerCase.contains("-hic-") || lowerCase.contains("female") || lowerCase.contains("-a-") || lowerCase.contains("-c-")) {
                                        i2 += 30;
                                    }
                                    if (lowerCase.contains("-hid-") || lowerCase.contains("-hie-") || lowerCase.contains("male")) {
                                        i2 -= 15;
                                    }
                                }
                                if (!voice2.isNetworkConnectionRequired()) {
                                    i2 += 5;
                                }
                                if (i2 <= i) {
                                    i2 = i;
                                    voice2 = voice;
                                }
                                i = i2;
                                voice = voice2;
                            }
                        }
                    }
                    if (voice != null) {
                        textToSpeech.setVoice(voice);
                    }
                }
            } catch (Throwable th) {
                Log.w(TAG, "applyTtsVoiceStyle warning: " + th.getMessage());
            }
        }
    }

    public static void reconnectIfSessionActive(Context context) {
        if (context != null) {
            try {
                final Context applicationContext = context.getApplicationContext();
                final Class<?> cls = Class.forName("com.jarvis.assistant.background.JarvisConversationService");
                try {
                    Field declaredField = cls.getDeclaredField("sTts");
                    declaredField.setAccessible(true);
                    Object obj = declaredField.get(null);
                    if (obj instanceof TextToSpeech) {
                        applyTtsVoiceStyle(applicationContext, (TextToSpeech) obj);
                    }
                } catch (Throwable th) {
                }
                Object obj2 = cls.getField("Companion").get(null);
                Object objInvoke = obj2.getClass().getMethod("isSessionOn", new Class[0]).invoke(obj2, new Object[0]);
                if (Boolean.TRUE.equals(objInvoke.getClass().getMethod("getValue", new Class[0]).invoke(objInvoke, new Object[0]))) {
                    Log.i(TAG, "Voice/Settings updated while session is ON -> reconnecting GeminiLiveWebSocket with " + getSelectedVoice(applicationContext));
                    Intent intent = new Intent(applicationContext, cls);
                    intent.setAction("com.jarvis.assistant.STOP_ALL");
                    applicationContext.startService(intent);
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: com.jarvis.assistant.voice.VoiceGenderHelper.1
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                Intent intent2 = new Intent(applicationContext, (Class<?>) cls);
                                intent2.setAction("com.jarvis.assistant.START_CONVERSATION");
                                if (Build.VERSION.SDK_INT >= 26) {
                                    applicationContext.startForegroundService(intent2);
                                } else {
                                    applicationContext.startService(intent2);
                                }
                            } catch (Throwable th2) {
                                Log.e(VoiceGenderHelper.TAG, "Delayed restart failed", th2);
                            }
                        }
                    }, 480L);
                }
            } catch (Throwable th2) {
                Log.w(TAG, "reconnectIfSessionActive skipped: " + th2.getMessage());
            }
        }
    }
}
