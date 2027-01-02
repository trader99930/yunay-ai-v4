package com.jarvis.assistant.builder;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.util.Log;
import com.jarvis.assistant.voice.SecurePrefsHelper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class GitHubCloudBuildHelper {
    private static final String TAG = "GitHubCloudBuild";

    private GitHubCloudBuildHelper() {
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                jSONArray.put(makeDecl("builder_trigger_build", "Trigger GitHub Actions build-apk.yml workflow on a repository.", objProps(new String[]{"repo_name"}, new String[]{"GitHub repository name"}, new String[]{"repo_name"})));
                jSONArray.put(makeDecl("builder_check_build_status", "Check latest GitHub Actions build status (queued, in_progress, success, failed) for a repository.", objProps(new String[]{"repo_name"}, new String[]{"GitHub repository name"}, new String[]{"repo_name"})));
                jSONArray.put(makeDecl("builder_download_and_install_apk", "Download the built APK artifact from the latest successful GitHub Actions run and open the Android install screen.", objProps(new String[]{"repo_name"}, new String[]{"GitHub repository name"}, new String[]{"repo_name"})));
                jSONArray.put(makeDecl("builder_auto_fix_build", "Fetch failed GitHub Actions build error log, fix the code with Gemini Text model, push commit, and re-trigger build (max 4 attempts).", objProps(new String[]{"project_name", "repo_name"}, new String[]{"Local project name", "GitHub repository name"}, new String[]{"project_name", "repo_name"})));
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations failed", th);
            }
        }
    }

    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        String strOptString;
        if (context == null || str == null || jSONObject2 == null) {
            return false;
        }
        if (jSONObject == null) {
            strOptString = "";
        } else {
            try {
                strOptString = jSONObject.optString("repo_name", "");
            } catch (Throwable th) {
                try {
                    jSONObject2.put("success", false);
                    jSONObject2.put("message", "Cloud build error: " + th.getMessage());
                    return true;
                } catch (Throwable th2) {
                    return true;
                }
            }
        }
        if ("builder_trigger_build".equals(str)) {
            copyJson(triggerBuild(context, strOptString), jSONObject2);
            return true;
        }
        if ("builder_check_build_status".equals(str)) {
            copyJson(checkBuildStatus(context, strOptString), jSONObject2);
            return true;
        }
        if ("builder_download_and_install_apk".equals(str)) {
            copyJson(downloadAndInstallApk(context, strOptString), jSONObject2);
            return true;
        }
        if (!"builder_auto_fix_build".equals(str)) {
            return false;
        }
        copyJson(autoFixBuild(context, jSONObject != null ? jSONObject.optString("project_name", strOptString) : strOptString, strOptString), jSONObject2);
        return true;
    }

    public static JSONObject triggerBuild(Context context, String str) throws Exception {
        String token = GitHubBuilderClient.getToken(context);
        if (token.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub token save nahi hai.");
        }
        String strResolveOwner = resolveOwner(context, token);
        String strTrim = str.trim();
        ApiResp apiRespRequest = request("POST", "https://api.github.com/repos/" + strResolveOwner + "/" + strTrim + "/actions/workflows/build-apk.yml/dispatches", token, new JSONObject().put("ref", "main").toString());
        if (apiRespRequest.code == 204 || apiRespRequest.code < 300) {
            return new JSONObject().put("success", true).put("message", "Cloud APK build shuru ho gaya (" + strResolveOwner + "/" + strTrim + ").");
        }
        return new JSONObject().put("success", false).put("message", "Build trigger failed (HTTP " + apiRespRequest.code + ")");
    }

    public static JSONObject checkBuildStatus(Context context, String str) throws Exception {
        String token = GitHubBuilderClient.getToken(context);
        if (token.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub token save nahi hai.");
        }
        ApiResp apiRespRequest = request("GET", "https://api.github.com/repos/" + resolveOwner(context, token) + "/" + str.trim() + "/actions/runs?per_page=1", token, null);
        if (apiRespRequest.code >= 400) {
            return new JSONObject().put("success", false).put("message", "Status check failed (HTTP " + apiRespRequest.code + ")");
        }
        JSONArray jSONArrayOptJSONArray = new JSONObject(apiRespRequest.body).optJSONArray("workflow_runs");
        if (jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() == 0) {
            return new JSONObject().put("success", true).put("status", "none").put("message", "Abhi koi build run nahi mila.");
        }
        JSONObject jSONObject = jSONArrayOptJSONArray.getJSONObject(0);
        String strOptString = jSONObject.optString("status", "unknown");
        String strOptString2 = jSONObject.optString("conclusion", "");
        return new JSONObject().put("success", true).put("runId", jSONObject.optLong("id", 0L)).put("status", strOptString).put("conclusion", strOptString2).put("htmlUrl", jSONObject.optString("html_url", "")).put("message", "Build status: " + strOptString + (strOptString2.isEmpty() ? "" : " (" + strOptString2 + ")"));
    }

    public static JSONObject downloadAndInstallApk(Context context, String str) throws Exception {
        long j;
        boolean z;
        String token = GitHubBuilderClient.getToken(context);
        if (token.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub token save nahi hai.");
        }
        String strResolveOwner = resolveOwner(context, token);
        String strTrim = str.trim();
        ApiResp apiRespRequest = request("GET", "https://api.github.com/repos/" + strResolveOwner + "/" + strTrim + "/actions/runs?status=completed&per_page=5", token, null);
        if (apiRespRequest.code >= 400) {
            return new JSONObject().put("success", false).put("message", "Runs fetch failed.");
        }
        JSONArray jSONArrayOptJSONArray = new JSONObject(apiRespRequest.body).optJSONArray("workflow_runs");
        if (jSONArrayOptJSONArray == null) {
            j = 0;
            break;
        }
        int i = 0;
        while (true) {
            if (i >= jSONArrayOptJSONArray.length()) {
                j = 0;
                break;
            }
            JSONObject jSONObject = jSONArrayOptJSONArray.getJSONObject(i);
            if (!"success".equals(jSONObject.optString("conclusion"))) {
                i++;
            } else {
                j = jSONObject.getLong("id");
                break;
            }
        }
        if (j == 0) {
            return new JSONObject().put("success", false).put("message", "Koi successful build run nahi mila.");
        }
        JSONArray jSONArrayOptJSONArray2 = new JSONObject(request("GET", "https://api.github.com/repos/" + strResolveOwner + "/" + strTrim + "/actions/runs/" + j + "/artifacts", token, null).body).optJSONArray("artifacts");
        if (jSONArrayOptJSONArray2 == null || jSONArrayOptJSONArray2.length() == 0) {
            return new JSONObject().put("success", false).put("message", "Is build me koi APK artifact nahi mila.");
        }
        byte[] bArrDownloadBinary = downloadBinary(jSONArrayOptJSONArray2.getJSONObject(0).getString("archive_download_url"), token);
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "YunayBuilder");
        if (!file.exists()) {
            file.mkdirs();
        }
        File file2 = new File(file, strTrim + "-debug.apk");
        ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(bArrDownloadBinary));
        while (true) {
            ZipEntry nextEntry = zipInputStream.getNextEntry();
            if (nextEntry == null) {
                z = false;
                break;
            }
            if (nextEntry.getName().endsWith(".apk")) {
                FileOutputStream fileOutputStream = new FileOutputStream(file2);
                byte[] bArr = new byte[8192];
                while (true) {
                    int i2 = zipInputStream.read(bArr);
                    if (i2 == -1) {
                        break;
                    }
                    fileOutputStream.write(bArr, 0, i2);
                }
                fileOutputStream.close();
                z = true;
                break;
            }
        }
        zipInputStream.close();
        if (!z) {
            return new JSONObject().put("success", false).put("message", "Artifact ZIP ke andar .apk file nahi mili.");
        }
        openInstallScreen(context, file2);
        return new JSONObject().put("success", true).put("apkPath", file2.getAbsolutePath()).put("message", "APK download ho gaya (" + file2.getName() + ") aur Install screen khul gayi hai!");
    }

    public static JSONObject autoFixBuild(Context context, String str, String str2) throws Exception {
        String token = GitHubBuilderClient.getToken(context);
        if (token.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub token save nahi hai.");
        }
        String strResolveOwner = resolveOwner(context, token);
        String strTrim = str2.trim();
        SharedPreferences sharedPreferences = context.getSharedPreferences("yunay_updater_prefs", 0);
        String str3 = "autofix_attempts_" + strTrim;
        int i = sharedPreferences.getInt(str3, 0);
        if (i >= 4) {
            return new JSONObject().put("success", false).put("attempts", i).put("message", "Maximum 4 auto-fix koshish poori ho chuki hain. Kripya build log manually dekhein.");
        }
        JSONArray jSONArrayOptJSONArray = new JSONObject(request("GET", "https://api.github.com/repos/" + strResolveOwner + "/" + strTrim + "/actions/runs?per_page=1", token, null).body).optJSONArray("workflow_runs");
        if (jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() == 0) {
            return new JSONObject().put("success", false).put("message", "Koi build run nahi mila.");
        }
        String strFetchRelevantErrorLines = fetchRelevantErrorLines(strResolveOwner, strTrim, jSONArrayOptJSONArray.getJSONObject(0).getLong("id"), token);
        if (strFetchRelevantErrorLines.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "Build log me error lines nahi mili.");
        }
        sharedPreferences.edit().putInt(str3, i + 1).apply();
        GitHubCodeBuilder.createProject(context, str, "compose", "Fix this Android Gradle/Kotlin build error:\n" + strFetchRelevantErrorLines);
        GitHubCodeBuilder.pushSingleCommit(context, str, strTrim, "fix: auto-fix build attempt " + (i + 1));
        triggerBuild(context, strTrim);
        return new JSONObject().put("success", true).put("attempt", i + 1).put("errorSnippet", strFetchRelevantErrorLines).put("message", "Auto-fix attempt " + (i + 1) + "/4 push karke build dobara start kar diya hai.");
    }

    private static String fetchRelevantErrorLines(String str, String str2, long j, String str3) {
        try {
            byte[] bArrDownloadBinary = downloadBinary("https://api.github.com/repos/" + str + "/" + str2 + "/actions/runs/" + j + "/logs", str3);
            StringBuilder sb = new StringBuilder();
            ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(bArrDownloadBinary));
            while (true) {
                ZipEntry nextEntry = zipInputStream.getNextEntry();
                if (nextEntry == null || sb.length() >= 3000) {
                    break;
                }
                if (!nextEntry.isDirectory()) {
                    String[] strArrSplit = new String(readAllNoClose(zipInputStream), StandardCharsets.UTF_8).split("\n");
                    for (int i = 0; i < strArrSplit.length && sb.length() < 3000; i++) {
                        String str4 = strArrSplit[i];
                        if (str4.contains("ERROR:") || str4.contains("FAILURE:") || str4.contains("e: ") || str4.contains("Execution failed")) {
                            sb.append(str4).append("\n");
                        }
                    }
                }
            }
            zipInputStream.close();
            return sb.toString().trim();
        } catch (Throwable th) {
            return "";
        }
    }

    private static byte[] readAllNoClose(InputStream inputStream) throws Exception {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr = new byte[4096];
        while (true) {
            int i = inputStream.read(bArr);
            if (i == -1) {
                return byteArrayOutputStream.toByteArray();
            }
            byteArrayOutputStream.write(bArr, 0, i);
        }
    }

    private static void openInstallScreen(Context context, File file) {
        Uri uri;
        try {
            Uri uriFromFile = Uri.fromFile(file);
            try {
                uri = (Uri) Class.forName("androidx.core.content.FileProvider").getMethod("getUriForFile", Context.class, String.class, File.class).invoke(null, context, context.getPackageName() + ".fileprovider", file);
            } catch (Throwable th) {
                uri = uriFromFile;
            }
            Intent intent = new Intent("android.intent.action.VIEW");
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(268435457);
            context.startActivity(intent);
        } catch (Throwable th2) {
            Log.w(TAG, "openInstallScreen error: " + th2.getMessage());
        }
    }

    private static String resolveOwner(Context context, String str) throws Exception {
        String strTrim = SecurePrefsHelper.getSecret(context, "gh_username", "yunay_updater_prefs", "gh_username").trim();
        return !strTrim.isEmpty() ? strTrim : new JSONObject(request("GET", "https://api.github.com/user", str, null).body).optString("login", "");
    }

    private static byte[] downloadBinary(String str, String str2) throws Exception {
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
        httpURLConnection.setRequestMethod("GET");
        httpURLConnection.setConnectTimeout(15000);
        httpURLConnection.setReadTimeout(30000);
        httpURLConnection.setInstanceFollowRedirects(true);
        httpURLConnection.setRequestProperty("Authorization", "Bearer " + str2);
        httpURLConnection.setRequestProperty("User-Agent", "Yunay-Builder");
        return readAll(httpURLConnection.getInputStream());
    }

    private static ApiResp request(String str, String str2, String str3, String str4) throws Exception {
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str2).openConnection();
        httpURLConnection.setRequestMethod(str);
        httpURLConnection.setConnectTimeout(15000);
        httpURLConnection.setReadTimeout(20000);
        httpURLConnection.setRequestProperty("Authorization", "Bearer " + str3);
        httpURLConnection.setRequestProperty("Accept", "application/vnd.github+json");
        httpURLConnection.setRequestProperty("User-Agent", "Yunay-Builder");
        if (str4 != null) {
            httpURLConnection.setDoOutput(true);
            httpURLConnection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream outputStream = httpURLConnection.getOutputStream();
            outputStream.write(str4.getBytes(StandardCharsets.UTF_8));
            outputStream.close();
        }
        int responseCode = httpURLConnection.getResponseCode();
        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        return new ApiResp(responseCode, errorStream != null ? new String(readAll(errorStream), StandardCharsets.UTF_8) : "");
    }

    private static byte[] readAll(InputStream inputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (true) {
                int i = inputStream.read(bArr);
                if (i == -1) {
                    return byteArrayOutputStream.toByteArray();
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
        } finally {
            inputStream.close();
        }
    }

    private static void copyJson(JSONObject jSONObject, JSONObject jSONObject2) throws Exception {
        Iterator<String> itKeys = jSONObject.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            jSONObject2.put(next, jSONObject.get(next));
        }
    }

    private static JSONObject makeDecl(String str, String str2, JSONObject jSONObject) throws Exception {
        return new JSONObject().put("name", str).put("description", str2).put("parameters", jSONObject);
    }

    private static JSONObject objProps(String[] strArr, String[] strArr2, String[] strArr3) throws Exception {
        JSONObject jSONObject = new JSONObject();
        for (int i = 0; i < strArr.length; i++) {
            jSONObject.put(strArr[i], new JSONObject().put("type", "STRING").put("description", strArr2[i]));
        }
        JSONArray jSONArray = new JSONArray();
        for (String str : strArr3) {
            jSONArray.put(str);
        }
        return new JSONObject().put("type", "OBJECT").put("properties", jSONObject).put("required", jSONArray);
    }

    private static final class ApiResp {
        final String body;
        final int code;

        ApiResp(int i, String str) {
            this.code = i;
            this.body = str;
        }
    }
}
