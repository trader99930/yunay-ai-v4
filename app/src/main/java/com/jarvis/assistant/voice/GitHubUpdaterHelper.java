package com.jarvis.assistant.voice;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.WebView;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class GitHubUpdaterHelper {
    private static final String DEFAULT_REPO = "trader99930/yunay-ai-v2";
    private static final String KEY_LAST_JSON = "last_check_json";
    private static final String KEY_REPO = "github_repo";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String TAG = "GitHubUpdaterHelper";

    private GitHubUpdaterHelper() {
    }

    public static String getRepo(Context context) {
        if (context == null) {
            return DEFAULT_REPO;
        }
        try {
            String strNormalizeRepo = normalizeRepo(context.getSharedPreferences(PREFS, 0).getString(KEY_REPO, DEFAULT_REPO));
            return strNormalizeRepo.length() <= 0 ? DEFAULT_REPO : strNormalizeRepo;
        } catch (Throwable th) {
            return DEFAULT_REPO;
        }
    }

    public static String setRepo(Context context, String str) {
        String strNormalizeRepo = normalizeRepo(str);
        if (strNormalizeRepo.length() == 0) {
            strNormalizeRepo = DEFAULT_REPO;
        }
        try {
            context.getSharedPreferences(PREFS, 0).edit().putString(KEY_REPO, strNormalizeRepo).apply();
        } catch (Throwable th) {
        }
        return getConfigJson(context);
    }

    public static String getConfigJson(Context context) {
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("ok", true);
            jSONObject.put("repo", getRepo(context));
            jSONObject.put("currentVersion", getCurrentVersionName(context));
            jSONObject.put("currentCode", getCurrentVersionCode(context));
            String string = context.getSharedPreferences(PREFS, 0).getString(KEY_LAST_JSON, "");
            if (string != null && string.length() > 0) {
                try {
                    jSONObject.put("lastResult", new JSONObject(string));
                } catch (Throwable th) {
                }
            }
            return jSONObject.toString();
        } catch (Throwable th2) {
            return "{\"ok\":false,\"repo\":\"trader99930/yunay-ai-v2\",\"currentVersion\":\"2.8.1\"}";
        }
    }

    public static void checkForUpdateAsync(Context context, final WebView webView) {
        if (context != null) {
            final Context applicationContext = context.getApplicationContext();
            new Thread(new Runnable() { // from class: com.jarvis.assistant.voice.GitHubUpdaterHelper.1
                @Override // java.lang.Runnable
                public void run() {
                    final String strCheckNowSync = GitHubUpdaterHelper.checkNowSync(applicationContext);
                    if (webView != null) {
                        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: com.jarvis.assistant.voice.GitHubUpdaterHelper.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                try {
                                    webView.evaluateJavascript("if(window.YunayUpdaterUI&&window.YunayUpdaterUI.onCheckResult){window.YunayUpdaterUI.onCheckResult(" + JSONObject.quote(strCheckNowSync) + ");}", null);
                                } catch (Throwable th) {
                                }
                            }
                        });
                    }
                }
            }).start();
        }
    }

    public static String checkNowSync(Context context) {
        long j;
        String str;
        String repo = getRepo(context);
        String currentVersionName = getCurrentVersionName(context);
        try {
            HttpResponse httpResponseHttpGet = httpGet("https://api.github.com/repos/" + repo + "/releases/latest");
            if (httpResponseHttpGet.code == 404) {
                httpResponseHttpGet = httpGet("https://api.github.com/repos/" + repo + "/releases?per_page=1");
                if (httpResponseHttpGet.code == 200 && httpResponseHttpGet.body != null && httpResponseHttpGet.body.trim().startsWith("[")) {
                    JSONArray jSONArray = new JSONArray(httpResponseHttpGet.body);
                    if (jSONArray.length() == 0) {
                        JSONObject jSONObject = new JSONObject();
                        jSONObject.put("ok", true);
                        jSONObject.put("repo", repo);
                        jSONObject.put("currentVersion", currentVersionName);
                        jSONObject.put("hasUpdate", false);
                        jSONObject.put("noReleaseYet", true);
                        jSONObject.put("message", "Repo connected (" + repo + "). Abhi koi release publish nahi hui hai.");
                        saveLastJson(context, jSONObject.toString());
                        return jSONObject.toString();
                    }
                    httpResponseHttpGet.body = jSONArray.getJSONObject(0).toString();
                } else {
                    JSONObject jSONObject2 = new JSONObject();
                    jSONObject2.put("ok", true);
                    jSONObject2.put("repo", repo);
                    jSONObject2.put("currentVersion", currentVersionName);
                    jSONObject2.put("hasUpdate", false);
                    jSONObject2.put("noReleaseYet", true);
                    jSONObject2.put("message", "Repo connected (" + repo + "). Abhi koi release publish nahi hui hai.");
                    saveLastJson(context, jSONObject2.toString());
                    return jSONObject2.toString();
                }
            }
            if (httpResponseHttpGet.code != 200 || httpResponseHttpGet.body == null) {
                return "{\"ok\":false,\"repo\":\"" + escapeJson(repo) + "\",\"currentVersion\":\"" + escapeJson(currentVersionName) + "\",\"error\":\"HTTP " + httpResponseHttpGet.code + "\"}";
            }
            JSONObject jSONObject3 = new JSONObject(httpResponseHttpGet.body);
            String strOptString = jSONObject3.optString("tag_name", "");
            String strOptString2 = jSONObject3.optString("name", strOptString);
            String strOptString3 = jSONObject3.optString("html_url", "https://github.com/" + repo + "/releases");
            String strOptString4 = jSONObject3.optString("body", "");
            String str2 = strOptString4.length() > 260 ? strOptString4.substring(0, 260) + "..." : strOptString4;
            String str3 = "";
            String strOptString5 = "";
            long jOptLong = 0;
            JSONArray jSONArrayOptJSONArray = jSONObject3.optJSONArray("assets");
            if (jSONArrayOptJSONArray == null) {
                j = 0;
            } else {
                int i = 0;
                String str4 = "";
                while (true) {
                    if (i >= jSONArrayOptJSONArray.length()) {
                        j = jOptLong;
                        strOptString5 = str4;
                        break;
                    }
                    JSONObject jSONObject4 = jSONArrayOptJSONArray.getJSONObject(i);
                    strOptString5 = jSONObject4.optString("name", "");
                    if (strOptString5.toLowerCase().endsWith(".apk")) {
                        String strOptString6 = jSONObject4.optString("browser_download_url", "");
                        jOptLong = jSONObject4.optLong("size", 0L);
                        if ("yunay.apk".equalsIgnoreCase(strOptString5)) {
                            j = jOptLong;
                            str3 = strOptString6;
                            break;
                        }
                        str3 = strOptString6;
                    } else {
                        strOptString5 = str4;
                    }
                    i++;
                    str4 = strOptString5;
                }
            }
            String str5 = str3.length() == 0 ? strOptString3 : str3;
            boolean zIsNewerVersion = isNewerVersion(strOptString, currentVersionName);
            JSONObject jSONObject5 = new JSONObject();
            jSONObject5.put("ok", true);
            jSONObject5.put("repo", repo);
            jSONObject5.put("currentVersion", currentVersionName);
            jSONObject5.put("latestTag", strOptString);
            jSONObject5.put("releaseName", strOptString2);
            jSONObject5.put("releaseNotes", str2);
            jSONObject5.put("htmlUrl", strOptString3);
            jSONObject5.put("apkUrl", str5);
            jSONObject5.put("apkName", strOptString5);
            jSONObject5.put("apkSizeMb", j > 0 ? Math.round((j / 1048576.0d) * 10.0d) / 10.0d : 0.0d);
            jSONObject5.put("hasUpdate", zIsNewerVersion);
            jSONObject5.put("noReleaseYet", false);
            jSONObject5.put("checkedAt", System.currentTimeMillis());
            if (zIsNewerVersion) {
                str = "Naya update " + strOptString + " mil gaya!";
            } else {
                str = "Aap latest version (" + currentVersionName + ") par hain.";
            }
            jSONObject5.put("message", str);
            saveLastJson(context, jSONObject5.toString());
            return jSONObject5.toString();
        } catch (Throwable th) {
            Log.w(TAG, "Update check error: " + th.getMessage());
            return "{\"ok\":false,\"repo\":\"" + escapeJson(repo) + "\",\"currentVersion\":\"" + escapeJson(currentVersionName) + "\",\"error\":\"" + escapeJson(th.getMessage()) + "\"}";
        }
    }

    public static String startUpdateDownload(Context context, String str) {
        if (context == null || str == null || str.trim().length() == 0) {
            return "{\"ok\":false,\"error\":\"Empty URL\"}";
        }
        String strTrim = str.trim();
        try {
            if (strTrim.toLowerCase().contains(".apk")) {
                try {
                    DownloadManager downloadManager = (DownloadManager) context.getSystemService("download");
                    if (downloadManager != null) {
                        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(strTrim));
                        request.setTitle("Yunay AI Update");
                        request.setDescription("Downloading latest Yunay APK...");
                        request.setNotificationVisibility(1);
                        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Yunay_Latest_Update.apk");
                        registerSignatureVerifier(context.getApplicationContext(), downloadManager, downloadManager.enqueue(request));
                        return "{\"ok\":true,\"method\":\"download_manager\",\"message\":\"Download shuru ho gaya! Complete hone par signature verify hogi.\"}";
                    }
                } catch (Throwable th) {
                }
            }
            Intent intent = new Intent("android.intent.action.VIEW", Uri.parse(strTrim));
            intent.addFlags(268435456);
            context.startActivity(intent);
            return "{\"ok\":true,\"method\":\"browser\",\"message\":\"Browser mein update page khul gaya hai.\"}";
        } catch (Throwable th2) {
            return "{\"ok\":false,\"error\":\"" + escapeJson(th2.getMessage()) + "\"}";
        }
    }

    private static void registerSignatureVerifier(final Context context, DownloadManager downloadManager, final long j) {
        try {
            BroadcastReceiver broadcastReceiver = new BroadcastReceiver() { // from class: com.jarvis.assistant.voice.GitHubUpdaterHelper.2
                @Override // android.content.BroadcastReceiver
                public void onReceive(Context context2, Intent intent) {
                    if (intent.getLongExtra("extra_download_id", -1L) == j) {
                        try {
                            context.unregisterReceiver(this);
                        } catch (Throwable th) {
                        }
                        try {
                            File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Yunay_Latest_Update.apk");
                            if (file.exists()) {
                                boolean zVerifyApkSignatureMatchesSelf = GitHubUpdaterHelper.verifyApkSignatureMatchesSelf(context, file.getAbsolutePath());
                                Log.i(GitHubUpdaterHelper.TAG, "Downloaded update signature match: " + zVerifyApkSignatureMatchesSelf);
                                if (!zVerifyApkSignatureMatchesSelf) {
                                    file.delete();
                                }
                            }
                        } catch (Throwable th2) {
                            Log.w(GitHubUpdaterHelper.TAG, "Signature check error", th2);
                        }
                    }
                }
            };
            IntentFilter intentFilter = new IntentFilter("android.intent.action.DOWNLOAD_COMPLETE");
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(broadcastReceiver, intentFilter, 2);
            } else {
                context.registerReceiver(broadcastReceiver, intentFilter);
            }
        } catch (Throwable th) {
        }
    }

    public static boolean verifyApkSignatureMatchesSelf(Context context, String str) {
        int i;
        try {
            PackageManager packageManager = context.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                i = 134217728;
            } else {
                i = 64;
            }
            PackageInfo packageInfo = packageManager.getPackageInfo(context.getPackageName(), i);
            PackageInfo packageArchiveInfo = packageManager.getPackageArchiveInfo(str, i);
            if (packageInfo == null || packageArchiveInfo == null) {
                return false;
            }
            String strFirstCertSha256 = firstCertSha256(packageInfo);
            return !strFirstCertSha256.isEmpty() && strFirstCertSha256.equals(firstCertSha256(packageArchiveInfo));
        } catch (Throwable th) {
            Log.w(TAG, "verifyApkSignatureMatchesSelf failed", th);
            return false;
        }
    }

    private static String firstCertSha256(PackageInfo packageInfo) throws Exception {
        Signature[] apkContentsSigners;
        if (Build.VERSION.SDK_INT >= 28 && packageInfo.signingInfo != null) {
            apkContentsSigners = packageInfo.signingInfo.getApkContentsSigners();
        } else {
            apkContentsSigners = packageInfo.signatures;
        }
        if (apkContentsSigners == null || apkContentsSigners.length == 0) {
            return "";
        }
        byte[] bArrDigest = MessageDigest.getInstance("SHA-256").digest(apkContentsSigners[0].toByteArray());
        StringBuilder sb = new StringBuilder();
        for (byte b : bArrDigest) {
            sb.append(String.format("%02x", Integer.valueOf(b & 255)));
        }
        return sb.toString();
    }

    private static void saveLastJson(Context context, String str) {
        try {
            context.getSharedPreferences(PREFS, 0).edit().putString(KEY_LAST_JSON, str).apply();
        } catch (Throwable th) {
        }
    }

    private static String normalizeRepo(String str) {
        if (str == null) {
            return "";
        }
        String strTrim = str.trim();
        if (strTrim.startsWith("https://github.com/")) {
            strTrim = strTrim.substring("https://github.com/".length());
        }
        if (strTrim.startsWith("http://github.com/")) {
            strTrim = strTrim.substring("http://github.com/".length());
        }
        if (strTrim.endsWith(".git")) {
            strTrim = strTrim.substring(0, strTrim.length() - 4);
        }
        while (strTrim.endsWith("/")) {
            strTrim = strTrim.substring(0, strTrim.length() - 1);
        }
        return strTrim;
    }

    private static String getCurrentVersionName(Context context) {
        try {
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return packageInfo.versionName != null ? packageInfo.versionName : "2.9.12";
        } catch (Throwable th) {
            return "2.9.12";
        }
    }

    private static long getCurrentVersionCode(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
        } catch (Throwable th) {
            return 302L;
        }
    }

    private static boolean isNewerVersion(String str, String str2) {
        int[] ver = parseVer(str);
        int[] ver2 = parseVer(str2);
        for (int i = 0; i < 3; i++) {
            if (ver[i] > ver2[i]) {
                return true;
            }
            if (ver[i] < ver2[i]) {
                return false;
            }
        }
        return false;
    }

    private static int[] parseVer(String str) {
        int[] iArr = {0, 0, 0};
        if (str == null) {
            return iArr;
        }
        String strTrim = str.trim();
        if (strTrim.startsWith("v") || strTrim.startsWith("V")) {
            strTrim = strTrim.substring(1);
        }
        int iIndexOf = strTrim.indexOf(45);
        if (iIndexOf > 0) {
            strTrim = strTrim.substring(0, iIndexOf);
        }
        String[] strArrSplit = strTrim.split("\\.");
        for (int i = 0; i < Math.min(3, strArrSplit.length); i++) {
            try {
                iArr[i] = Integer.parseInt(strArrSplit[i].replaceAll("[^0-9]", ""));
            } catch (Throwable th) {
            }
        }
        return iArr;
    }

    private static final class HttpResponse {
        String body;
        int code;

        private HttpResponse() {
        }
    }

    private static HttpResponse httpGet(String str) throws Exception {
        Throwable th;
        BufferedReader bufferedReader;
        HttpURLConnection httpURLConnection;
        BufferedReader bufferedReader2;
        try {
            HttpURLConnection httpURLConnection2 = (HttpURLConnection) new URL(str).openConnection();
            try {
                httpURLConnection2.setRequestMethod("GET");
                httpURLConnection2.setConnectTimeout(7000);
                httpURLConnection2.setReadTimeout(7000);
                httpURLConnection2.setRequestProperty("Accept", "application/vnd.github+json");
                httpURLConnection2.setRequestProperty("User-Agent", "Yunay-AI-Android");
                int responseCode = httpURLConnection2.getResponseCode();
                HttpResponse httpResponse = new HttpResponse();
                httpResponse.code = responseCode;
                if (responseCode < 200 || responseCode >= 300) {
                    bufferedReader2 = null;
                } else {
                    bufferedReader2 = new BufferedReader(new InputStreamReader(httpURLConnection2.getInputStream(), "UTF-8"));
                    try {
                        StringBuilder sb = new StringBuilder();
                        while (true) {
                            String line = bufferedReader2.readLine();
                            if (line == null) {
                                break;
                            }
                            sb.append(line);
                        }
                        httpResponse.body = sb.toString();
                    } catch (Throwable th2) {
                        th = th2;
                        bufferedReader = bufferedReader2;
                        httpURLConnection = httpURLConnection2;
                        if (bufferedReader != null) {
                            try {
                                bufferedReader.close();
                            } catch (Throwable th3) {
                            }
                        }
                        if (httpURLConnection != null) {
                            httpURLConnection.disconnect();
                            throw th;
                        }
                        throw th;
                    }
                }
                if (bufferedReader2 != null) {
                    try {
                        bufferedReader2.close();
                    } catch (Throwable th4) {
                    }
                }
                if (httpURLConnection2 != null) {
                    httpURLConnection2.disconnect();
                }
                return httpResponse;
            } catch (Throwable th5) {
                th = th5;
                bufferedReader = null;
                httpURLConnection = httpURLConnection2;
            }
        } catch (Throwable th6) {
            th = th6;
            bufferedReader = null;
            httpURLConnection = null;
        }
    }

    private static String escapeJson(String str) {
        return str == null ? "" : str.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
