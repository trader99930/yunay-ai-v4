package com.jarvis.assistant.voice;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.util.Log;
import java.lang.reflect.Field;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class InternalAudioCaptureHelper {
    private static final String TAG = "InternalAudioCapture";
    private static volatile MediaProjection activeProjection;
    private static volatile AudioRecord audioRecord;
    private static volatile Thread captureThread;
    private static volatile boolean capturing = false;

    private InternalAudioCaptureHelper() {
    }

    public static void setMediaProjection(MediaProjection mediaProjection) {
        activeProjection = mediaProjection;
    }

    public static void clearMediaProjection() {
        stopCapture();
        activeProjection = null;
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("enable", new JSONObject().put("type", "BOOLEAN").put("description", "true to start listening to phone video/media audio, false to stop"));
                jSONArray.put(new JSONObject().put("name", "listen_video_audio").put("description", "Listen to internal phone video/media audio (YouTube, Reels, etc.) when Screen Share/MediaProjection is active.").put("parameters", new JSONObject().put("type", "OBJECT").put("properties", jSONObject).put("required", new JSONArray().put("enable"))));
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations error", th);
            }
        }
    }

    /* JADX WARN: Code duplicated, block: B:10:0x0019  */
    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        boolean z;
        if (!"listen_video_audio".equals(str) || jSONObject2 == null) {
            return false;
        }
        if (jSONObject != null) {
            try {
                z = jSONObject.optBoolean("enable", true);
            } catch (Throwable th) {
                try {
                    jSONObject2.put("success", false);
                    jSONObject2.put("message", "Video audio error: " + th.getMessage());
                    return true;
                } catch (Throwable th2) {
                    return true;
                }
            }
        }
        if (!z) {
            stopCapture();
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Video internal audio sunna band kar diya hai.");
            return true;
        }
        JSONObject jSONObjectStartCapture = startCapture(context);
        jSONObject2.put("success", jSONObjectStartCapture.optBoolean("success", false));
        jSONObject2.put("message", jSONObjectStartCapture.optString("message", ""));
        return true;
    }

    public static JSONObject startCapture(Context context) throws Exception {
        JSONObject jSONObject = new JSONObject();
        if (Build.VERSION.SDK_INT < 29) {
            return jSONObject.put("success", false).put("message", "Internal video audio capture ke liye Android 10+ chahiye.");
        }
        if (activeProjection == null) {
            return jSONObject.put("success", false).put("message", "Pehle Screen Vision / Screen Share permission ON karein.");
        }
        if (capturing) {
            return jSONObject.put("success", true).put("message", "Video internal audio pehle se sun rahi hoon.");
        }
        AudioPlaybackCaptureConfiguration audioPlaybackCaptureConfigurationBuild = new AudioPlaybackCaptureConfiguration.Builder(activeProjection).addMatchingUsage(1).addMatchingUsage(14).addMatchingUsage(0).build();
        AudioFormat audioFormatBuild = new AudioFormat.Builder().setEncoding(2).setSampleRate(16000).setChannelMask(16).build();
        final AudioRecord audioRecordBuild = new AudioRecord.Builder().setAudioFormat(audioFormatBuild).setBufferSizeInBytes(Math.max(AudioRecord.getMinBufferSize(16000, 16, 2) * 2, 4096)).setAudioPlaybackCaptureConfig(audioPlaybackCaptureConfigurationBuild).build();
        if (audioRecordBuild.getState() != 1) {
            audioRecordBuild.release();
            return jSONObject.put("success", false).put("message", "AudioRecord initialize nahi ho paya.");
        }
        audioRecord = audioRecordBuild;
        capturing = true;
        audioRecordBuild.startRecording();
        captureThread = new Thread(new Runnable() { // from class: com.jarvis.assistant.voice.InternalAudioCaptureHelper.1
            @Override // java.lang.Runnable
            public void run() {
                byte[] bArr = new byte[2048];
                while (InternalAudioCaptureHelper.capturing) {
                    try {
                        int i = audioRecordBuild.read(bArr, 0, bArr.length);
                        if (i > 0) {
                            byte[] bArr2 = new byte[i];
                            System.arraycopy(bArr, 0, bArr2, 0, i);
                            InternalAudioCaptureHelper.sendToGeminiLive(bArr2);
                        }
                    } catch (Throwable th) {
                        Log.w(InternalAudioCaptureHelper.TAG, "Capture loop error: " + th.getMessage());
                        return;
                    }
                }
            }
        }, "YunayInternalAudio");
        captureThread.start();
        return jSONObject.put("success", true).put("message", "Haan, ab main phone par chal rahe video ki internal audio bhi sun rahi hoon.");
    }

    public static void stopCapture() {
        capturing = false;
        try {
            if (audioRecord != null) {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
            }
        } catch (Throwable th) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void sendToGeminiLive(byte[] bArr) {
        try {
            Class<?> cls = Class.forName("com.jarvis.assistant.background.JarvisConversationService");
            Field declaredField = cls.getDeclaredField("activeInstance");
            declaredField.setAccessible(true);
            Object obj = declaredField.get(null);
            if (obj != null) {
                Field declaredField2 = cls.getDeclaredField("liveWebSocket");
                declaredField2.setAccessible(true);
                Object obj2 = declaredField2.get(obj);
                if (obj2 != null) {
                    obj2.getClass().getMethod("sendAudioChunk", byte[].class).invoke(obj2, bArr);
                }
            }
        } catch (Throwable th) {
        }
    }
}
