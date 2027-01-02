package com.jarvis.assistant.builder;

import android.content.Context;
import com.jarvis.assistant.voice.SecurePrefsHelper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class GitHubBuilderClient {
    private static final String KEY_PAT = "gh_pat";
    private static final String KEY_USER = "gh_username";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String TAG = "GitHubBuilderClient";

    private GitHubBuilderClient() {
    }

    public static String getConfigJson(Context context) {
        try {
            String secret = SecurePrefsHelper.getSecret(context, KEY_PAT, PREFS, KEY_PAT);
            String secret2 = SecurePrefsHelper.getSecret(context, KEY_USER, PREFS, KEY_USER);
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("hasToken", (secret == null || secret.trim().isEmpty()) ? false : true);
            jSONObject.put("maskedToken", maskToken(secret));
            if (secret2 == null) {
                secret2 = "";
            }
            jSONObject.put("username", secret2);
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"hasToken\":false,\"maskedToken\":\"\",\"username\":\"\"}";
        }
    }

    public static String saveCredentials(Context context, String str, String str2) {
        if (str != null) {
            try {
                if (!str.trim().isEmpty()) {
                    SecurePrefsHelper.putSecret(context, KEY_USER, str.trim());
                }
            } catch (Throwable th) {
                return "{\"ok\":false,\"message\":\"Save failed: " + safe(th.getMessage()) + "\"}";
            }
        }
        if (str2 != null && !str2.trim().isEmpty()) {
            SecurePrefsHelper.putSecret(context, KEY_PAT, str2.trim());
        }
        return "{\"ok\":true,\"message\":\"GitHub credentials encrypted save ho gaye.\"}";
    }

    public static String checkToken(Context context) {
        try {
            String token = getToken(context);
            if (token.isEmpty()) {
                return "{\"ok\":false,\"message\":\"Pehle GitHub token save karein.\"}";
            }
            ApiResp apiRespRequest = request("GET", "https://api.github.com/user", token, null);
            if (apiRespRequest.code >= 400) {
                return "{\"ok\":false,\"message\":\"Token invalid (HTTP " + apiRespRequest.code + ")\"}";
            }
            String strOptString = new JSONObject(apiRespRequest.body).optString("login", "");
            if (!strOptString.isEmpty()) {
                SecurePrefsHelper.putSecret(context, KEY_USER, strOptString);
            }
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("ok", true);
            jSONObject.put("login", strOptString);
            jSONObject.put("scopes", apiRespRequest.scopes);
            jSONObject.put("message", "Connected as @" + strOptString + (apiRespRequest.scopes.isEmpty() ? "" : " (scopes: " + apiRespRequest.scopes + ")"));
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"ok\":false,\"message\":\"Network/Token check error: " + safe(th.getMessage()) + "\"}";
        }
    }

    public static String listRepos(Context context) {
        try {
            String token = getToken(context);
            if (token.isEmpty()) {
                return "{\"ok\":false,\"message\":\"Pehle GitHub token save karein.\"}";
            }
            ApiResp apiRespRequest = request("GET", "https://api.github.com/user/repos?sort=updated&per_page=20", token, null);
            if (apiRespRequest.code >= 400) {
                return "{\"ok\":false,\"message\":\"Repo list failed (HTTP " + apiRespRequest.code + ")\"}";
            }
            JSONArray jSONArray = new JSONArray(apiRespRequest.body);
            JSONArray jSONArray2 = new JSONArray();
            for (int i = 0; i < jSONArray.length(); i++) {
                JSONObject jSONObjectOptJSONObject = jSONArray.optJSONObject(i);
                if (jSONObjectOptJSONObject != null) {
                    JSONObject jSONObject = new JSONObject();
                    jSONObject.put("name", jSONObjectOptJSONObject.optString("name", ""));
                    jSONObject.put("fullName", jSONObjectOptJSONObject.optString("full_name", ""));
                    jSONObject.put("private", jSONObjectOptJSONObject.optBoolean("private", false));
                    jSONObject.put("defaultBranch", jSONObjectOptJSONObject.optString("default_branch", "main"));
                    jSONArray2.put(jSONObject);
                }
            }
            JSONObject jSONObject2 = new JSONObject();
            jSONObject2.put("ok", true);
            jSONObject2.put("count", jSONArray2.length());
            jSONObject2.put("repos", jSONArray2);
            jSONObject2.put("message", jSONArray2.length() + " repos mile.");
            return jSONObject2.toString();
        } catch (Throwable th) {
            return "{\"ok\":false,\"message\":\"List repos error: " + safe(th.getMessage()) + "\"}";
        }
    }

    public static String createRepo(Context context, String str, boolean z) {
        String string;
        try {
            String token = getToken(context);
            if (token.isEmpty()) {
                string = "{\"ok\":false,\"message\":\"Pehle GitHub token save karein.\"}";
            } else {
                String strSanitizeRepoName = sanitizeRepoName(str);
                if (strSanitizeRepoName.isEmpty()) {
                    string = "{\"ok\":false,\"message\":\"Valid repo naam dein.\"}";
                } else {
                    JSONObject jSONObject = new JSONObject();
                    jSONObject.put("name", strSanitizeRepoName);
                    jSONObject.put("description", "Created by Yunay AI Builder");
                    jSONObject.put("private", z);
                    jSONObject.put("auto_init", true);
                    ApiResp apiRespRequest = request("POST", "https://api.github.com/user/repos", token, jSONObject.toString());
                    if (apiRespRequest.code >= 400) {
                        string = "{\"ok\":false,\"message\":\"Create repo failed (HTTP " + apiRespRequest.code + ")\"}";
                    } else {
                        JSONObject jSONObject2 = new JSONObject(apiRespRequest.body);
                        JSONObject jSONObject3 = new JSONObject();
                        jSONObject3.put("ok", true);
                        jSONObject3.put("name", jSONObject2.optString("name", strSanitizeRepoName));
                        jSONObject3.put("fullName", jSONObject2.optString("full_name", strSanitizeRepoName));
                        jSONObject3.put("message", "Repo '" + strSanitizeRepoName + "' ban gaya!");
                        string = jSONObject3.toString();
                    }
                }
            }
            return string;
        } catch (Throwable th) {
            return "{\"ok\":false,\"message\":\"Create repo error: " + safe(th.getMessage()) + "\"}";
        }
    }

    public static String deleteRepo(Context context, String str, boolean z) {
        if (!z) {
            return "{\"ok\":false,\"needsConfirmation\":true,\"message\":\"Repo delete karne se pehle confirmation zaroori hai.\"}";
        }
        try {
            String token = getToken(context);
            if (token.isEmpty()) {
                return "{\"ok\":false,\"message\":\"Pehle GitHub token save karein.\"}";
            }
            String strSanitizeRepoName = sanitizeRepoName(str);
            String strTrim = SecurePrefsHelper.getSecret(context, KEY_USER, PREFS, KEY_USER).trim();
            if (strTrim.isEmpty()) {
                ApiResp apiRespRequest = request("GET", "https://api.github.com/user", token, null);
                if (apiRespRequest.code < 400) {
                    strTrim = new JSONObject(apiRespRequest.body).optString("login", "");
                }
            }
            if (strTrim.isEmpty() || strSanitizeRepoName.isEmpty()) {
                return "{\"ok\":false,\"message\":\"Owner ya repo naam missing hai.\"}";
            }
            ApiResp apiRespRequest2 = request("DELETE", "https://api.github.com/repos/" + strTrim + "/" + strSanitizeRepoName, token, null);
            if (apiRespRequest2.code == 204 || apiRespRequest2.code < 300) {
                return "{\"ok\":true,\"message\":\"Repo '" + strTrim + "/" + strSanitizeRepoName + "' delete ho gaya.\"}";
            }
            return "{\"ok\":false,\"message\":\"Delete failed (HTTP " + apiRespRequest2.code + "). Token me delete_repo scope check karein.\"}";
        } catch (Throwable th) {
            return "{\"ok\":false,\"message\":\"Delete repo error: " + safe(th.getMessage()) + "\"}";
        }
    }

    public static String getToken(Context context) {
        return SecurePrefsHelper.getSecret(context, KEY_PAT, PREFS, KEY_PAT).trim();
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
        String headerField = httpURLConnection.getHeaderField("X-OAuth-Scopes");
        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        String str5 = errorStream != null ? new String(readAll(errorStream), StandardCharsets.UTF_8) : "";
        if (headerField == null) {
            headerField = "";
        }
        return new ApiResp(responseCode, str5, headerField);
    }

    private static byte[] readAll(InputStream inputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[4096];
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

    private static String sanitizeRepoName(String str) {
        return str == null ? "" : str.trim().replaceAll("[^a-zA-Z0-9._-]", "-");
    }

    private static String maskToken(String str) {
        if (str == null || str.trim().length() < 8) {
            return "";
        }
        String strTrim = str.trim();
        return strTrim.substring(0, 4) + "..." + strTrim.substring(strTrim.length() - 4);
    }

    private static String safe(String str) {
        return str == null ? "" : str.replace("\"", "'");
    }

    private static final class ApiResp {
        final String body;
        final int code;
        final String scopes;

        ApiResp(int i, String str, String str2) {
            this.code = i;
            this.body = str;
            this.scopes = str2;
        }
    }
}
