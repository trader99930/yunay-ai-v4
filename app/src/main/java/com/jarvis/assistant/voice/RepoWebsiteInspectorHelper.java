package com.jarvis.assistant.voice;

import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class RepoWebsiteInspectorHelper {
    private static final String KEY_PAT = "gh_pat";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String TAG = "RepoWebsiteInspector";

    private RepoWebsiteInspectorHelper() {
    }

    public static JSONObject inspectGitHubRepo(Context context, String str, String str2) throws Exception {
        String strOptString;
        JSONObject jSONObject = new JSONObject();
        String repoSlug = parseRepoSlug(str);
        if (repoSlug.isEmpty()) {
            jSONObject.put("success", false);
            jSONObject.put("message", "Invalid GitHub repo name or URL.");
            return jSONObject;
        }
        String strTrim = SecurePrefsHelper.getSecret(context, KEY_PAT, PREFS, KEY_PAT).trim();
        JSONObject jSONObjectGhGetJson = ghGetJson("https://api.github.com/repos/" + repoSlug, strTrim);
        if (str2 != null && !str2.trim().isEmpty()) {
            strOptString = str2.trim();
        } else {
            strOptString = jSONObjectGhGetJson.optString("default_branch", "main");
        }
        JSONArray jSONArrayOptJSONArray = ghGetJson("https://api.github.com/repos/" + repoSlug + "/git/trees/" + strOptString + "?recursive=1", strTrim).optJSONArray("tree");
        JSONArray jSONArray = new JSONArray();
        ArrayList arrayList = new ArrayList();
        if (jSONArrayOptJSONArray != null) {
            for (int i = 0; i < jSONArrayOptJSONArray.length(); i++) {
                JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i);
                if (jSONObjectOptJSONObject != null && "blob".equals(jSONObjectOptJSONObject.optString("type"))) {
                    String strOptString2 = jSONObjectOptJSONObject.optString("path", "");
                    if (!strOptString2.contains("node_modules/") && !strOptString2.contains("__pycache__/") && !strOptString2.endsWith(".pyc")) {
                        if (jSONArray.length() < 120) {
                            jSONArray.put(strOptString2);
                        }
                        if (isKeyFile(strOptString2)) {
                            arrayList.add(strOptString2);
                        }
                    }
                }
            }
        }
        JSONObject jSONObject2 = new JSONObject();
        int length = 0;
        int i2 = 0;
        while (true) {
            int i3 = i2;
            if (i3 >= arrayList.size() || length >= 12000) {
                break;
            }
            String str3 = (String) arrayList.get(i3);
            try {
                String strReplaceAll = ghGetJson("https://api.github.com/repos/" + repoSlug + "/contents/" + str3 + "?ref=" + strOptString, strTrim).optString("content", "").replaceAll("\\s+", "");
                if (!strReplaceAll.isEmpty()) {
                    String str4 = new String(Base64.decode(strReplaceAll, 0), StandardCharsets.UTF_8);
                    if (str4.length() > 2200) {
                        str4 = str4.substring(0, 2200) + "\n... [truncated]";
                    }
                    jSONObject2.put(str3, str4);
                    length += str4.length();
                }
            } catch (Throwable th) {
            }
            i2 = i3 + 1;
        }
        jSONObject.put("success", true);
        jSONObject.put("repo", repoSlug);
        jSONObject.put("branch", strOptString);
        jSONObject.put("private", jSONObjectGhGetJson.optBoolean("private", false));
        jSONObject.put("language", jSONObjectGhGetJson.optString("language", ""));
        jSONObject.put("description", jSONObjectGhGetJson.optString("description", ""));
        jSONObject.put("files", jSONArray);
        jSONObject.put("keyFileSnippets", jSONObject2);
        jSONObject.put("message", "Inspected repo " + repoSlug + " (" + jSONArray.length() + " files).");
        return jSONObject;
    }

    public static JSONObject inspectWebsite(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        String strTrim = str == null ? "" : str.trim();
        if (strTrim.isEmpty()) {
            jSONObject.put("success", false);
            jSONObject.put("message", "URL is required.");
            return jSONObject;
        }
        String str2 = (strTrim.startsWith("http://") || strTrim.startsWith("https://")) ? strTrim : "https://" + strTrim;
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str2).openConnection();
        httpURLConnection.setRequestMethod("GET");
        httpURLConnection.setConnectTimeout(15000);
        httpURLConnection.setReadTimeout(20000);
        httpURLConnection.setInstanceFollowRedirects(true);
        httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 YunayAI-Inspector");
        int responseCode = httpURLConnection.getResponseCode();
        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        String str3 = errorStream != null ? new String(readAll(errorStream), StandardCharsets.UTF_8) : "";
        String str4 = str3.length() > 10000 ? str3.substring(0, 10000) + "\n... [truncated]" : str3;
        jSONObject.put("success", responseCode < 400);
        jSONObject.put("url", str2);
        jSONObject.put("httpStatus", responseCode);
        jSONObject.put("contentType", httpURLConnection.getContentType());
        jSONObject.put("htmlSnippet", str4);
        jSONObject.put("message", "Fetched " + str2 + " (HTTP " + responseCode + ", " + str3.length() + " bytes).");
        return jSONObject;
    }

    private static boolean isKeyFile(String str) {
        String lowerCase = str.toLowerCase(Locale.US);
        return lowerCase.equals("readme.md") || lowerCase.endsWith("package.json") || lowerCase.endsWith("requirements.txt") || lowerCase.endsWith("main.py") || lowerCase.endsWith("components.py") || lowerCase.endsWith("risk_manager.py") || lowerCase.endsWith("app.jsx") || lowerCase.endsWith("app2.jsx") || lowerCase.endsWith("index.html") || lowerCase.endsWith("vercel.json") || lowerCase.endsWith("androidmanifest.xml");
    }

    private static String parseRepoSlug(String str) {
        if (str == null) {
            return "";
        }
        String strReplace = str.trim().replace("https://github.com/", "").replace("http://github.com/", "");
        if (strReplace.endsWith(".git")) {
            strReplace = strReplace.substring(0, strReplace.length() - 4);
        }
        while (strReplace.endsWith("/")) {
            strReplace = strReplace.substring(0, strReplace.length() - 1);
        }
        String[] strArrSplit = strReplace.split("/");
        if (strArrSplit.length >= 2) {
            return strArrSplit[0] + "/" + strArrSplit[1];
        }
        return "";
    }

    private static JSONObject ghGetJson(String str, String str2) throws Exception {
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
        httpURLConnection.setRequestMethod("GET");
        httpURLConnection.setConnectTimeout(15000);
        httpURLConnection.setReadTimeout(20000);
        httpURLConnection.setRequestProperty("Accept", "application/vnd.github+json");
        httpURLConnection.setRequestProperty("User-Agent", "Yunay-AI-Inspector");
        if (str2 != null && !str2.isEmpty()) {
            httpURLConnection.setRequestProperty("Authorization", "Bearer " + str2);
        }
        int responseCode = httpURLConnection.getResponseCode();
        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        String str3 = errorStream != null ? new String(readAll(errorStream), StandardCharsets.UTF_8) : "{}";
        if (responseCode >= 400) {
            throw new Exception("GitHub HTTP " + responseCode + ": " + str3);
        }
        return new JSONObject(str3);
    }

    private static byte[] readAll(InputStream inputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (true) {
                int i = inputStream.read(bArr);
                if (i != -1) {
                    byteArrayOutputStream.write(bArr, 0, i);
                } else {
                    return byteArrayOutputStream.toByteArray();
                }
            }
        } finally {
            inputStream.close();
        }
    }
}
