package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.view.KeyEvent;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class YunayFeaturesHelper {
    private static final String PREFS_REMINDERS = "yunay_reminders";
    private static final String PREFS_USAGE = "yunay_usage_meter";
    private static final String TAG = "YunayFeaturesHelper";
    private static boolean torchOn = false;

    private YunayFeaturesHelper() {
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("type", "OBJECT");
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("action", strProp("One of: flashlight_on, flashlight_off, set_alarm, set_timer, music_play_pause, music_next, music_prev, add_reminder"));
                jSONObject2.put("hour", intProp("Hour (0-23) for alarm"));
                jSONObject2.put("minute", intProp("Minute (0-59) for alarm"));
                jSONObject2.put("seconds", intProp("Duration in seconds for timer"));
                jSONObject2.put("label", strProp("Alarm/timer/reminder label"));
                jSONObject.put("properties", jSONObject2);
                jSONObject.put("required", new JSONArray().put("action"));
                jSONArray.put(makeDecl("device_utility_action", "Control device flashlight, set an alarm or countdown timer, control music playback (play/pause/next/prev), or save a reminder.", jSONObject));
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations error", th);
            }
        }
    }

    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        String strOptString;
        if (context == null || str == null || jSONObject2 == null || !"device_utility_action".equals(str)) {
            return false;
        }
        if (jSONObject == null) {
            strOptString = "";
        } else {
            try {
                strOptString = jSONObject.optString("action", "");
            } catch (Throwable th) {
                try {
                    jSONObject2.put("success", false);
                    jSONObject2.put("message", "Error: " + th.getMessage());
                } catch (Throwable th2) {
                }
                return true;
            }
        }
        JSONObject jSONObjectExecuteUtilityAction = executeUtilityAction(context, strOptString, jSONObject);
        jSONObject2.put("success", jSONObjectExecuteUtilityAction.optBoolean("success", false));
        jSONObject2.put("message", jSONObjectExecuteUtilityAction.optString("message", ""));
        return true;
    }

    public static JSONObject executeUtilityAction(Context context, String str, JSONObject jSONObject) throws Exception {
        String str2;
        int i;
        JSONObject jSONObject2 = new JSONObject();
        String lowerCase = str == null ? "" : str.trim().toLowerCase(Locale.US);
        if ("flashlight_on".equals(lowerCase) || "flashlight_off".equals(lowerCase)) {
            boolean zEquals = "flashlight_on".equals(lowerCase);
            boolean flashlight = setFlashlight(context, zEquals);
            jSONObject2.put("success", flashlight);
            if (flashlight) {
                str2 = zEquals ? "Flashlight ON ho gayi." : "Flashlight OFF ho gayi.";
            } else {
                str2 = "Flashlight available nahi hai.";
            }
            jSONObject2.put("message", str2);
            return jSONObject2;
        }
        if ("set_alarm".equals(lowerCase)) {
            int iOptInt = jSONObject != null ? jSONObject.optInt("hour", 7) : 7;
            int iOptInt2 = jSONObject != null ? jSONObject.optInt("minute", 0) : 0;
            String strOptString = jSONObject != null ? jSONObject.optString("label", "Yunay Alarm") : "Yunay Alarm";
            context.startActivity(new Intent("android.intent.action.SET_ALARM").putExtra("android.intent.extra.alarm.HOUR", iOptInt).putExtra("android.intent.extra.alarm.MINUTES", iOptInt2).putExtra("android.intent.extra.alarm.MESSAGE", strOptString).putExtra("android.intent.extra.alarm.SKIP_UI", true).addFlags(268435456));
            jSONObject2.put("success", true);
            jSONObject2.put("message", String.format(Locale.US, "Alarm set: %02d:%02d (%s)", Integer.valueOf(iOptInt), Integer.valueOf(iOptInt2), strOptString));
            return jSONObject2;
        }
        if ("set_timer".equals(lowerCase)) {
            int iOptInt3 = jSONObject != null ? jSONObject.optInt("seconds", 60) : 60;
            context.startActivity(new Intent("android.intent.action.SET_TIMER").putExtra("android.intent.extra.alarm.LENGTH", Math.max(1, iOptInt3)).putExtra("android.intent.extra.alarm.MESSAGE", jSONObject != null ? jSONObject.optString("label", "Yunay Timer") : "Yunay Timer").putExtra("android.intent.extra.alarm.SKIP_UI", true).addFlags(268435456));
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Timer set for " + iOptInt3 + " seconds.");
            return jSONObject2;
        }
        if ("music_play_pause".equals(lowerCase) || "music_next".equals(lowerCase) || "music_prev".equals(lowerCase)) {
            if ("music_next".equals(lowerCase)) {
                i = 87;
            } else {
                i = "music_prev".equals(lowerCase) ? 88 : 85;
            }
            sendMediaKey(context, i);
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Music control executed: " + lowerCase);
            return jSONObject2;
        }
        if ("add_reminder".equals(lowerCase)) {
            String strOptString2 = jSONObject != null ? jSONObject.optString("label", "Reminder") : "Reminder";
            addReminder(context, strOptString2);
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Reminder saved: " + strOptString2);
            return jSONObject2;
        }
        jSONObject2.put("success", false);
        jSONObject2.put("message", "Unknown utility action: " + lowerCase);
        return jSONObject2;
    }

    public static boolean setFlashlight(Context context, boolean z) {
        CameraManager cameraManager;
        try {
            if (Build.VERSION.SDK_INT >= 23 && (cameraManager = (CameraManager) context.getSystemService("camera")) != null) {
                String[] cameraIdList = cameraManager.getCameraIdList();
                for (int i = 0; i < cameraIdList.length; i++) {
                    Boolean bool = (Boolean) cameraManager.getCameraCharacteristics(cameraIdList[i]).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (bool != null && bool.booleanValue()) {
                        cameraManager.setTorchMode(cameraIdList[i], z);
                        torchOn = z;
                        return true;
                    }
                }
                return false;
            }
            return false;
        } catch (Throwable th) {
            Log.w(TAG, "setFlashlight error", th);
        }
    }

    private static void sendMediaKey(Context context, int i) {
        AudioManager audioManager = (AudioManager) context.getSystemService("audio");
        if (audioManager != null) {
            long jUptimeMillis = SystemClock.uptimeMillis();
            audioManager.dispatchMediaKeyEvent(new KeyEvent(jUptimeMillis, jUptimeMillis, 0, i, 0));
            audioManager.dispatchMediaKeyEvent(new KeyEvent(jUptimeMillis, jUptimeMillis, 1, i, 0));
        }
    }

    public static void addReminder(Context context, String str) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS_REMINDERS, 0);
        try {
            JSONArray jSONArray = new JSONArray(sharedPreferences.getString("items", "[]"));
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("text", str);
            jSONObject.put("createdAt", System.currentTimeMillis());
            jSONArray.put(jSONObject);
            sharedPreferences.edit().putString("items", jSONArray.toString()).apply();
        } catch (Throwable th) {
        }
    }

    public static String emergencyStopAll(Context context) {
        try {
            Intent intent = new Intent();
            intent.setClassName(context.getPackageName(), "com.jarvis.assistant.background.JarvisConversationService");
            intent.setAction("STOP_ALL");
            context.startService(intent);
        } catch (Throwable th) {
        }
        try {
            if (torchOn) {
                setFlashlight(context, false);
                return "{\"ok\":true,\"message\":\"Emergency Stop: Sab active actions aur voice session rok diye gaye.\"}";
            }
            return "{\"ok\":true,\"message\":\"Emergency Stop: Sab active actions aur voice session rok diye gaye.\"}";
        } catch (Throwable th2) {
            return "{\"ok\":true,\"message\":\"Emergency Stop: Sab active actions aur voice session rok diye gaye.\"}";
        }
    }

    public static void recordUsageSeconds(Context context, int i, int i2) {
        if (context != null) {
            SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS_USAGE, 0);
            long j = sharedPreferences.getLong("total_sec", 0L) + ((long) Math.max(0, i));
            sharedPreferences.edit().putLong("total_sec", j).putLong("total_tokens", sharedPreferences.getLong("total_tokens", 0L) + ((long) Math.max(0, i2))).apply();
        }
    }

    public static String getUsageMeterJson(Context context) {
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS_USAGE, 0);
            long j = sharedPreferences.getLong("total_sec", 0L);
            long j2 = sharedPreferences.getLong("total_tokens", 0L);
            double d = (j2 / 1000000.0d) * 0.35d;
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("totalMinutes", Math.round((j / 60.0d) * 10.0d) / 10.0d);
            jSONObject.put("totalTokens", j2);
            jSONObject.put("estUsd", Math.round(10000.0d * d) / 10000.0d);
            jSONObject.put("estInr", Math.round(100.0d * (84.0d * d)) / 100.0d);
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"totalMinutes\":0,\"totalTokens\":0,\"estUsd\":0,\"estInr\":0}";
        }
    }

    /* JADX WARN: Code duplicated, block: B:6:0x000d  */
    public static String exportEncryptedMemories(Context context, String str) {
        String strTrim;
        File[] fileArrListFiles;
        if (str != null) {
            try {
                if (str.trim().isEmpty()) {
                    strTrim = "yunay_default_backup_key";
                } else {
                    strTrim = str.trim();
                }
            } catch (Throwable th) {
                return "{\"ok\":false,\"message\":\"Export failed: " + th.getMessage() + "\"}";
            }
        } else {
            strTrim = "yunay_default_backup_key";
        }
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("exportedAt", System.currentTimeMillis());
        jSONObject.put("reminders", context.getSharedPreferences(PREFS_REMINDERS, 0).getString("items", "[]"));
        File file = new File(context.getApplicationInfo().dataDir, "shared_prefs");
        JSONObject jSONObject2 = new JSONObject();
        if (file.exists() && file.isDirectory() && (fileArrListFiles = file.listFiles()) != null) {
            for (int i = 0; i < fileArrListFiles.length; i++) {
                String name = fileArrListFiles[i].getName();
                if ((name.contains("memory") || name.contains("jarvis") || name.contains("yunay")) && !name.contains("secure")) {
                    jSONObject2.put(name, readFileUtf8(fileArrListFiles[i]));
                }
            }
        }
        jSONObject.put("prefs", jSONObject2);
        byte[] bArrEncryptWithPass = encryptWithPass(jSONObject.toString().getBytes(StandardCharsets.UTF_8), strTrim);
        File externalStoragePublicDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!externalStoragePublicDirectory.exists()) {
            externalStoragePublicDirectory.mkdirs();
        }
        File file2 = new File(externalStoragePublicDirectory, "Yunay_Memory_Backup.ymem");
        FileOutputStream fileOutputStream = new FileOutputStream(file2);
        fileOutputStream.write(bArrEncryptWithPass);
        fileOutputStream.close();
        return "{\"ok\":true,\"path\":\"" + file2.getAbsolutePath() + "\",\"message\":\"Encrypted memory backup saved: Yunay_Memory_Backup.ymem\"}";
    }

    /* JADX WARN: Code duplicated, block: B:6:0x000d  */
    public static String importEncryptedMemories(Context context, String str) {
        String strTrim;
        int i;
        int i2 = 0;
        if (str != null) {
            try {
                if (str.trim().isEmpty()) {
                    strTrim = "yunay_default_backup_key";
                } else {
                    strTrim = str.trim();
                }
            } catch (Throwable th) {
                return "{\"ok\":false,\"message\":\"Import failed (wrong key or corrupt file): " + th.getMessage() + "\"}";
            }
        } else {
            strTrim = "yunay_default_backup_key";
        }
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Yunay_Memory_Backup.ymem");
        if (!file.exists()) {
            return "{\"ok\":false,\"message\":\"Download folder me Yunay_Memory_Backup.ymem nahi mili.\"}";
        }
        JSONObject jSONObject = new JSONObject(new String(decryptWithPass(readAllBytes(new FileInputStream(file)), strTrim), StandardCharsets.UTF_8));
        if (jSONObject.has("reminders")) {
            context.getSharedPreferences(PREFS_REMINDERS, 0).edit().putString("items", jSONObject.getString("reminders")).apply();
        }
        JSONObject jSONObjectOptJSONObject = jSONObject.optJSONObject("prefs");
        if (jSONObjectOptJSONObject != null) {
            File file2 = new File(context.getApplicationInfo().dataDir, "shared_prefs");
            if (!file2.exists()) {
                file2.mkdirs();
            }
            Iterator<String> itKeys = jSONObjectOptJSONObject.keys();
            while (itKeys.hasNext()) {
                String next = itKeys.next();
                if (next != null && !next.contains("/") && !next.contains("..") && !next.contains("secure") && next.endsWith(".xml")) {
                    String strOptString = jSONObjectOptJSONObject.optString(next, "");
                    if (strOptString.isEmpty()) {
                        i = i2;
                    } else {
                        FileOutputStream fileOutputStream = new FileOutputStream(new File(file2, next));
                        fileOutputStream.write(strOptString.getBytes(StandardCharsets.UTF_8));
                        fileOutputStream.close();
                        i = i2 + 1;
                    }
                    i2 = i;
                }
            }
        }
        return "{\"ok\":true,\"restoredFiles\":" + i2 + ",\"message\":\"Encrypted memory backup (" + i2 + " files + reminders) restore ho gaya!\"}";
    }

    private static byte[] encryptWithPass(byte[] bArr, String str) throws Exception {
        SecretKeySpec secretKeySpec = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(str.getBytes(StandardCharsets.UTF_8)), "AES");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(1, secretKeySpec);
        byte[] iv = cipher.getIV();
        byte[] bArrDoFinal = cipher.doFinal(bArr);
        byte[] bArr2 = new byte[iv.length + bArrDoFinal.length];
        System.arraycopy(iv, 0, bArr2, 0, iv.length);
        System.arraycopy(bArrDoFinal, 0, bArr2, iv.length, bArrDoFinal.length);
        return Base64.encode(bArr2, 2);
    }

    private static byte[] decryptWithPass(byte[] bArr, String str) throws Exception {
        byte[] bArrDecode = Base64.decode(bArr, 0);
        SecretKeySpec secretKeySpec = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(str.getBytes(StandardCharsets.UTF_8)), "AES");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(2, secretKeySpec, new GCMParameterSpec(128, bArrDecode, 0, 12));
        return cipher.doFinal(bArrDecode, 12, bArrDecode.length - 12);
    }

    private static String readFileUtf8(File file) throws Exception {
        return new String(readAllBytes(new FileInputStream(file)), StandardCharsets.UTF_8);
    }

    private static byte[] readAllBytes(FileInputStream fileInputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[4096];
            while (true) {
                int i = fileInputStream.read(bArr);
                if (i == -1) {
                    return byteArrayOutputStream.toByteArray();
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
        } finally {
            fileInputStream.close();
        }
    }

    private static JSONObject makeDecl(String str, String str2, JSONObject jSONObject) throws Exception {
        JSONObject jSONObject2 = new JSONObject();
        jSONObject2.put("name", str);
        jSONObject2.put("description", str2);
        jSONObject2.put("parameters", jSONObject);
        return jSONObject2;
    }

    private static JSONObject strProp(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("type", "STRING");
        jSONObject.put("description", str);
        return jSONObject;
    }

    private static JSONObject intProp(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("type", "INTEGER");
        jSONObject.put("description", str);
        return jSONObject;
    }
}
