package com.jarvis.assistant.voice;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import android.security.keystore.KeyGenParameterSpec;
import android.util.Base64;
import android.util.Log;
import com.jarvis.assistant.builder.GitHubCloudBuildHelper;
import com.jarvis.assistant.builder.GitHubCodeBuilder;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.util.Iterator;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class ProjectBuilderHelper {
    private static final String KEY_LAST_PROJECT = "last_project_name";
    private static final String KEY_PAT = "gh_pat";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String TAG = "ProjectBuilderHelper";

    private ProjectBuilderHelper() {
    }

    public static String getProjectStudioConfigJson(Context context) {
        boolean z = false;
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS, 0);
            String secret = SecurePrefsHelper.getSecret(context, KEY_PAT, PREFS, KEY_PAT);
            String string = sharedPreferences.getString(KEY_LAST_PROJECT, "my_yunay_app");
            JSONObject jSONObject = new JSONObject();
            if (secret != null && !secret.trim().isEmpty()) {
                z = true;
            }
            jSONObject.put("hasToken", z);
            jSONObject.put("maskedToken", maskToken(secret));
            jSONObject.put("lastProject", string);
            jSONObject.put("baseDir", resolveBaseDir(context).getAbsolutePath());
            return jSONObject.toString();
        } catch (Throwable th) {
            return "{\"hasToken\":false,\"lastProject\":\"my_yunay_app\"}";
        }
    }

    public static void saveGitHubToken(Context context, String str) {
        if (context != null) {
            SecurePrefsHelper.putSecret(context, KEY_PAT, str == null ? "" : str.trim());
            context.getSharedPreferences(PREFS, 0).edit().remove(KEY_PAT).apply();
        }
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("type", "OBJECT");
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("project_name", strProp("Folder/project name (e.g. calculator_app)"));
                jSONObject2.put("files", arrProp("Array of {filename, content} objects (e.g. index.html, main.py)"));
                jSONObject2.put("filename", strProp("Single file name if only one file (e.g. index.html or app.py)"));
                jSONObject2.put("content", strProp("Content for single file"));
                jSONObject2.put("make_zip", boolProp("Create .zip archive (default true)"));
                jSONObject2.put("build_apk", boolProp("Build installable .apk if HTML project (default true)"));
                jSONObject2.put("github_repo", strProp("Optional new GitHub repo name to create and upload files to"));
                jSONObject.put("properties", jSONObject2);
                jSONObject.put("required", new JSONArray().put("project_name"));
                jSONArray.put(makeDecl("create_project_files", "Create a project folder with .py, .html, .css, .js or any code files, optionally create a .zip, build an installable .apk (for HTML), and push to a new GitHub repo.", jSONObject));
                JSONObject jSONObject3 = new JSONObject();
                jSONObject3.put("type", "OBJECT");
                JSONObject jSONObject4 = new JSONObject();
                jSONObject4.put("project_name", strProp("Existing project folder name"));
                jSONObject3.put("properties", jSONObject4);
                jSONObject3.put("required", new JSONArray().put("project_name"));
                jSONArray.put(makeDecl("build_project_apk", "Package an existing project folder into .zip and build a signed .apk (for HTML projects).", jSONObject3));
                JSONObject jSONObject5 = new JSONObject();
                jSONObject5.put("type", "OBJECT");
                JSONObject jSONObject6 = new JSONObject();
                jSONObject6.put("project_name", strProp("Project folder name"));
                jSONObject6.put("command", strProp("Shell command to run inside Termux in the project folder"));
                jSONObject5.put("properties", jSONObject6);
                jSONObject5.put("required", new JSONArray().put("project_name").put("command"));
                jSONArray.put(makeDecl("run_termux_build", "Open Termux and automatically type & run a build or python command inside the project folder.", jSONObject5));
                JSONObject jSONObject7 = new JSONObject();
                jSONObject7.put("type", "OBJECT");
                JSONObject jSONObject8 = new JSONObject();
                jSONObject8.put("project_name", strProp("Project folder name to upload"));
                jSONObject8.put("repo_name", strProp("New GitHub repository name"));
                jSONObject8.put("is_private", boolProp("Create private repo (default false)"));
                jSONObject7.put("properties", jSONObject8);
                jSONObject7.put("required", new JSONArray().put("project_name").put("repo_name"));
                jSONArray.put(makeDecl("create_github_repo_and_push", "Create a new GitHub repository using the saved token and upload all files from the project folder.", jSONObject7));
                JSONObject jSONObject9 = new JSONObject();
                jSONObject9.put("type", "OBJECT");
                JSONObject jSONObject10 = new JSONObject();
                jSONObject10.put("repo", strProp("GitHub repo URL or owner/name (e.g. trader99930/bsm--delta)"));
                jSONObject10.put("branch", strProp("Optional branch name"));
                jSONObject9.put("properties", jSONObject10);
                jSONObject9.put("required", new JSONArray().put("repo"));
                jSONArray.put(makeDecl("inspect_github_repo", "Read a GitHub repository's file structure and key source files (supports private repos via saved token) so you can explain the setup and point out bugs or improvements.", jSONObject9));
                JSONObject jSONObject11 = new JSONObject();
                jSONObject11.put("type", "OBJECT");
                JSONObject jSONObject12 = new JSONObject();
                jSONObject12.put("url", strProp("Website URL to inspect (e.g. https://yunayverma.vercel.app/)"));
                jSONObject11.put("properties", jSONObject12);
                jSONObject11.put("required", new JSONArray().put("url"));
                jSONArray.put(makeDecl("inspect_website", "Fetch and inspect a live website's HTML and frontend setup to explain how it works and what issues exist.", jSONObject11));
                YunayFeaturesHelper.appendToolDeclarations(jSONArray);
                CricketFantasyHelper.appendToolDeclarations(jSONArray);
                GitHubCodeBuilder.appendToolDeclarations(jSONArray);
                GitHubCloudBuildHelper.appendToolDeclarations(jSONArray);
                InternalAudioCaptureHelper.appendToolDeclarations(jSONArray);
                DailyNotesHelper.appendToolDeclarations(jSONArray);
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations failed", th);
            }
        }
    }

    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        boolean z = false;
        if (context == null || str == null || jSONObject2 == null) {
            return false;
        }
        try {
            if ("create_project_files".equals(str)) {
                copyJson(createProjectInternal(context, jSONObject), jSONObject2);
                return true;
            }
            if ("build_project_apk".equals(str)) {
                copyJson(buildZipAndApkInternal(context, jSONObject != null ? jSONObject.optString("project_name", "") : ""), jSONObject2);
                return true;
            }
            if ("run_termux_build".equals(str)) {
                copyJson(runTermuxCommandInternal(context, jSONObject != null ? jSONObject.optString("project_name", "my_yunay_app") : "my_yunay_app", jSONObject != null ? jSONObject.optString("command", "") : ""), jSONObject2);
                return true;
            }
            if ("create_github_repo_and_push".equals(str)) {
                String strOptString = jSONObject != null ? jSONObject.optString("project_name", "my_yunay_app") : "my_yunay_app";
                String strOptString2 = jSONObject != null ? jSONObject.optString("repo_name", strOptString) : strOptString;
                if (jSONObject != null && jSONObject.optBoolean("is_private", false)) {
                    z = true;
                }
                copyJson(createGitHubRepoInternal(context, strOptString, strOptString2, z, true), jSONObject2);
                return true;
            }
            if ("inspect_github_repo".equals(str)) {
                copyJson(RepoWebsiteInspectorHelper.inspectGitHubRepo(context, jSONObject != null ? jSONObject.optString("repo", "") : "", jSONObject != null ? jSONObject.optString("branch", "") : ""), jSONObject2);
                return true;
            }
            if (!"inspect_website".equals(str)) {
                return YunayFeaturesHelper.handleAiTool(context, str, jSONObject, jSONObject2) || CricketFantasyHelper.handleAiTool(str, jSONObject, jSONObject2) || GitHubCodeBuilder.handleAiTool(context, str, jSONObject, jSONObject2) || GitHubCloudBuildHelper.handleAiTool(context, str, jSONObject, jSONObject2) || InternalAudioCaptureHelper.handleAiTool(context, str, jSONObject, jSONObject2) || DailyNotesHelper.handleAiTool(context, str, jSONObject, jSONObject2);
            }
            copyJson(RepoWebsiteInspectorHelper.inspectWebsite(jSONObject != null ? jSONObject.optString("url", "") : ""), jSONObject2);
            return true;
        } catch (Throwable th) {
            Log.e(TAG, "handleAiTool error: " + str, th);
            try {
                jSONObject2.put("success", false);
                jSONObject2.put("message", "Error: " + th.getMessage());
                return true;
            } catch (Throwable th2) {
                return true;
            }
        }
    }

    public static String runProjectStudioActionJson(Context context, String str) {
        String string;
        try {
            if (str == null) {
                str = "{}";
            }
            JSONObject jSONObject = new JSONObject(str);
            String strOptString = jSONObject.optString("action", "create");
            if ("create".equals(strOptString)) {
                string = createProjectInternal(context, jSONObject).toString();
            } else if ("termux".equals(strOptString)) {
                string = runTermuxCommandInternal(context, jSONObject.optString("project_name", "my_yunay_app"), jSONObject.optString("command", "")).toString();
            } else if ("github".equals(strOptString)) {
                string = createGitHubRepoInternal(context, jSONObject.optString("project_name", "my_yunay_app"), jSONObject.optString("repo_name", jSONObject.optString("project_name", "my_yunay_app")), jSONObject.optBoolean("is_private", false), true).toString();
            } else {
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("success", false);
                jSONObject2.put("message", "Unknown action: " + strOptString);
                string = jSONObject2.toString();
            }
            return string;
        } catch (Throwable th) {
            return "{\"success\":false,\"message\":\"" + safeStr(th.getMessage()) + "\"}";
        }
    }

    private static JSONObject createProjectInternal(Context context, JSONObject jSONObject) throws Exception {
        int i;
        File file;
        File file2;
        String strOptString;
        JSONObject jSONObject2 = new JSONObject();
        if (jSONObject == null) {
            jSONObject = new JSONObject();
        }
        String strSanitizeName = sanitizeName(jSONObject.optString("project_name", "my_yunay_app"), "my_yunay_app");
        context.getSharedPreferences(PREFS, 0).edit().putString(KEY_LAST_PROJECT, strSanitizeName).apply();
        File fileResolveBaseDir = resolveBaseDir(context);
        File file3 = new File(fileResolveBaseDir, strSanitizeName);
        if (!file3.exists()) {
            file3.mkdirs();
        }
        JSONArray jSONArrayOptJSONArray = jSONObject.optJSONArray("files");
        if (jSONArrayOptJSONArray != null) {
            i = 0;
            for (int i2 = 0; i2 < jSONArrayOptJSONArray.length(); i2++) {
                JSONObject jSONObjectOptJSONObject = jSONArrayOptJSONArray.optJSONObject(i2);
                if (jSONObjectOptJSONObject != null) {
                    String strSanitizeRelPath = sanitizeRelPath(jSONObjectOptJSONObject.optString("filename", ""));
                    if (!strSanitizeRelPath.isEmpty()) {
                        writeFileUtf8(new File(file3, strSanitizeRelPath), jSONObjectOptJSONObject.optString("content", ""));
                        i++;
                    }
                }
            }
        } else {
            i = 0;
        }
        String strSanitizeRelPath2 = sanitizeRelPath(jSONObject.optString("filename", ""));
        if (!strSanitizeRelPath2.isEmpty()) {
            writeFileUtf8(new File(file3, strSanitizeRelPath2), jSONObject.optString("content", ""));
            i++;
        }
        if (i == 0 && file3.listFiles() == null) {
            writeFileUtf8(new File(file3, "index.html"), "<!DOCTYPE html><html><body><h2>" + strSanitizeName + "</h2></body></html>");
        }
        boolean zOptBoolean = jSONObject.optBoolean("make_zip", true);
        boolean zOptBoolean2 = jSONObject.optBoolean("build_apk", true);
        if (zOptBoolean) {
            File file4 = new File(fileResolveBaseDir, strSanitizeName + ".zip");
            zipFolder(file3, file4);
            file = file4;
        } else {
            file = null;
        }
        if (zOptBoolean2 && hasHtmlFiles(file3)) {
            file2 = new File(fileResolveBaseDir, strSanitizeName + ".apk");
            buildWebViewApk(context, strSanitizeName, file3, file2);
        } else {
            file2 = null;
        }
        String strTrim = jSONObject.optString("github_repo", "").trim();
        if (strTrim.isEmpty()) {
            strOptString = "";
        } else {
            strOptString = createGitHubRepoInternal(context, strSanitizeName, strTrim, false, true).optString("repoUrl", "");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Project '").append(strSanitizeName).append("' ready at ").append(file3.getAbsolutePath());
        if (file != null && file.exists()) {
            sb.append(" | ZIP: ").append(file.getName());
        }
        if (file2 != null && file2.exists()) {
            sb.append(" | APK: ").append(file2.getName());
        }
        if (!strOptString.isEmpty()) {
            sb.append(" | GitHub: ").append(strOptString);
        }
        jSONObject2.put("success", true);
        jSONObject2.put("message", sb.toString());
        jSONObject2.put("folderPath", file3.getAbsolutePath());
        if (file != null) {
            jSONObject2.put("zipPath", file.getAbsolutePath());
        }
        if (file2 != null && file2.exists()) {
            jSONObject2.put("apkPath", file2.getAbsolutePath());
        }
        if (!strOptString.isEmpty()) {
            jSONObject2.put("repoUrl", strOptString);
        }
        return jSONObject2;
    }

    private static JSONObject buildZipAndApkInternal(Context context, String str) throws Exception {
        String str2;
        boolean zExists = false;
        JSONObject jSONObject = new JSONObject();
        String strSanitizeName = sanitizeName(str, "my_yunay_app");
        File fileResolveBaseDir = resolveBaseDir(context);
        File file = new File(fileResolveBaseDir, strSanitizeName);
        if (!file.exists() || !file.isDirectory()) {
            jSONObject.put("success", false);
            jSONObject.put("message", "Project folder not found: " + file.getAbsolutePath());
            return jSONObject;
        }
        File file2 = new File(fileResolveBaseDir, strSanitizeName + ".zip");
        zipFolder(file, file2);
        File file3 = new File(fileResolveBaseDir, strSanitizeName + ".apk");
        if (hasHtmlFiles(file)) {
            buildWebViewApk(context, strSanitizeName, file, file3);
            zExists = file3.exists();
        }
        jSONObject.put("success", true);
        jSONObject.put("zipPath", file2.getAbsolutePath());
        if (zExists) {
            jSONObject.put("apkPath", file3.getAbsolutePath());
        }
        if (zExists) {
            str2 = "ZIP and APK built: " + file3.getAbsolutePath();
        } else {
            str2 = "ZIP built (" + file2.getAbsolutePath() + "). No index.html found for WebView APK; use Termux build for Python/native.";
        }
        jSONObject.put("message", str2);
        return jSONObject;
    }

    private static JSONObject runTermuxCommandInternal(Context context, String str, String str2) throws Exception {
        String str3;
        String str4;
        JSONObject jSONObject = new JSONObject();
        File file = new File(resolveBaseDir(context), sanitizeName(str, "my_yunay_app"));
        if (!file.exists()) {
            file.mkdirs();
        }
        if (str2 == null || str2.trim().isEmpty()) {
            str3 = "cd \"" + file.getAbsolutePath() + "\" && ls -la";
        } else {
            str3 = "cd \"" + file.getAbsolutePath() + "\" && " + str2.trim();
        }
        writeFileUtf8(new File(file, "build_termux.sh"), "#!/data/data/com.termux/files/usr/bin/bash\n" + str3 + "\n");
        Intent launchIntentForPackage = context.getPackageManager().getLaunchIntentForPackage("com.termux");
        if (launchIntentForPackage == null) {
            jSONObject.put("success", false);
            jSONObject.put("message", "Termux app (com.termux) is not installed.");
            return jSONObject;
        }
        launchIntentForPackage.addFlags(268435456);
        context.startActivity(launchIntentForPackage);
        Thread.sleep(1400L);
        AccessibilityService accessibilityService = getAccessibilityService();
        boolean zTryFallbackType = accessibilityService != null ? TermuxTypeHelper.tryFallbackType(accessibilityService, str3, null, true) : false;
        jSONObject.put("success", zTryFallbackType);
        jSONObject.put("command", str3);
        if (zTryFallbackType) {
            str4 = "Termux opened and executed: " + str3;
        } else {
            str4 = "Termux opened, command saved to build_termux.sh. Enable Yunay Accessibility if paste did not auto-run.";
        }
        jSONObject.put("message", str4);
        return jSONObject;
    }

    private static JSONObject createGitHubRepoInternal(Context context, String str, String str2, boolean z, boolean z2) throws Exception {
        JSONObject jSONObject = new JSONObject();
        String strTrim = SecurePrefsHelper.getSecret(context, KEY_PAT, PREFS, KEY_PAT).trim();
        if (strTrim.isEmpty()) {
            jSONObject.put("success", false);
            jSONObject.put("message", "GitHub Token save nahi hai. Project Studio me apna GitHub Token save karein.");
        } else {
            String strSanitizeName = sanitizeName(str, "my_yunay_app");
            String strSanitizeName2 = sanitizeName(str2, strSanitizeName);
            File file = new File(resolveBaseDir(context), strSanitizeName);
            if (!file.exists()) {
                jSONObject.put("success", false);
                jSONObject.put("message", "Project folder not found: " + file.getAbsolutePath());
            } else {
                String strOptString = ghApi("GET", "https://api.github.com/user", strTrim, null).optString("login", "");
                if (strOptString.isEmpty()) {
                    jSONObject.put("success", false);
                    jSONObject.put("message", "GitHub token invalid or expired.");
                } else {
                    JSONObject jSONObject2 = new JSONObject();
                    jSONObject2.put("name", strSanitizeName2);
                    jSONObject2.put("description", "Created by Yunay AI Project Studio");
                    jSONObject2.put("private", z);
                    jSONObject2.put("auto_init", true);
                    ghApiAllow422("POST", "https://api.github.com/user/repos", strTrim, jSONObject2);
                    int iUploadDirToGitHub = uploadDirToGitHub(strOptString, strSanitizeName2, strTrim, file, "");
                    if (z2) {
                        ghPutFile(strOptString, strSanitizeName2, strTrim, ".github/workflows/release.yml", ("name: Build Project Release\non:\n  workflow_dispatch:\n  push:\n    tags:\n      - 'v*'\npermissions:\n  contents: write\njobs:\n  release:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - name: Zip project\n        run: zip -r " + strSanitizeName2 + ".zip . -x '.git/*'\n      - uses: softprops/action-gh-release@v2\n        with:\n          tag_name: ${{ github.ref_name }}\n          files: " + strSanitizeName2 + ".zip\n").getBytes(StandardCharsets.UTF_8));
                    }
                    String str3 = "https://github.com/" + strOptString + "/" + strSanitizeName2;
                    jSONObject.put("success", true);
                    jSONObject.put("repoUrl", str3);
                    jSONObject.put("uploadedFiles", iUploadDirToGitHub);
                    jSONObject.put("message", "GitHub repo ready (" + str3 + "), " + iUploadDirToGitHub + " files uploaded.");
                }
            }
        }
        return jSONObject;
    }

    private static int uploadDirToGitHub(String str, String str2, String str3, File file, String str4) throws Exception {
        int i = 0;
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return 0;
        }
        int i2 = 0;
        while (true) {
            int iUploadDirToGitHub = i;
            if (i2 >= fileArrListFiles.length) {
                return iUploadDirToGitHub;
            }
            File file2 = fileArrListFiles[i2];
            String name = str4.isEmpty() ? file2.getName() : str4 + "/" + file2.getName();
            if (file2.isDirectory()) {
                iUploadDirToGitHub += uploadDirToGitHub(str, str2, str3, file2, name);
            } else if (file2.isFile() && file2.length() < 20971520) {
                ghPutFile(str, str2, str3, name, readAllBytes(new FileInputStream(file2)));
                iUploadDirToGitHub++;
            }
            i = iUploadDirToGitHub;
            i2++;
        }
    }

    private static void ghPutFile(String str, String str2, String str3, String str4, byte[] bArr) throws Exception {
        String str5 = "https://api.github.com/repos/" + str + "/" + str2 + "/contents/" + str4;
        String strOptString = "";
        try {
            strOptString = ghApi("GET", str5, str3, null).optString("sha", "");
        } catch (Throwable th) {
        }
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("message", "Upload " + str4 + " via Yunay AI");
        jSONObject.put("content", Base64.encodeToString(bArr, 2));
        if (!strOptString.isEmpty()) {
            jSONObject.put("sha", strOptString);
        }
        ghApi("PUT", str5, str3, jSONObject);
    }

    private static JSONObject ghApi(String str, String str2, String str3, JSONObject jSONObject) throws Exception {
        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str2).openConnection();
        httpURLConnection.setRequestMethod(str);
        httpURLConnection.setConnectTimeout(15000);
        httpURLConnection.setReadTimeout(20000);
        httpURLConnection.setRequestProperty("Authorization", "Bearer " + str3);
        httpURLConnection.setRequestProperty("Accept", "application/vnd.github+json");
        httpURLConnection.setRequestProperty("User-Agent", "Yunay-AI-Studio");
        if (jSONObject != null) {
            httpURLConnection.setDoOutput(true);
            httpURLConnection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = jSONObject.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream outputStream = httpURLConnection.getOutputStream();
            outputStream.write(bytes);
            outputStream.close();
        }
        int responseCode = httpURLConnection.getResponseCode();
        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
        String str4 = errorStream != null ? new String(readAllBytes(errorStream), StandardCharsets.UTF_8) : "{}";
        if (responseCode >= 400) {
            throw new Exception("HTTP " + responseCode + ": " + str4);
        }
        if (str4.isEmpty()) {
            str4 = "{}";
        }
        return new JSONObject(str4);
    }

    private static void ghApiAllow422(String str, String str2, String str3, JSONObject jSONObject) throws Exception {
        try {
            ghApi(str, str2, str3, jSONObject);
        } catch (Exception e) {
            if (e.getMessage() == null || !e.getMessage().contains("HTTP 422")) {
                throw e;
            }
        }
    }

    private static void buildWebViewApk(Context context, String str, File file, File file2) throws Exception {
        byte[] asset = readAsset(context, "webview_template.apk");
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (!keyStore.containsAlias("yunay_webapp_signer")) {
            KeyGenParameterSpec keyGenParameterSpecBuild = new KeyGenParameterSpec.Builder("yunay_webapp_signer", 4).setKeySize(2048).setDigests("SHA-256").setSignaturePaddings("PKCS1").build();
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
            keyPairGenerator.initialize(keyGenParameterSpecBuild);
            keyPairGenerator.generateKeyPair();
        }
        PrivateKey privateKey = (PrivateKey) keyStore.getKey("yunay_webapp_signer", null);
        byte[] encoded = keyStore.getCertificate("yunay_webapp_signer").getEncoded();
        String str2 = String.format(Locale.US, "%08x", Integer.valueOf(str.hashCode()));
        byte[] bytes = "com.yunay.app00000001".getBytes(StandardCharsets.UTF_16LE);
        byte[] bytes2 = ("com.yunay.app" + str2).getBytes(StandardCharsets.UTF_16LE);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(asset));
        ZipOutputStream zipOutputStream = new ZipOutputStream(byteArrayOutputStream);
        while (true) {
            ZipEntry nextEntry = zipInputStream.getNextEntry();
            if (nextEntry != null) {
                String name = nextEntry.getName();
                if (!name.startsWith("assets/www/")) {
                    byte[] allBytesNoClose = readAllBytesNoClose(zipInputStream);
                    if ("AndroidManifest.xml".equals(name)) {
                        allBytesNoClose = replaceBytes(allBytesNoClose, bytes, bytes2);
                    }
                    zipOutputStream.putNextEntry(new ZipEntry(name));
                    zipOutputStream.write(allBytesNoClose);
                    zipOutputStream.closeEntry();
                }
            } else {
                zipInputStream.close();
                addWebAssetsToZip(file, file, zipOutputStream, new File(file, "index.html").exists());
                zipOutputStream.close();
                byte[] bArrSignApkV2 = ApkV2Signer.signApkV2(byteArrayOutputStream.toByteArray(), privateKey, encoded);
                FileOutputStream fileOutputStream = new FileOutputStream(file2);
                fileOutputStream.write(bArrSignApkV2);
                fileOutputStream.close();
                return;
            }
        }
    }

    private static boolean addWebAssetsToZip(File file, File file2, ZipOutputStream zipOutputStream, boolean z) throws Exception {
        File[] fileArrListFiles = file2.listFiles();
        if (fileArrListFiles != null) {
            for (File file3 : fileArrListFiles) {
                if (file3.isDirectory()) {
                    z = addWebAssetsToZip(file, file3, zipOutputStream, z);
                } else if (file3.isFile()) {
                    String path = file.toURI().relativize(file3.toURI()).getPath();
                    byte[] allBytes = readAllBytes(new FileInputStream(file3));
                    zipOutputStream.putNextEntry(new ZipEntry("assets/www/" + path));
                    zipOutputStream.write(allBytes);
                    zipOutputStream.closeEntry();
                    if (!z && path.toLowerCase(Locale.US).endsWith(".html")) {
                        zipOutputStream.putNextEntry(new ZipEntry("assets/www/index.html"));
                        zipOutputStream.write(allBytes);
                        zipOutputStream.closeEntry();
                        z = true;
                    }
                }
            }
        }
        return z;
    }

    private static boolean hasHtmlFiles(File file) {
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return false;
        }
        for (int i = 0; i < fileArrListFiles.length; i++) {
            if (fileArrListFiles[i].isDirectory() && hasHtmlFiles(fileArrListFiles[i])) {
                return true;
            }
            if (fileArrListFiles[i].isFile() && fileArrListFiles[i].getName().toLowerCase(Locale.US).endsWith(".html")) {
                return true;
            }
        }
        return false;
    }

    private static void zipFolder(File file, File file2) throws Exception {
        ZipOutputStream zipOutputStream = new ZipOutputStream(new FileOutputStream(file2));
        zipRec(file, file, zipOutputStream);
        zipOutputStream.close();
    }

    private static void zipRec(File file, File file2, ZipOutputStream zipOutputStream) throws Exception {
        File[] fileArrListFiles = file2.listFiles();
        if (fileArrListFiles != null) {
            for (File file3 : fileArrListFiles) {
                String path = file.toURI().relativize(file3.toURI()).getPath();
                if (file3.isDirectory()) {
                    zipRec(file, file3, zipOutputStream);
                } else if (file3.isFile()) {
                    zipOutputStream.putNextEntry(new ZipEntry(path));
                    zipOutputStream.write(readAllBytes(new FileInputStream(file3)));
                    zipOutputStream.closeEntry();
                }
            }
        }
    }

    private static AccessibilityService getAccessibilityService() {
        Object objInvoke = Class.forName("com.jarvis.assistant.automation.accessibility.JarvisAccessibilityService").getMethod("access$getInstance$cp", new Class[0]).invoke(null, new Object[0]);
        if (objInvoke instanceof AccessibilityService) {
            return (AccessibilityService) objInvoke;
        }
        return null;
    }

    private static File resolveBaseDir(Context context) {
        File externalFilesDir;
        try {
            externalFilesDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "YunayProjects");
            if ((!externalFilesDir.exists() && !externalFilesDir.mkdirs()) || !externalFilesDir.canWrite()) {
                externalFilesDir = context.getExternalFilesDir("YunayProjects");
                if (externalFilesDir != null) {
                    if (!externalFilesDir.exists()) {
                        externalFilesDir.mkdirs();
                    }
                } else {
                    externalFilesDir = new File(context.getFilesDir(), "YunayProjects");
                    if (!externalFilesDir.exists()) {
                        externalFilesDir.mkdirs();
                    }
                }
            }
        } catch (Throwable th) {
        }
        return externalFilesDir;
    }

    private static byte[] readAsset(Context context, String str) throws Exception {
        return readAllBytes(context.getAssets().open(str));
    }

    private static byte[] readAllBytes(InputStream inputStream) throws Exception {
        try {
            return readAllBytesNoClose(inputStream);
        } finally {
            inputStream.close();
        }
    }

    private static byte[] readAllBytesNoClose(InputStream inputStream) throws Exception {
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
    }

    private static byte[] replaceBytes(byte[] bArr, byte[] bArr2, byte[] bArr3) {
        boolean z;
        if (bArr2.length == bArr3.length) {
            byte[] bArr4 = (byte[]) bArr.clone();
            for (int i = 0; i <= bArr4.length - bArr2.length; i++) {
                int i2 = 0;
                while (true) {
                    if (i2 >= bArr2.length) {
                        z = true;
                        break;
                    }
                    if (bArr4[i + i2] != bArr2[i2]) {
                        z = false;
                        break;
                    }
                    i2++;
                }
                if (z) {
                    System.arraycopy(bArr3, 0, bArr4, i, bArr3.length);
                }
            }
            return bArr4;
        }
        return bArr;
    }

    private static void writeFileUtf8(File file, String str) throws Exception {
        File parentFile = file.getParentFile();
        if (parentFile != null && !parentFile.exists()) {
            parentFile.mkdirs();
        }
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        fileOutputStream.write(str.getBytes(StandardCharsets.UTF_8));
        fileOutputStream.close();
    }

    private static void copyJson(JSONObject jSONObject, JSONObject jSONObject2) throws Exception {
        Iterator<String> itKeys = jSONObject.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            jSONObject2.put(next, jSONObject.get(next));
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

    private static JSONObject boolProp(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("type", "BOOLEAN");
        jSONObject.put("description", str);
        return jSONObject;
    }

    private static JSONObject arrProp(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("type", "ARRAY");
        jSONObject.put("description", str);
        JSONObject jSONObject2 = new JSONObject();
        jSONObject2.put("type", "OBJECT");
        jSONObject.put("items", jSONObject2);
        return jSONObject;
    }

    private static String sanitizeName(String str, String str2) {
        if (str != null) {
            String strReplaceAll = str.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
            return !strReplaceAll.isEmpty() ? strReplaceAll : str2;
        }
        return str2;
    }

    private static String sanitizeRelPath(String str) {
        if (str == null) {
            return "";
        }
        String strReplace = str.trim().replace("\\", "/");
        while (strReplace.startsWith("/")) {
            strReplace = strReplace.substring(1);
        }
        return strReplace.contains("..") ? "" : strReplace;
    }

    private static String maskToken(String str) {
        if (str == null || str.trim().length() < 8) {
            return "";
        }
        String strTrim = str.trim();
        return strTrim.substring(0, 4) + "..." + strTrim.substring(strTrim.length() - 4);
    }

    private static String safeStr(String str) {
        return str == null ? "" : str.replace("\"", "'");
    }
}
