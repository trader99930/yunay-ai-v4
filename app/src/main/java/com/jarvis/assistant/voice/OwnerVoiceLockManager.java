package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioRecord;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.util.Log;
import com.jarvis.assistant.network.GeminiLiveWebSocket;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor;
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class OwnerVoiceLockManager {
    private static final int ENROLL_FAILED = 4;
    private static final int ENROLL_IDLE = 0;
    private static final int ENROLL_PROCESSING = 2;
    private static final int ENROLL_RECORDING = 1;
    private static final int ENROLL_SUCCESS = 3;
    private static final String KEY_EMBEDDINGS = "owner_embeddings_v2";
    private static final String KEY_LOCK_ENABLED = "voice_lock_enabled_v2";
    private static final String KEY_THRESHOLD = "match_threshold_v2";
    private static final String MODEL_ASSET_NAME = "voice_sv.onnx";
    private static final String PREFS_NAME = "yunay_voice_lock_prefs";
    private static final int PRE_ROLL_MAX_CHUNKS = 12;
    private static final int RECHECK_OTHER_SAMPLES = 11200;
    private static final int SAMPLE_RATE = 16000;
    private static final int SHORT_PHRASE_MIN_SAMPLES = 4000;
    private static final int STATE_OWNER_VERIFIED = 1;
    private static final int STATE_REJECTED_OTHER = 2;
    private static final int STATE_UNKNOWN = 0;
    private static final String TAG = "OwnerVoiceLock";
    private static final int VERIFY_MAX_SAMPLES = 16000;
    private static final int VERIFY_MIN_SAMPLES = 7200;
    private static Context appContext;
    private static SpeakerEmbeddingExtractor extractor;
    private static volatile boolean engineInitialized = false;
    private static volatile boolean engineInitializing = false;
    private static volatile String engineError = "";
    private static int embeddingDim = 0;
    private static final Object LOCK = new Object();
    private static final List<float[]> ownerEmbeddings = new ArrayList();
    private static volatile boolean voiceLockEnabled = false;
    private static volatile boolean friendModeEnabled = false;
    private static volatile float matchThreshold = 0.36f;
    private static int currentSpeakerState = 0;
    private static long lastOwnerSpeechMs = 0;
    private static long lastOtherSpeechMs = 0;
    private static long lastPendingVoicedMs = 0;
    private static volatile long lastAudioHookMs = 0;
    private static volatile float lastMatchScore = -1.0f;
    private static volatile String lastVerifyResult = "IDLE";
    private static volatile long lastVoiceCmdMs = 0;
    private static float adaptiveNoiseFloor = 0.02f;
    private static final ArrayList<byte[]> preSpeechRing = new ArrayList<>();
    private static final ArrayList<byte[]> pendingChunks = new ArrayList<>();
    private static final FloatBufferList pendingSamples = new FloatBufferList(32000);
    private static final FloatBufferList recheckOtherSamples = new FloatBufferList(24000);
    private static final FloatBufferList friendRecentSamples = new FloatBufferList(24000);
    private static int pendingVoicedSamples = 0;
    private static volatile int enrollState = 0;
    private static volatile int enrollProgress = 0;
    private static volatile String enrollMessage = "";
    private static final FloatBufferList enrollVoicedSamples = new FloatBufferList(160000);
    private static final FloatBufferList enrollAllSamples = new FloatBufferList(160000);
    private static volatile boolean enrollStopRequested = false;

    private OwnerVoiceLockManager() {
    }

    public static void initAsync(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
            loadSavedSettings();
            if (!engineInitialized && !engineInitializing) {
                engineInitializing = true;
                Thread thread = new Thread(new Runnable() { // from class: com.jarvis.assistant.voice.OwnerVoiceLockManager.1
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            try {
                                System.loadLibrary("sherpa-onnx-jni");
                                SpeakerEmbeddingExtractor speakerEmbeddingExtractor = new SpeakerEmbeddingExtractor(OwnerVoiceLockManager.appContext.getAssets(), new SpeakerEmbeddingExtractorConfig(OwnerVoiceLockManager.MODEL_ASSET_NAME, 2, false, "cpu"));
                                int iDim = speakerEmbeddingExtractor.dim();
                                synchronized (OwnerVoiceLockManager.LOCK) {
                                    SpeakerEmbeddingExtractor unused = OwnerVoiceLockManager.extractor = speakerEmbeddingExtractor;
                                    int unused2 = OwnerVoiceLockManager.embeddingDim = iDim;
                                    boolean unused3 = OwnerVoiceLockManager.engineInitialized = true;
                                    String unused4 = OwnerVoiceLockManager.engineError = "";
                                }
                                Log.i(OwnerVoiceLockManager.TAG, "Sherpa-ONNX Voice Lock initialized! dim=" + iDim);
                                boolean unused5 = OwnerVoiceLockManager.engineInitializing = false;
                            } catch (Throwable th) {
                                String unused6 = OwnerVoiceLockManager.engineError = th.getClass().getSimpleName() + ": " + th.getMessage();
                                Log.e(OwnerVoiceLockManager.TAG, "Failed to init Sherpa-ONNX Voice Lock", th);
                                boolean unused7 = OwnerVoiceLockManager.engineInitializing = false;
                            }
                        } catch (Throwable th2) {
                            boolean unused8 = OwnerVoiceLockManager.engineInitializing = false;
                            throw th2;
                        }
                    }
                }, "YunayVoiceLockInit");
                thread.setDaemon(true);
                thread.start();
            }
        }
    }

    private static void ensureInit(Context context) {
        if (appContext == null && context != null) {
            appContext = context.getApplicationContext();
            loadSavedSettings();
        }
        if (!engineInitialized && !engineInitializing && appContext != null) {
            initAsync(appContext);
        }
    }

    private static void loadSavedSettings() {
        if (appContext != null) {
            try {
                SharedPreferences sharedPreferences = appContext.getSharedPreferences(PREFS_NAME, 0);
                synchronized (LOCK) {
                    try {
                        voiceLockEnabled = sharedPreferences.getBoolean(KEY_LOCK_ENABLED, false);
                        matchThreshold = sharedPreferences.getFloat(KEY_THRESHOLD, 0.36f);
                        friendModeEnabled = false;
                        ownerEmbeddings.clear();
                        String string = sharedPreferences.getString(KEY_EMBEDDINGS, "");
                        if (string != null && !string.isEmpty()) {
                            JSONArray jSONArray = new JSONArray(string);
                            for (int i = 0; i < jSONArray.length(); i++) {
                                JSONArray jSONArray2 = jSONArray.getJSONArray(i);
                                float[] fArr = new float[jSONArray2.length()];
                                for (int i2 = 0; i2 < jSONArray2.length(); i2++) {
                                    fArr[i2] = (float) jSONArray2.getDouble(i2);
                                }
                                if (fArr.length > 0) {
                                    normalizeL2(fArr);
                                    ownerEmbeddings.add(fArr);
                                }
                            }
                        }
                    } catch (Throwable th) {
                        throw th;
                    }
                }
            } catch (Throwable th2) {
                Log.e(TAG, "Error loading voice settings", th2);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void saveEmbeddingsToPrefs() {
        if (appContext != null) {
            try {
                JSONArray jSONArray = new JSONArray();
                synchronized (LOCK) {
                    for (float[] fArr : ownerEmbeddings) {
                        JSONArray jSONArray2 = new JSONArray();
                        for (float f : fArr) {
                            jSONArray2.put(f);
                        }
                        jSONArray.put(jSONArray2);
                    }
                }
                appContext.getSharedPreferences(PREFS_NAME, 0).edit().putString(KEY_EMBEDDINGS, jSONArray.toString()).putBoolean(KEY_LOCK_ENABLED, voiceLockEnabled).putFloat(KEY_THRESHOLD, matchThreshold).apply();
            } catch (Throwable th) {
                Log.e(TAG, "Error saving voice embeddings", th);
            }
        }
    }

    public static void resetTurnState() {
        synchronized (LOCK) {
            currentSpeakerState = 0;
            pendingChunks.clear();
            pendingSamples.clear();
            pendingVoicedSamples = 0;
            recheckOtherSamples.clear();
            preSpeechRing.clear();
        }
    }

    /* JADX WARN: Code duplicated, block: B:106:0x0244  */
    /* JADX WARN: Code duplicated, block: B:112:0x0256  */
    public static int processIncomingAudioInt(GeminiLiveWebSocket geminiLiveWebSocket, byte[] bArr, float f, float f2) {
        boolean z;
        boolean z2;
        boolean z3;
        boolean z4;
        ArrayList arrayList;
        int i;
        int i2 = 2;
        boolean z5 = true;
        long jCurrentTimeMillis = System.currentTimeMillis();
        lastAudioHookMs = jCurrentTimeMillis;
        if (bArr == null || bArr.length < 2) {
            return 1;
        }
        if (enrollState == 1) {
            feedEnrollmentChunk(bArr, bArr.length);
            return 0;
        }
        synchronized (LOCK) {
            z = !ownerEmbeddings.isEmpty();
        }
        if (!voiceLockEnabled || !z || !engineInitialized) {
            if (geminiLiveWebSocket == null) {
                return 1;
            }
            geminiLiveWebSocket.sendAudioChunk(bArr);
            return 1;
        }
        if (friendModeEnabled) {
            appendPcmToRingBuffer(friendRecentSamples, bArr, 19200);
            if (geminiLiveWebSocket == null) {
                return 1;
            }
            geminiLiveWebSocket.sendAudioChunk(bArr);
            return 1;
        }
        if (f < 0.06f) {
            adaptiveNoiseFloor = Math.max(0.012f, Math.min(0.055f, (adaptiveNoiseFloor * 0.96f) + (f * 0.04f)));
        }
        boolean z6 = f > Math.max(0.05f, Math.max(adaptiveNoiseFloor, Math.min(0.06f, f2)) * 1.65f);
        ArrayList arrayList2 = null;
        synchronized (LOCK) {
            if (currentSpeakerState == 1) {
                if (z6) {
                    lastOwnerSpeechMs = jCurrentTimeMillis;
                }
                if (jCurrentTimeMillis - lastOwnerSpeechMs > 2000) {
                    currentSpeakerState = 0;
                    preSpeechRing.clear();
                    pushPreRollLocked(bArr);
                    return 0;
                }
                i2 = 1;
                z3 = false;
                z4 = true;
            } else if (currentSpeakerState == 2) {
                if (z6) {
                    lastOtherSpeechMs = jCurrentTimeMillis;
                    appendPcmToBuffer(recheckOtherSamples, bArr);
                    if (recheckOtherSamples.size() >= RECHECK_OTHER_SAMPLES) {
                        float fComputeOwnerSimilarityLocked = computeOwnerSimilarityLocked(recheckOtherSamples.toArrayAndClear());
                        lastMatchScore = fComputeOwnerSimilarityLocked;
                        if (fComputeOwnerSimilarityLocked >= matchThreshold) {
                            currentSpeakerState = 1;
                            lastOwnerSpeechMs = jCurrentTimeMillis;
                            lastVerifyResult = "OWNER_MATCH";
                            i = 2;
                        } else {
                            lastVerifyResult = "BLOCKED_OTHER";
                            i = 0;
                            z5 = false;
                        }
                        i2 = i;
                        z3 = false;
                        z4 = z5;
                    } else {
                        i2 = 0;
                        z3 = false;
                        z4 = false;
                    }
                } else if (jCurrentTimeMillis - lastOtherSpeechMs > 550) {
                    currentSpeakerState = 0;
                    recheckOtherSamples.clear();
                    lastVerifyResult = "IDLE";
                    i2 = 0;
                    z3 = false;
                    z4 = false;
                } else {
                    i2 = 0;
                    z3 = false;
                    z4 = false;
                }
            } else if (z6) {
                if (pendingChunks.isEmpty()) {
                    for (byte[] bArr2 : preSpeechRing) {
                        pendingChunks.add(bArr2);
                        appendPcmToBuffer(pendingSamples, bArr2);
                    }
                    preSpeechRing.clear();
                    pendingVoicedSamples = 0;
                }
                byte[] bArr3 = new byte[bArr.length];
                System.arraycopy(bArr, 0, bArr3, 0, bArr.length);
                pendingChunks.add(bArr3);
                appendPcmToBuffer(pendingSamples, bArr3);
                pendingVoicedSamples += bArr.length / 2;
                lastPendingVoicedMs = jCurrentTimeMillis;
                if (pendingVoicedSamples < VERIFY_MIN_SAMPLES) {
                    i2 = 0;
                    arrayList = null;
                } else {
                    float fComputeOwnerSimilarityLocked2 = computeOwnerSimilarityLocked(pendingSamples.toArray());
                    lastMatchScore = fComputeOwnerSimilarityLocked2;
                    if (fComputeOwnerSimilarityLocked2 >= matchThreshold) {
                        currentSpeakerState = 1;
                        lastOwnerSpeechMs = jCurrentTimeMillis;
                        lastVerifyResult = "OWNER_MATCH";
                        arrayList = new ArrayList(pendingChunks);
                        pendingChunks.clear();
                        pendingSamples.clear();
                        pendingVoicedSamples = 0;
                    } else if (pendingSamples.size() < 16000) {
                        i2 = 0;
                        arrayList = null;
                    } else {
                        currentSpeakerState = 2;
                        lastOtherSpeechMs = jCurrentTimeMillis;
                        lastVerifyResult = "BLOCKED_OTHER";
                        pendingChunks.clear();
                        pendingSamples.clear();
                        pendingVoicedSamples = 0;
                        recheckOtherSamples.clear();
                        i2 = 0;
                        arrayList = null;
                    }
                }
                z3 = false;
                z4 = false;
                arrayList2 = arrayList;
            } else if (pendingChunks.isEmpty()) {
                pushPreRollLocked(bArr);
                i2 = 0;
                z3 = false;
                z4 = false;
            } else if (jCurrentTimeMillis - lastPendingVoicedMs <= 320) {
                byte[] bArr4 = new byte[bArr.length];
                System.arraycopy(bArr, 0, bArr4, 0, bArr.length);
                pendingChunks.add(bArr4);
                appendPcmToBuffer(pendingSamples, bArr4);
                i2 = 0;
                z3 = false;
                z4 = false;
            } else {
                if (pendingVoicedSamples >= SHORT_PHRASE_MIN_SAMPLES) {
                    float fComputeOwnerSimilarityLocked3 = computeOwnerSimilarityLocked(pendingSamples.toArray());
                    lastMatchScore = fComputeOwnerSimilarityLocked3;
                    if (fComputeOwnerSimilarityLocked3 >= matchThreshold - 0.04f) {
                        lastVerifyResult = "OWNER_MATCH";
                        arrayList2 = new ArrayList(pendingChunks);
                        z2 = true;
                    } else {
                        lastVerifyResult = "BLOCKED_OTHER";
                        z2 = false;
                    }
                } else {
                    z2 = false;
                }
                pendingChunks.clear();
                pendingSamples.clear();
                pendingVoicedSamples = 0;
                currentSpeakerState = 0;
                pushPreRollLocked(bArr);
                i2 = 0;
                z3 = z2;
                z4 = false;
            }
            if (geminiLiveWebSocket != null) {
                if (arrayList2 != null) {
                    Iterator it = arrayList2.iterator();
                    while (it.hasNext()) {
                        geminiLiveWebSocket.sendAudioChunk((byte[]) it.next());
                    }
                }
                if (z4) {
                    geminiLiveWebSocket.sendAudioChunk(bArr);
                }
                if (z3) {
                    geminiLiveWebSocket.sendAudioStreamEnd();
                }
            }
            return i2;
        }
    }

    private static void pushPreRollLocked(byte[] bArr) {
        byte[] bArr2 = new byte[bArr.length];
        System.arraycopy(bArr, 0, bArr2, 0, bArr.length);
        preSpeechRing.add(bArr2);
        while (preSpeechRing.size() > PRE_ROLL_MAX_CHUNKS) {
            preSpeechRing.remove(0);
        }
    }

    /* JADX WARN: Code duplicated, block: B:69:0x0082 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    private static float computeOwnerSimilarityLocked(float[] fArr) throws Throwable {
        OnlineStream onlineStreamCreateStream;
        if (extractor == null || ownerEmbeddings.isEmpty() || fArr == null || fArr.length < 3200) {
            return 0.0f;
        }
        OnlineStream onlineStream = null;
        try {
            onlineStreamCreateStream = extractor.createStream();
            try {
                onlineStreamCreateStream.acceptWaveform(fArr, 16000);
                onlineStreamCreateStream.inputFinished();
                if (!extractor.isReady(onlineStreamCreateStream)) {
                    if (onlineStreamCreateStream != null) {
                        try {
                            onlineStreamCreateStream.release();
                        } catch (Throwable th) {
                        }
                    }
                    return 0.0f;
                }
                float[] fArrCompute = extractor.compute(onlineStreamCreateStream);
                if (fArrCompute == null || fArrCompute.length == 0) {
                    if (onlineStreamCreateStream != null) {
                        try {
                            onlineStreamCreateStream.release();
                        } catch (Throwable th2) {
                        }
                    }
                    return 0.0f;
                }
                normalizeL2(fArrCompute);
                float f = -1.0f;
                Iterator<float[]> it = ownerEmbeddings.iterator();
                while (it.hasNext()) {
                    float fDotProduct = dotProduct(fArrCompute, it.next());
                    if (fDotProduct <= f) {
                        fDotProduct = f;
                    }
                    f = fDotProduct;
                }
                if (onlineStreamCreateStream == null) {
                    return f;
                }
                try {
                    onlineStreamCreateStream.release();
                    return f;
                } catch (Throwable th3) {
                    return f;
                }
            } catch (Throwable th4) {
                th = th4;
                if (onlineStreamCreateStream != null) {
                    onlineStreamCreateStream.release();
                }
                throw th;
            }
        } catch (Throwable th5) {
            th = th5;
            onlineStreamCreateStream = null;
        }
    }

    /* JADX WARN: Code duplicated, block: B:29:0x0161  */
    public static int checkVoiceModeCommand(String str) {
        int i;
        if (str == null || str.trim().isEmpty()) {
            return 0;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        if (jCurrentTimeMillis - lastVoiceCmdMs < 2200) {
            return 0;
        }
        String strReplaceAll = str.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        if (!containsAny(strReplaceAll, new String[]{"sirf mujhse", "bas mujhse", "keval mujhse", "sirf meri awaz", "sirf meri aawaz", "meri hi awaz", "meri hi aawaz", "only talk to me", "talk only to me", "only my voice", "friend mode off", "friend mode band", "guest mode off", "guest mode band", "lock voice", "voice lock on", "allow only me", "friend se baat mat", "dost se baat mat", "dusro se baat mat", "kisi aur se baat mat", "kisi or se baat mat", "सिर्फ मुझसे", "बस मुझसे", "केवल मुझसे", "सिर्फ मेरी", "मेरी ही आवाज़", "मेरी ही आवाज", "फ्रेंड मोड ऑफ", "फ्रेंड मोड बंद", "गेस्ट मोड ऑफ", "गेस्ट मोड बंद", "वॉइस लॉक ऑन", "वॉइस लॉक चालू", "दोस्त से बात मत", "दूसरों से बात मत", "किसी और से बात मत"})) {
            if (!containsAny(strReplaceAll, new String[]{"mere friend se baat", "friend se baat", "friends se baat", "frd se baat", "mere dost se baat", "dost se baat", "dosto se baat", "doston se baat", "sabse baat", "sab se baat", "dusro se baat", "doosro se baat", "baki logo se baat", "baaki logo se baat", "other se baat", "talk to my friend", "talk to friend", "talk to everyone", "allow friend", "friend mode on", "guest mode on", "voice lock off", "unlock voice", "दोस्त से बात", "दोस्तों से बात", "फ्रेंड से बात", "मित्र से बात", "दूसरों से बात", "बाकी लोगों से", "सबसे बात", "सब से बात", "सभी से बात", "फ्रेंड मोड ऑन", "गेस्ट मोड ऑन", "फ्रेंड मोड चालू", "गेस्ट मोड चालू", "वॉइस लॉक बंद", "वॉइस लॉक ऑफ", "आवाज़ अनलॉक", "आवाज अनलॉक"})) {
                return 0;
            }
            synchronized (LOCK) {
                friendModeEnabled = true;
                friendRecentSamples.clear();
                lastVerifyResult = "FRIEND_MODE";
            }
            lastVoiceCmdMs = jCurrentTimeMillis;
            return 1;
        }
        synchronized (LOCK) {
            if (friendModeEnabled && !ownerEmbeddings.isEmpty() && friendRecentSamples.size() >= 6400) {
                float fComputeOwnerSimilarityLocked = computeOwnerSimilarityLocked(friendRecentSamples.toArray());
                if (fComputeOwnerSimilarityLocked > 0.0f && fComputeOwnerSimilarityLocked < 0.22f) {
                    Log.w(TAG, "Ignored lock-back attempt from non-owner (score=" + fComputeOwnerSimilarityLocked + ")");
                    i = -1;
                } else {
                    friendModeEnabled = false;
                    currentSpeakerState = 0;
                    lastVerifyResult = "OWNER_LOCKED";
                    lastVoiceCmdMs = jCurrentTimeMillis;
                    i = 2;
                }
            } else {
                friendModeEnabled = false;
                currentSpeakerState = 0;
                lastVerifyResult = "OWNER_LOCKED";
                lastVoiceCmdMs = jCurrentTimeMillis;
                i = 2;
            }
        }
        return i;
    }

    private static boolean containsAny(String str, String[] strArr) {
        for (String str2 : strArr) {
            if (str.contains(str2)) {
                return true;
            }
        }
        return false;
    }

    public static void startEnrollment(Context context) {
        ensureInit(context);
        if (enrollState != 1 && enrollState != 2) {
            enrollStopRequested = false;
            enrollVoicedSamples.clear();
            enrollAllSamples.clear();
            enrollProgress = 0;
            enrollMessage = "सुन रहे हैं... कृपया 6 सेकंड साफ़ आवाज़ में बोलें";
            enrollState = 1;
            Thread thread = new Thread(new Runnable() { // from class: com.jarvis.assistant.voice.OwnerVoiceLockManager.2
                /* JADX WARN: Code duplicated, block: B:306:0x02ec A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:308:0x02f1 A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:310:0x02f6 A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:312:0x02fb A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:318:0x004f A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:320:0x0054 A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:322:0x0059 A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:324:0x005e A[EXC_TOP_SPLITTER, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:420:? A[RETURN, SYNTHETIC] */
                /* JADX WARN: Code duplicated, block: B:440:? A[SYNTHETIC] */
                @Override // java.lang.Runnable
                public void run() throws Throwable {
                    Throwable th;
                    AutomaticGainControl automaticGainControl;
                    NoiseSuppressor noiseSuppressor;
                    AcousticEchoCanceler acousticEchoCanceler;
                    AudioRecord audioRecord;
                    Throwable th2;
                    AutomaticGainControl automaticGainControl2;
                    AcousticEchoCanceler acousticEchoCancelerCreate;
                    NoiseSuppressor noiseSuppressorCreate;
                    AutomaticGainControl automaticGainControlCreate;
                    AudioRecord audioRecord2 = null;
                    AudioRecord audioRecord3 = null;
                    AcousticEchoCanceler acousticEchoCanceler2 = null;
                    NoiseSuppressor noiseSuppressor2 = null;
                    AutomaticGainControl automaticGainControl3 = null;
                    try {
                        long jCurrentTimeMillis = System.currentTimeMillis();
                        while (!OwnerVoiceLockManager.engineInitialized && System.currentTimeMillis() - jCurrentTimeMillis < 4000) {
                            Thread.sleep(100L);
                        }
                        if (!OwnerVoiceLockManager.engineInitialized || OwnerVoiceLockManager.extractor == null) {
                            int unused = OwnerVoiceLockManager.enrollState = OwnerVoiceLockManager.ENROLL_FAILED;
                            String unused2 = OwnerVoiceLockManager.enrollMessage = "Voice engine load error: " + OwnerVoiceLockManager.engineError;
                            if (0 != 0) {
                                try {
                                    acousticEchoCanceler2.release();
                                } catch (Throwable th3) {
                                }
                            }
                            if (0 != 0) {
                                try {
                                    noiseSuppressor2.release();
                                } catch (Throwable th4) {
                                }
                            }
                            if (0 != 0) {
                                try {
                                    automaticGainControl3.release();
                                } catch (Throwable th5) {
                                }
                            }
                            if (0 != 0) {
                                try {
                                    audioRecord3.stop();
                                } catch (Throwable th6) {
                                }
                                try {
                                    audioRecord3.release();
                                    return;
                                } catch (Throwable th7) {
                                    return;
                                }
                            }
                            return;
                        }
                        long j = OwnerVoiceLockManager.lastAudioHookMs;
                        Thread.sleep(180L);
                        if (OwnerVoiceLockManager.lastAudioHookMs > j || System.currentTimeMillis() - OwnerVoiceLockManager.lastAudioHookMs < 180) {
                            long jCurrentTimeMillis2 = System.currentTimeMillis();
                            while (true) {
                                if (OwnerVoiceLockManager.enrollStopRequested || System.currentTimeMillis() - jCurrentTimeMillis2 >= 8000) {
                                    automaticGainControl = null;
                                    noiseSuppressor = null;
                                    acousticEchoCanceler = null;
                                    audioRecord = null;
                                    break;
                                }
                                Thread.sleep(80L);
                                if (OwnerVoiceLockManager.enrollVoicedSamples.size() >= 88000) {
                                    automaticGainControl = null;
                                    noiseSuppressor = null;
                                    acousticEchoCanceler = null;
                                    audioRecord = null;
                                    break;
                                }
                            }
                        } else {
                            AudioRecord audioRecord4 = new AudioRecord(7, 16000, 16, 2, Math.max(AudioRecord.getMinBufferSize(16000, 16, 2) * OwnerVoiceLockManager.ENROLL_FAILED, 32000));
                            try {
                                try {
                                    if (audioRecord4.getState() != 1) {
                                        int unused3 = OwnerVoiceLockManager.enrollState = OwnerVoiceLockManager.ENROLL_FAILED;
                                        String unused4 = OwnerVoiceLockManager.enrollMessage = "माइक शुरू नहीं हो सका। कृपया Mic Permission चेक करें।";
                                        if (0 != 0) {
                                            try {
                                                acousticEchoCanceler2.release();
                                            } catch (Throwable th8) {
                                            }
                                        }
                                        if (0 != 0) {
                                            try {
                                                noiseSuppressor2.release();
                                            } catch (Throwable th9) {
                                            }
                                        }
                                        if (0 != 0) {
                                            try {
                                                automaticGainControl3.release();
                                            } catch (Throwable th10) {
                                            }
                                        }
                                        if (audioRecord4 != null) {
                                            try {
                                                audioRecord4.stop();
                                            } catch (Throwable th11) {
                                            }
                                            try {
                                                audioRecord4.release();
                                                return;
                                            } catch (Throwable th12) {
                                                return;
                                            }
                                        }
                                        return;
                                    }
                                    int audioSessionId = audioRecord4.getAudioSessionId();
                                    try {
                                        if (AcousticEchoCanceler.isAvailable()) {
                                            acousticEchoCancelerCreate = AcousticEchoCanceler.create(audioSessionId);
                                            if (acousticEchoCancelerCreate != null) {
                                                try {
                                                    acousticEchoCancelerCreate.setEnabled(true);
                                                } catch (Throwable th13) {
                                                    th2 = th13;
                                                    automaticGainControl2 = null;
                                                    noiseSuppressor = null;
                                                    acousticEchoCanceler = acousticEchoCancelerCreate;
                                                    audioRecord = audioRecord4;
                                                    if (acousticEchoCanceler != null) {
                                                        try {
                                                            acousticEchoCanceler.release();
                                                        } catch (Throwable th14) {
                                                        }
                                                    }
                                                    if (noiseSuppressor != null) {
                                                        try {
                                                            noiseSuppressor.release();
                                                        } catch (Throwable th15) {
                                                        }
                                                    }
                                                    if (automaticGainControl2 != null) {
                                                        try {
                                                            automaticGainControl2.release();
                                                        } catch (Throwable th16) {
                                                        }
                                                    }
                                                    if (audioRecord != null) {
                                                        throw th2;
                                                    }
                                                    try {
                                                        audioRecord.stop();
                                                    } catch (Throwable th17) {
                                                    }
                                                    try {
                                                        audioRecord.release();
                                                        throw th2;
                                                    } catch (Throwable th18) {
                                                        throw th2;
                                                    }
                                                }
                                            }
                                        } else {
                                            acousticEchoCancelerCreate = null;
                                        }
                                        acousticEchoCanceler = acousticEchoCancelerCreate;
                                    } catch (Throwable th19) {
                                        acousticEchoCancelerCreate = null;
                                    }
                                    try {
                                        if (NoiseSuppressor.isAvailable()) {
                                            noiseSuppressorCreate = NoiseSuppressor.create(audioSessionId);
                                            if (noiseSuppressorCreate != null) {
                                                try {
                                                    noiseSuppressorCreate.setEnabled(true);
                                                } catch (Throwable th20) {
                                                    th2 = th20;
                                                    automaticGainControl2 = null;
                                                    noiseSuppressor = noiseSuppressorCreate;
                                                    audioRecord = audioRecord4;
                                                    if (acousticEchoCanceler != null) {
                                                        acousticEchoCanceler.release();
                                                    }
                                                    if (noiseSuppressor != null) {
                                                        noiseSuppressor.release();
                                                    }
                                                    if (automaticGainControl2 != null) {
                                                        automaticGainControl2.release();
                                                    }
                                                    if (audioRecord != null) {
                                                        throw th2;
                                                    }
                                                    audioRecord.stop();
                                                    audioRecord.release();
                                                    throw th2;
                                                }
                                            }
                                        } else {
                                            noiseSuppressorCreate = null;
                                        }
                                        noiseSuppressor = noiseSuppressorCreate;
                                    } catch (Throwable th21) {
                                        noiseSuppressorCreate = null;
                                    }
                                    try {
                                        if (AutomaticGainControl.isAvailable()) {
                                            automaticGainControlCreate = AutomaticGainControl.create(audioSessionId);
                                            if (automaticGainControlCreate != null) {
                                                try {
                                                    automaticGainControlCreate.setEnabled(true);
                                                } catch (Throwable th22) {
                                                    th2 = th22;
                                                    automaticGainControl2 = automaticGainControlCreate;
                                                    audioRecord = audioRecord4;
                                                    if (acousticEchoCanceler != null) {
                                                        acousticEchoCanceler.release();
                                                    }
                                                    if (noiseSuppressor != null) {
                                                        noiseSuppressor.release();
                                                    }
                                                    if (automaticGainControl2 != null) {
                                                        automaticGainControl2.release();
                                                    }
                                                    if (audioRecord != null) {
                                                        throw th2;
                                                    }
                                                    audioRecord.stop();
                                                    audioRecord.release();
                                                    throw th2;
                                                }
                                            }
                                        } else {
                                            automaticGainControlCreate = null;
                                        }
                                        automaticGainControl = automaticGainControlCreate;
                                    } catch (Throwable th23) {
                                        th2 = th23;
                                        automaticGainControl2 = null;
                                        audioRecord = audioRecord4;
                                    }
                                    try {
                                        audioRecord4.startRecording();
                                        byte[] bArr = new byte[640];
                                        float[] fArr = new float[OwnerVoiceLockManager.ENROLL_FAILED];
                                        long jCurrentTimeMillis3 = System.currentTimeMillis();
                                        while (!OwnerVoiceLockManager.enrollStopRequested && System.currentTimeMillis() - jCurrentTimeMillis3 < 7500) {
                                            int i = audioRecord4.read(bArr, 0, bArr.length);
                                            if (i > 0) {
                                                OwnerVoiceLockManager.applyLiveDenoiseFilter(bArr, i, fArr);
                                                OwnerVoiceLockManager.feedEnrollmentChunk(bArr, i);
                                            }
                                            if (OwnerVoiceLockManager.enrollVoicedSamples.size() >= 88000) {
                                                break;
                                            }
                                        }
                                        audioRecord = audioRecord4;
                                    } catch (Throwable th24) {
                                        th2 = th24;
                                        automaticGainControl2 = automaticGainControl;
                                        audioRecord = audioRecord4;
                                        if (acousticEchoCanceler != null) {
                                            acousticEchoCanceler.release();
                                        }
                                        if (noiseSuppressor != null) {
                                            noiseSuppressor.release();
                                        }
                                        if (automaticGainControl2 != null) {
                                            automaticGainControl2.release();
                                        }
                                        if (audioRecord != null) {
                                            throw th2;
                                        }
                                        audioRecord.stop();
                                        audioRecord.release();
                                        throw th2;
                                    }
                                } catch (Throwable th25) {
                                    th2 = th25;
                                    automaticGainControl2 = null;
                                    noiseSuppressor = null;
                                    acousticEchoCanceler = null;
                                    audioRecord = audioRecord4;
                                }
                            } catch (Throwable th26) {
                                th = th26;
                                automaticGainControl = null;
                                noiseSuppressor = null;
                                acousticEchoCanceler = null;
                                audioRecord = audioRecord4;
                            }
                        }
                        if (audioRecord != null) {
                            try {
                                try {
                                    audioRecord.stop();
                                } catch (Throwable th27) {
                                }
                                try {
                                    audioRecord.release();
                                } catch (Throwable th28) {
                                }
                            } catch (Throwable th29) {
                                th2 = th29;
                                automaticGainControl2 = automaticGainControl;
                                if (acousticEchoCanceler != null) {
                                    acousticEchoCanceler.release();
                                }
                                if (noiseSuppressor != null) {
                                    noiseSuppressor.release();
                                }
                                if (automaticGainControl2 != null) {
                                    automaticGainControl2.release();
                                }
                                if (audioRecord != null) {
                                    throw th2;
                                }
                                audioRecord.stop();
                                audioRecord.release();
                                throw th2;
                            }
                        } else {
                            audioRecord2 = audioRecord;
                        }
                        try {
                            if (OwnerVoiceLockManager.enrollStopRequested) {
                                int unused5 = OwnerVoiceLockManager.enrollState = 0;
                                String unused6 = OwnerVoiceLockManager.enrollMessage = "";
                                if (acousticEchoCanceler != null) {
                                    try {
                                        acousticEchoCanceler.release();
                                    } catch (Throwable th30) {
                                    }
                                }
                                if (noiseSuppressor != null) {
                                    try {
                                        noiseSuppressor.release();
                                    } catch (Throwable th31) {
                                    }
                                }
                                if (automaticGainControl != null) {
                                    try {
                                        automaticGainControl.release();
                                    } catch (Throwable th32) {
                                    }
                                }
                                if (audioRecord2 != null) {
                                    try {
                                        audioRecord2.stop();
                                    } catch (Throwable th33) {
                                    }
                                    try {
                                        audioRecord2.release();
                                        return;
                                    } catch (Throwable th34) {
                                        return;
                                    }
                                }
                                return;
                            }
                            int unused7 = OwnerVoiceLockManager.enrollState = 2;
                            int unused8 = OwnerVoiceLockManager.enrollProgress = 95;
                            String unused9 = OwnerVoiceLockManager.enrollMessage = "आपकी आवाज़ का फ़िंगरप्रिंट सेव हो रहा है...";
                            float[] array = OwnerVoiceLockManager.enrollVoicedSamples.toArray();
                            if (array.length < 24000) {
                                array = OwnerVoiceLockManager.enrollAllSamples.toArray();
                            }
                            if (array.length < 24000) {
                                int unused10 = OwnerVoiceLockManager.enrollState = OwnerVoiceLockManager.ENROLL_FAILED;
                                String unused11 = OwnerVoiceLockManager.enrollMessage = "आवाज़ बहुत कम सुनाई दी। कृपया माइक के पास 5–6 सेकंड साफ़ बोलकर फिर प्रयास करें।";
                                if (acousticEchoCanceler != null) {
                                    try {
                                        acousticEchoCanceler.release();
                                    } catch (Throwable th35) {
                                    }
                                }
                                if (noiseSuppressor != null) {
                                    try {
                                        noiseSuppressor.release();
                                    } catch (Throwable th36) {
                                    }
                                }
                                if (automaticGainControl != null) {
                                    try {
                                        automaticGainControl.release();
                                    } catch (Throwable th37) {
                                    }
                                }
                                if (audioRecord2 != null) {
                                    try {
                                        audioRecord2.stop();
                                    } catch (Throwable th38) {
                                    }
                                    try {
                                        audioRecord2.release();
                                        return;
                                    } catch (Throwable th39) {
                                        return;
                                    }
                                }
                                return;
                            }
                            List listBuildMultiEmbeddings = OwnerVoiceLockManager.buildMultiEmbeddings(array);
                            if (listBuildMultiEmbeddings.isEmpty()) {
                                int unused12 = OwnerVoiceLockManager.enrollState = OwnerVoiceLockManager.ENROLL_FAILED;
                                String unused13 = OwnerVoiceLockManager.enrollMessage = "Voiceprint तैयार नहीं हो सका। कृपया शांत जगह पर फिर से बोलें।";
                                if (acousticEchoCanceler != null) {
                                    try {
                                        acousticEchoCanceler.release();
                                    } catch (Throwable th40) {
                                    }
                                }
                                if (noiseSuppressor != null) {
                                    try {
                                        noiseSuppressor.release();
                                    } catch (Throwable th41) {
                                    }
                                }
                                if (automaticGainControl != null) {
                                    try {
                                        automaticGainControl.release();
                                    } catch (Throwable th42) {
                                    }
                                }
                                if (audioRecord2 != null) {
                                    try {
                                        audioRecord2.stop();
                                    } catch (Throwable th43) {
                                    }
                                    try {
                                        audioRecord2.release();
                                        return;
                                    } catch (Throwable th44) {
                                        return;
                                    }
                                }
                                return;
                            }
                            synchronized (OwnerVoiceLockManager.LOCK) {
                                OwnerVoiceLockManager.ownerEmbeddings.clear();
                                OwnerVoiceLockManager.ownerEmbeddings.addAll(listBuildMultiEmbeddings);
                                boolean unused14 = OwnerVoiceLockManager.voiceLockEnabled = true;
                                boolean unused15 = OwnerVoiceLockManager.friendModeEnabled = false;
                                int unused16 = OwnerVoiceLockManager.currentSpeakerState = 0;
                                String unused17 = OwnerVoiceLockManager.lastVerifyResult = "OWNER_LOCKED";
                            }
                            OwnerVoiceLockManager.saveEmbeddingsToPrefs();
                            int unused18 = OwnerVoiceLockManager.enrollProgress = 100;
                            int unused19 = OwnerVoiceLockManager.enrollState = OwnerVoiceLockManager.ENROLL_SUCCESS;
                            String unused20 = OwnerVoiceLockManager.enrollMessage = "बधाई हो! आपकी आवाज़ लॉक हो गई है (" + listBuildMultiEmbeddings.size() + " सैंपल सेव)।";
                            if (acousticEchoCanceler != null) {
                                try {
                                    acousticEchoCanceler.release();
                                } catch (Throwable th45) {
                                }
                            }
                            if (noiseSuppressor != null) {
                                try {
                                    noiseSuppressor.release();
                                } catch (Throwable th46) {
                                }
                            }
                            if (automaticGainControl != null) {
                                try {
                                    automaticGainControl.release();
                                } catch (Throwable th47) {
                                }
                            }
                            if (audioRecord2 != null) {
                                try {
                                    audioRecord2.stop();
                                } catch (Throwable th48) {
                                }
                                try {
                                    audioRecord2.release();
                                } catch (Throwable th49) {
                                }
                            }
                        } catch (Throwable th50) {
                            th2 = th50;
                            automaticGainControl2 = automaticGainControl;
                            audioRecord = audioRecord2;
                            if (acousticEchoCanceler != null) {
                                acousticEchoCanceler.release();
                            }
                            if (noiseSuppressor != null) {
                                noiseSuppressor.release();
                            }
                            if (automaticGainControl2 != null) {
                                automaticGainControl2.release();
                            }
                            if (audioRecord != null) {
                                throw th2;
                            }
                            audioRecord.stop();
                            audioRecord.release();
                            throw th2;
                        }
                    } catch (Throwable th51) {
                        th = th51;
                        automaticGainControl = null;
                        noiseSuppressor = null;
                        acousticEchoCanceler = null;
                        audioRecord = null;
                    }
                }
            }, "YunayVoiceEnroll");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void applyLiveDenoiseFilter(byte[] bArr, int i, float[] fArr) {
        float f;
        int i2 = i / 2;
        float f2 = fArr[0];
        float f3 = fArr[1];
        float f4 = fArr[2];
        int i3 = 0;
        float f5 = fArr[ENROLL_SUCCESS];
        while (i3 < i2) {
            int i4 = i3 * 2;
            float f6 = (short) ((bArr[i4] & 255) | (bArr[i4 + 1] << 8));
            float f7 = ((((0.9512454f * f6) + ((-1.9024909f) * f2)) + (0.9512454f * f3)) - ((-1.9001124f) * f4)) - (0.90486926f * f5);
            float f8 = f7 >= 0.0f ? f7 : -f7;
            if (f8 < 250.0f) {
                float f9 = f8 / 250.0f;
                f = f9 * f9 * f7;
            } else {
                f = f7;
            }
            if (f > 32767.0f) {
                f = 32767.0f;
            } else if (f < -32768.0f) {
                f = -32768.0f;
            }
            short s = (short) f;
            bArr[i4] = (byte) (s & 255);
            bArr[i4 + 1] = (byte) ((s >> 8) & 255);
            i3++;
            f5 = f4;
            f3 = f2;
            f4 = f7;
            f2 = f6;
        }
        fArr[0] = f2;
        fArr[1] = f3;
        fArr[2] = f4;
        fArr[ENROLL_SUCCESS] = f5;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void feedEnrollmentChunk(byte[] bArr, int i) {
        int i2 = i / 2;
        if (i2 > 0) {
            float f = 0.0f;
            float[] fArr = new float[i2];
            for (int i3 = 0; i3 < i2; i3++) {
                float f2 = ((short) ((bArr[i3 * 2] & 255) | (bArr[(i3 * 2) + 1] << 8))) / 32768.0f;
                fArr[i3] = f2;
                f += f2 * f2;
            }
            float fSqrt = (float) Math.sqrt(f / i2);
            enrollAllSamples.append(fArr);
            if (fSqrt > 0.011f) {
                enrollVoicedSamples.append(fArr);
            }
            enrollProgress = Math.max(Math.min(92, (int) ((((long) enrollVoicedSamples.size()) * 92) / 80000)), Math.min(90, (int) ((((long) enrollAllSamples.size()) * 90) / 112000)));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static List<float[]> buildMultiEmbeddings(float[] fArr) {
        ArrayList arrayList = new ArrayList();
        addEmbeddingSlice(arrayList, fArr, 0, fArr.length);
        if (fArr.length >= 32000) {
            int length = fArr.length / 2;
            addEmbeddingSlice(arrayList, fArr, 0, length);
            addEmbeddingSlice(arrayList, fArr, length, fArr.length);
        }
        if (fArr.length >= 48000) {
            addEmbeddingSlice(arrayList, fArr, fArr.length / ENROLL_FAILED, (fArr.length / ENROLL_FAILED) + 12000);
            addEmbeddingSlice(arrayList, fArr, (fArr.length * ENROLL_SUCCESS) / 5, Math.min(fArr.length, 12000 + ((fArr.length * ENROLL_SUCCESS) / 5)));
        }
        return arrayList;
    }

    private static void addEmbeddingSlice(List<float[]> list, float[] fArr, int i, int i2) {
        float[] fArrCompute;
        int i3 = i2 - i;
        if (i3 < 10000 || extractor == null) {
            return;
        }
        float[] fArr2 = new float[i3];
        System.arraycopy(fArr, i, fArr2, 0, i3);
        OnlineStream onlineStreamCreateStream = null;
        try {
            onlineStreamCreateStream = extractor.createStream();
            onlineStreamCreateStream.acceptWaveform(fArr2, 16000);
            onlineStreamCreateStream.inputFinished();
            if (extractor.isReady(onlineStreamCreateStream) && (fArrCompute = extractor.compute(onlineStreamCreateStream)) != null && fArrCompute.length > 0) {
                normalizeL2(fArrCompute);
                list.add(fArrCompute);
            }
        } catch (Throwable th) {
            Log.e(TAG, "Slice embedding failed", th);
        } finally {
            if (onlineStreamCreateStream != null) {
                try {
                    onlineStreamCreateStream.release();
                } catch (Throwable th2) {
                }
            }
        }
    }

    public static void cancelEnrollment() {
        enrollStopRequested = true;
        enrollState = 0;
        enrollProgress = 0;
    }

    public static void clearOwnerVoice(Context context) {
        ensureInit(context);
        synchronized (LOCK) {
            ownerEmbeddings.clear();
            voiceLockEnabled = false;
            friendModeEnabled = false;
            currentSpeakerState = 0;
            lastMatchScore = -1.0f;
            lastVerifyResult = "IDLE";
            enrollState = 0;
        }
        saveEmbeddingsToPrefs();
    }

    /* JADX WARN: Code duplicated, block: B:10:0x0018 A[Catch: all -> 0x0023, TryCatch #0 {, blocks: (B:5:0x0009, B:8:0x0012, B:10:0x0018, B:11:0x001b, B:12:0x001e), top: B:18:0x0009 }] */
    public static void setVoiceLockEnabled(Context context, boolean z) {
        boolean z2 = false;
        ensureInit(context);
        synchronized (LOCK) {
            if (z) {
                if (!ownerEmbeddings.isEmpty()) {
                    z2 = true;
                }
                voiceLockEnabled = z2;
                if (!voiceLockEnabled) {
                    friendModeEnabled = false;
                }
                currentSpeakerState = 0;
            } else {
                voiceLockEnabled = z2;
                if (!voiceLockEnabled) {
                    friendModeEnabled = false;
                }
                currentSpeakerState = 0;
            }
            throw th;
        }
        saveEmbeddingsToPrefs();
    }

    public static void setFriendModeEnabled(Context context, boolean z) {
        String str;
        ensureInit(context);
        synchronized (LOCK) {
            friendModeEnabled = z;
            friendRecentSamples.clear();
            currentSpeakerState = 0;
            if (z) {
                str = "FRIEND_MODE";
            } else {
                str = voiceLockEnabled ? "OWNER_LOCKED" : "IDLE";
            }
            lastVerifyResult = str;
        }
    }

    public static void setMatchThreshold(Context context, float f) {
        ensureInit(context);
        synchronized (LOCK) {
            matchThreshold = Math.max(0.22f, Math.min(0.75f, f));
        }
        saveEmbeddingsToPrefs();
    }

    public static String getStatusJson(Context context) {
        ensureInit(context);
        try {
            JSONObject jSONObject = new JSONObject();
            synchronized (LOCK) {
                jSONObject.put("engineReady", engineInitialized);
                jSONObject.put("engineError", engineError);
                jSONObject.put("registered", !ownerEmbeddings.isEmpty());
                jSONObject.put("sampleCount", ownerEmbeddings.size());
                jSONObject.put("voiceLockEnabled", voiceLockEnabled);
                jSONObject.put("friendModeEnabled", friendModeEnabled);
                jSONObject.put("threshold", matchThreshold);
                jSONObject.put("lastScore", lastMatchScore);
                jSONObject.put("lastResult", lastVerifyResult);
                jSONObject.put("enrollState", enrollState);
                jSONObject.put("enrollProgress", enrollProgress);
                jSONObject.put("enrollMessage", enrollMessage);
            }
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"error\":true}";
        }
    }

    private static void normalizeL2(float[] fArr) {
        double d = 0.0d;
        for (float f : fArr) {
            d += (double) (f * f);
        }
        float fSqrt = (float) Math.sqrt(d);
        if (fSqrt > 1.0E-6f) {
            for (int i = 0; i < fArr.length; i++) {
                fArr[i] = fArr[i] / fSqrt;
            }
        }
    }

    private static float dotProduct(float[] fArr, float[] fArr2) {
        int iMin = Math.min(fArr.length, fArr2.length);
        float f = 0.0f;
        for (int i = 0; i < iMin; i++) {
            f += fArr[i] * fArr2[i];
        }
        return f;
    }

    private static void appendPcmToBuffer(FloatBufferList floatBufferList, byte[] bArr) {
        int length = bArr.length / 2;
        for (int i = 0; i < length; i++) {
            floatBufferList.add(((short) ((bArr[i * 2] & 255) | (bArr[(i * 2) + 1] << 8))) / 32768.0f);
        }
    }

    private static void appendPcmToRingBuffer(FloatBufferList floatBufferList, byte[] bArr, int i) {
        appendPcmToBuffer(floatBufferList, bArr);
        floatBufferList.trimFrontTo(i);
    }

    private static final class FloatBufferList {
        private int count = 0;
        private float[] data;

        FloatBufferList(int i) {
            this.data = new float[i];
        }

        synchronized void add(float f) {
            if (this.count >= this.data.length) {
                float[] fArr = new float[this.data.length * 2];
                System.arraycopy(this.data, 0, fArr, 0, this.count);
                this.data = fArr;
            }
            float[] fArr2 = this.data;
            int i = this.count;
            this.count = i + 1;
            fArr2[i] = f;
        }

        synchronized void append(float[] fArr) {
            if (this.count + fArr.length > this.data.length) {
                float[] fArr2 = new float[Math.max(this.data.length * 2, this.count + fArr.length + 1024)];
                System.arraycopy(this.data, 0, fArr2, 0, this.count);
                this.data = fArr2;
            }
            System.arraycopy(fArr, 0, this.data, this.count, fArr.length);
            this.count += fArr.length;
        }

        synchronized void trimFrontTo(int i) {
            if (this.count > i) {
                System.arraycopy(this.data, this.count - i, this.data, 0, i);
                this.count = i;
            }
        }

        synchronized int size() {
            return this.count;
        }

        synchronized void clear() {
            this.count = 0;
        }

        synchronized float[] toArray() {
            float[] fArr;
            fArr = new float[this.count];
            System.arraycopy(this.data, 0, fArr, 0, this.count);
            return fArr;
        }

        synchronized float[] toArrayAndClear() {
            float[] array;
            array = toArray();
            this.count = 0;
            return array;
        }
    }
}
