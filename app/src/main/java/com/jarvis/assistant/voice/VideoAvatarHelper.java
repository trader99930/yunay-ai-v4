package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class VideoAvatarHelper {
    private static final String KEY_ENABLED = "video_enabled";
    private static final String KEY_FIT_MODE = "fit_mode";
    private static final String KEY_VERSION = "cache_version";
    private static final String PREFS_NAME = "yunay_video_avatar_prefs";
    private static final String PRIVATE_DIR_NAME = "avatar_videos";
    private static final String PUBLIC_AVATAR_DIR = "/sdcard/Download/Yunay_Avatar";
    private static final String PUBLIC_DOWNLOAD_DIR = "/sdcard/Download";

    private VideoAvatarHelper() {
    }

    public static String getVideoAvatarConfigJson(Context context) {
        try {
            File privateDir = getPrivateDir(context);
            SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS_NAME, 0);
            String string = sharedPreferences.getString(KEY_FIT_MODE, "contain");
            boolean z = sharedPreferences.getBoolean(KEY_ENABLED, true);
            long j = sharedPreferences.getLong(KEY_VERSION, 1L);
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("ok", true);
            jSONObject.put("enabled", z);
            jSONObject.put("fitMode", string);
            jSONObject.put("version", j);
            jSONObject.put("privateDir", privateDir.getAbsolutePath());
            jSONObject.put("publicDir", PUBLIC_AVATAR_DIR);
            File fileResolveSlotFile = resolveSlotFile(privateDir, new String[]{"wave", "hi_wave", "hi", "greet"});
            File fileResolveSlotFile2 = resolveSlotFile(privateDir, new String[]{"idle", "stand", "loop"});
            File fileResolveSlotFile3 = resolveSlotFile(privateDir, new String[]{"talking", "talk", "speak", "speaking"});
            JSONObject jSONObject2 = new JSONObject();
            jSONObject2.put("wave", buildSlotJson(fileResolveSlotFile, j));
            jSONObject2.put("idle", buildSlotJson(fileResolveSlotFile2, j));
            jSONObject2.put("talking", buildSlotJson(fileResolveSlotFile3, j));
            jSONObject.put("slots", jSONObject2);
            jSONObject.put("hasAny", (fileResolveSlotFile == null && fileResolveSlotFile2 == null && fileResolveSlotFile3 == null) ? false : true);
            return jSONObject.toString();
        } catch (Throwable th) {
            return errorJson(th);
        }
    }

    public static String scanAvatarVideosJson(Context context) {
        try {
            ArrayList arrayList = new ArrayList();
            collectVideos(new File(PUBLIC_AVATAR_DIR), arrayList, 1);
            collectVideos(new File(PUBLIC_DOWNLOAD_DIR), arrayList, 1);
            collectVideos(getPrivateDir(context), arrayList, 1);
            ArrayList arrayList2 = new ArrayList();
            ArrayList arrayList3 = new ArrayList();
            for (int i = 0; i < arrayList.size(); i++) {
                File file = (File) arrayList.get(i);
                String absolutePath = file.getAbsolutePath();
                if (!arrayList3.contains(absolutePath)) {
                    arrayList3.add(absolutePath);
                    arrayList2.add(file);
                }
            }
            Collections.sort(arrayList2, new Comparator<File>() { // from class: com.jarvis.assistant.voice.VideoAvatarHelper.1
                @Override // java.util.Comparator
                public int compare(File file2, File file3) {
                    int iPriorityRank = VideoAvatarHelper.priorityRank(file2.getAbsolutePath());
                    int iPriorityRank2 = VideoAvatarHelper.priorityRank(file3.getAbsolutePath());
                    if (iPriorityRank != iPriorityRank2) {
                        return iPriorityRank - iPriorityRank2;
                    }
                    long jLastModified = file3.lastModified() - file2.lastModified();
                    if (jLastModified > 0) {
                        return 1;
                    }
                    if (jLastModified < 0) {
                        return -1;
                    }
                    return file2.getName().compareToIgnoreCase(file3.getName());
                }
            });
            JSONArray jSONArray = new JSONArray();
            int iMin = Math.min(arrayList2.size(), 45);
            for (int i2 = 0; i2 < iMin; i2++) {
                File file2 = (File) arrayList2.get(i2);
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("name", file2.getName());
                jSONObject.put("path", file2.getAbsolutePath());
                jSONObject.put("sizeKb", Math.max(1L, file2.length() / 1024));
                jSONObject.put("folder", file2.getParentFile() != null ? file2.getParentFile().getName() : "");
                jSONObject.put("suggestedSlot", guessSlot(file2.getName()));
                jSONArray.put(jSONObject);
            }
            JSONObject jSONObject2 = new JSONObject();
            jSONObject2.put("ok", true);
            jSONObject2.put("count", jSONArray.length());
            jSONObject2.put("files", jSONArray);
            jSONObject2.put("publicDir", PUBLIC_AVATAR_DIR);
            return jSONObject2.toString();
        } catch (Throwable th) {
            return errorJson(th);
        }
    }

    /* JADX WARN: Code duplicated, block: B:112:0x0139 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:114:0x013e A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:127:? A[SYNTHETIC] */
    public static String importAvatarVideo(Context context, String str, String str2) throws Throwable {
        BufferedOutputStream bufferedOutputStream;
        BufferedInputStream bufferedInputStream;
        String strErrorJson;
        BufferedInputStream bufferedInputStream2 = null;
        BufferedOutputStream bufferedOutputStream2 = null;
        try {
            String strNormalizeSlot = normalizeSlot(str2);
            if (strNormalizeSlot == null) {
                strErrorJson = "{\"ok\":false,\"error\":\"Invalid slot (use wave, idle, or talking)\"}";
                if (0 != 0) {
                    try {
                        bufferedInputStream2.close();
                    } catch (Throwable th) {
                    }
                }
                if (0 != 0) {
                    try {
                        bufferedOutputStream2.close();
                    } catch (Throwable th2) {
                    }
                }
            } else if (str == null || str.trim().length() == 0) {
                strErrorJson = "{\"ok\":false,\"error\":\"Empty source path\"}";
                if (0 != 0) {
                    try {
                        bufferedInputStream2.close();
                    } catch (Throwable th3) {
                    }
                }
                if (0 != 0) {
                    try {
                        bufferedOutputStream2.close();
                    } catch (Throwable th4) {
                    }
                }
            } else {
                File file = new File(str.trim());
                if (file.exists() && file.isFile() && file.length() > 0) {
                    String videoExt = getVideoExt(file.getName());
                    File privateDir = getPrivateDir(context);
                    deleteExistingSlotFiles(privateDir, strNormalizeSlot);
                    File file2 = new File(privateDir, strNormalizeSlot + videoExt);
                    byte[] bArr = new byte[65536];
                    bufferedInputStream = new BufferedInputStream(new FileInputStream(file));
                    try {
                        bufferedOutputStream = new BufferedOutputStream(new FileOutputStream(file2));
                        while (true) {
                            try {
                                try {
                                    int i = bufferedInputStream.read(bArr);
                                    if (i == -1) {
                                        break;
                                    }
                                    bufferedOutputStream.write(bArr, 0, i);
                                } catch (Throwable th5) {
                                    th = th5;
                                    strErrorJson = errorJson(th);
                                    if (bufferedInputStream != null) {
                                        try {
                                            bufferedInputStream.close();
                                        } catch (Throwable th6) {
                                        }
                                    }
                                    if (bufferedOutputStream != null) {
                                        try {
                                            bufferedOutputStream.close();
                                        } catch (Throwable th7) {
                                        }
                                    }
                                }
                            } catch (Throwable th8) {
                                th = th8;
                                if (bufferedInputStream != null) {
                                    try {
                                        bufferedInputStream.close();
                                    } catch (Throwable th9) {
                                    }
                                }
                                if (bufferedOutputStream != null) {
                                    throw th;
                                }
                                try {
                                    bufferedOutputStream.close();
                                    throw th;
                                } catch (Throwable th10) {
                                    throw th;
                                }
                            }
                        }
                        bufferedOutputStream.flush();
                        bufferedOutputStream.close();
                        BufferedOutputStream bufferedOutputStream3 = null;
                        bufferedInputStream.close();
                        BufferedInputStream bufferedInputStream3 = null;
                        SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS_NAME, 0);
                        long jCurrentTimeMillis = System.currentTimeMillis();
                        sharedPreferences.edit().putBoolean(KEY_ENABLED, true).putLong(KEY_VERSION, jCurrentTimeMillis).apply();
                        JSONObject jSONObject = new JSONObject(getVideoAvatarConfigJson(context));
                        jSONObject.put("importedSlot", strNormalizeSlot);
                        jSONObject.put("importedFile", file2.getName());
                        jSONObject.put("url", toFileUrl(file2, jCurrentTimeMillis));
                        strErrorJson = jSONObject.toString();
                        if (0 != 0) {
                            try {
                                bufferedInputStream3.close();
                            } catch (Throwable th11) {
                            }
                        }
                        if (0 != 0) {
                            try {
                                bufferedOutputStream3.close();
                            } catch (Throwable th12) {
                            }
                        }
                    } catch (Throwable th13) {
                        th = th13;
                        bufferedOutputStream = null;
                        if (bufferedInputStream != null) {
                            bufferedInputStream.close();
                        }
                        if (bufferedOutputStream != null) {
                            throw th;
                        }
                        bufferedOutputStream.close();
                        throw th;
                    }
                } else {
                    strErrorJson = "{\"ok\":false,\"error\":\"File not found or unreadable: " + escapeJson(str) + "\"}";
                    if (0 != 0) {
                        try {
                            bufferedInputStream2.close();
                        } catch (Throwable th14) {
                        }
                    }
                    if (0 != 0) {
                        try {
                            bufferedOutputStream2.close();
                        } catch (Throwable th15) {
                        }
                    }
                }
            }
        } catch (Throwable th16) {
            th = th16;
            bufferedOutputStream = null;
            bufferedInputStream = null;
        }
        return strErrorJson;
    }

    public static String clearAvatarVideo(Context context, String str) {
        try {
            File privateDir = getPrivateDir(context);
            String lowerCase = str == null ? "" : str.trim().toLowerCase(Locale.US);
            if ("all".equals(lowerCase)) {
                deleteExistingSlotFiles(privateDir, "wave");
                deleteExistingSlotFiles(privateDir, "idle");
                deleteExistingSlotFiles(privateDir, "talking");
            } else {
                String strNormalizeSlot = normalizeSlot(lowerCase);
                if (strNormalizeSlot == null) {
                    return "{\"ok\":false,\"error\":\"Invalid slot\"}";
                }
                deleteExistingSlotFiles(privateDir, strNormalizeSlot);
            }
            context.getSharedPreferences(PREFS_NAME, 0).edit().putLong(KEY_VERSION, System.currentTimeMillis()).apply();
            return getVideoAvatarConfigJson(context);
        } catch (Throwable th) {
            return errorJson(th);
        }
    }

    public static String setAvatarVideoFitMode(Context context, String str) {
        try {
            context.getSharedPreferences(PREFS_NAME, 0).edit().putString(KEY_FIT_MODE, "cover".equalsIgnoreCase(str) ? "cover" : "contain").apply();
            return getVideoAvatarConfigJson(context);
        } catch (Throwable th) {
            return errorJson(th);
        }
    }

    private static File getPrivateDir(Context context) {
        File file = new File(context.getFilesDir(), PRIVATE_DIR_NAME);
        if (!file.exists()) {
            file.mkdirs();
        }
        return file;
    }

    private static File resolveSlotFile(File file, String[] strArr) {
        String[] strArr2 = {".mp4", ".webm", ".mov"};
        for (String str : strArr) {
            for (String str2 : strArr2) {
                File file2 = new File(file, str + str2);
                if (file2.exists() && file2.isFile() && file2.length() > 1024) {
                    return file2;
                }
            }
        }
        File file3 = new File(PUBLIC_AVATAR_DIR);
        if (file3.exists() && file3.isDirectory()) {
            for (String str3 : strArr) {
                for (String str4 : strArr2) {
                    File file4 = new File(file3, str3 + str4);
                    if (file4.exists() && file4.isFile() && file4.length() > 1024 && file4.canRead()) {
                        return file4;
                    }
                }
            }
        }
        return null;
    }

    private static JSONObject buildSlotJson(File file, long j) throws Exception {
        JSONObject jSONObject = new JSONObject();
        if (file != null) {
            jSONObject.put("exists", true);
            jSONObject.put("name", file.getName());
            jSONObject.put("path", file.getAbsolutePath());
            jSONObject.put("url", toFileUrl(file, j));
            jSONObject.put("sizeKb", Math.max(1L, file.length() / 1024));
            jSONObject.put("isPrivate", file.getAbsolutePath().contains("/avatar_videos/"));
        } else {
            jSONObject.put("exists", false);
            jSONObject.put("url", "");
        }
        return jSONObject;
    }

    private static String toFileUrl(File file, long j) {
        return Uri.fromFile(file).toString() + "?v=" + j + "_" + file.lastModified();
    }

    private static void collectVideos(File file, List<File> list, int i) {
        File[] fileArrListFiles;
        if (file != null && file.exists() && file.isDirectory() && file.canRead() && (fileArrListFiles = file.listFiles()) != null) {
            for (File file2 : fileArrListFiles) {
                if (file2.isFile() && file2.length() > 1024 && isVideoFile(file2.getName())) {
                    list.add(file2);
                } else if (i > 0 && file2.isDirectory() && !file2.getName().startsWith(".") && file2.getAbsolutePath().startsWith(PUBLIC_AVATAR_DIR)) {
                    collectVideos(file2, list, i - 1);
                }
            }
        }
    }

    private static boolean isVideoFile(String str) {
        if (str == null) {
            return false;
        }
        String lowerCase = str.toLowerCase(Locale.US);
        return lowerCase.endsWith(".mp4") || lowerCase.endsWith(".webm") || lowerCase.endsWith(".mov");
    }

    private static String getVideoExt(String str) {
        if (str == null) {
            return ".mp4";
        }
        String lowerCase = str.toLowerCase(Locale.US);
        if (lowerCase.endsWith(".webm")) {
            return ".webm";
        }
        return lowerCase.endsWith(".mov") ? ".mov" : ".mp4";
    }

    private static String normalizeSlot(String str) {
        if (str == null) {
            return null;
        }
        String lowerCase = str.trim().toLowerCase(Locale.US);
        if ("wave".equals(lowerCase) || "hi".equals(lowerCase)) {
            return "wave";
        }
        if ("idle".equals(lowerCase) || "stand".equals(lowerCase)) {
            return "idle";
        }
        if ("talking".equals(lowerCase) || "talk".equals(lowerCase) || "speak".equals(lowerCase)) {
            return "talking";
        }
        return null;
    }

    private static void deleteExistingSlotFiles(File file, String str) {
        for (String str2 : new String[]{".mp4", ".webm", ".mov"}) {
            File file2 = new File(file, str + str2);
            if (file2.exists()) {
                file2.delete();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static int priorityRank(String str) {
        if (str == null) {
            return 3;
        }
        if (str.contains("/Yunay_Avatar/")) {
            return 0;
        }
        return str.contains("/avatar_videos/") ? 1 : 2;
    }

    private static String guessSlot(String str) {
        String lowerCase = str == null ? "" : str.toLowerCase(Locale.US);
        if (lowerCase.contains("wave") || lowerCase.contains("greet") || lowerCase.contains("hi_") || lowerCase.startsWith("hi.")) {
            return "wave";
        }
        if (lowerCase.contains("talk") || lowerCase.contains("speak") || lowerCase.contains("lip") || lowerCase.contains("voice")) {
            return "talking";
        }
        if (lowerCase.contains("idle") || lowerCase.contains("stand") || lowerCase.contains("breathe") || lowerCase.contains("loop")) {
            return "idle";
        }
        return "";
    }

    private static String errorJson(Throwable th) {
        return "{\"ok\":false,\"error\":\"" + escapeJson((th == null || th.getMessage() == null) ? String.valueOf(th) : th.getMessage()) + "\"}";
    }

    private static String escapeJson(String str) {
        return str == null ? "" : str.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
