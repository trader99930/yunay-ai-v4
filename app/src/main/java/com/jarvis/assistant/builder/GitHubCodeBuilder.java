package com.jarvis.assistant.builder;

import android.content.Context;
import android.os.Environment;
import android.util.Log;
import com.jarvis.assistant.voice.SecurePrefsHelper;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class GitHubCodeBuilder {
    private static final String DEFAULT_TEXT_MODEL = "gemini-2.5-flash";
    private static final String KEY_TEXT_MODEL = "builder_text_model";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String TAG = "GitHubCodeBuilder";

    private GitHubCodeBuilder() {
    }

    public static String getTextModel(Context context) {
        String string;
        return (context == null || (string = context.getSharedPreferences(PREFS, 0).getString(KEY_TEXT_MODEL, DEFAULT_TEXT_MODEL)) == null || string.trim().isEmpty()) ? DEFAULT_TEXT_MODEL : string.trim();
    }

    public static void setTextModel(Context context, String str) {
        if (context != null) {
            context.getSharedPreferences(PREFS, 0).edit().putString(KEY_TEXT_MODEL, (str == null || str.trim().isEmpty()) ? DEFAULT_TEXT_MODEL : str.trim()).apply();
        }
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                jSONArray.put(makeDecl("builder_create_project", "Create a new Android app project from a template ('compose' for Kotlin Jetpack Compose or 'webview' for Simple WebView) or custom prompt using Gemini Text model.", objProps(new String[]{"project_name", "template", "app_prompt"}, new String[]{"Project folder/repo name", "'compose' or 'webview'", "Optional feature description for Gemini Text model"}, new String[]{"project_name"})));
                jSONArray.put(makeDecl("builder_write_file", "Create or overwrite a text file in a builder project.", objProps(new String[]{"project_name", "path", "content"}, new String[]{"Project name", "Relative file path", "File content"}, new String[]{"project_name", "path", "content"})));
                jSONArray.put(makeDecl("builder_edit_file", "Replace a target snippet in an existing file in a builder project.", objProps(new String[]{"project_name", "path", "target", "replacement"}, new String[]{"Project name", "Relative file path", "Exact text to replace", "New replacement text"}, new String[]{"project_name", "path", "target", "replacement"})));
                jSONArray.put(makeDecl("builder_delete_file", "Delete a file from a builder project.", objProps(new String[]{"project_name", "path"}, new String[]{"Project name", "Relative file path"}, new String[]{"project_name", "path"})));
                jSONArray.put(makeDecl("builder_list_files", "List all files in a builder project.", objProps(new String[]{"project_name"}, new String[]{"Project name"}, new String[]{"project_name"})));
                jSONArray.put(makeDecl("builder_push_github", "Push all text files in a builder project to GitHub in a single commit using Git Data API (blobs, tree, commit).", objProps(new String[]{"project_name", "repo_name", "commit_message"}, new String[]{"Project name", "GitHub repo name", "Commit message"}, new String[]{"project_name", "repo_name"})));
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations failed", th);
            }
        }
    }

    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        boolean z = true;
        if (context == null || str == null || jSONObject2 == null) {
            return false;
        }
        try {
            if ("builder_create_project".equals(str)) {
                copyJson(createProject(context, jSONObject.optString("project_name", "my_compose_app"), jSONObject.optString("template", "compose"), jSONObject.optString("app_prompt", "")), jSONObject2);
            } else if ("builder_write_file".equals(str)) {
                copyJson(writeFile(context, jSONObject.optString("project_name"), jSONObject.optString("path"), jSONObject.optString("content")), jSONObject2);
            } else if ("builder_edit_file".equals(str)) {
                copyJson(editFile(context, jSONObject.optString("project_name"), jSONObject.optString("path"), jSONObject.optString("target"), jSONObject.optString("replacement")), jSONObject2);
            } else if ("builder_delete_file".equals(str)) {
                copyJson(deleteFile(context, jSONObject.optString("project_name"), jSONObject.optString("path")), jSONObject2);
            } else if ("builder_list_files".equals(str)) {
                copyJson(listFiles(context, jSONObject.optString("project_name")), jSONObject2);
            } else if ("builder_push_github".equals(str)) {
                copyJson(pushSingleCommit(context, jSONObject.optString("project_name"), jSONObject.optString("repo_name"), jSONObject.optString("commit_message", "feat: update via Yunay Builder")), jSONObject2);
            } else {
                z = false;
            }
            return z;
        } catch (Throwable th) {
            try {
                jSONObject2.put("success", false);
                jSONObject2.put("message", "Builder error: " + th.getMessage());
                return z;
            } catch (Throwable th2) {
                return z;
            }
        }
    }

    public static JSONObject createProject(Context context, String str, String str2, String str3) throws Exception {
        String strGenerateCodeWithGeminiText;
        String strSanitizeName = sanitizeName(str, "my_compose_app");
        File projectDir = getProjectDir(context, strSanitizeName);
        if (!projectDir.exists()) {
            projectDir.mkdirs();
        }
        String str4 = "com.yunay.app." + strSanitizeName.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
        if ("webview".equalsIgnoreCase(str2)) {
            writeWebViewTemplate(projectDir, strSanitizeName, str4);
        } else {
            writeComposeTemplate(projectDir, strSanitizeName, str4);
        }
        writeBuildWorkflow(projectDir, strSanitizeName);
        if (str3 != null && !str3.trim().isEmpty() && (strGenerateCodeWithGeminiText = generateCodeWithGeminiText(context, str3.trim(), str2, str4)) != null && !strGenerateCodeWithGeminiText.trim().isEmpty()) {
            if ("webview".equalsIgnoreCase(str2)) {
                writeUtf8(new File(projectDir, "app/src/main/assets/index.html"), strGenerateCodeWithGeminiText);
            } else {
                writeUtf8(new File(projectDir, "app/src/main/java/" + str4.replace('.', '/') + "/MainActivity.kt"), strGenerateCodeWithGeminiText);
            }
        }
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("success", true);
        jSONObject.put("projectName", strSanitizeName);
        jSONObject.put("packageName", str4);
        jSONObject.put("path", projectDir.getAbsolutePath());
        jSONObject.put("message", "Project '" + strSanitizeName + "' (" + str2 + ") ready at " + projectDir.getAbsolutePath());
        return jSONObject;
    }

    public static JSONObject writeFile(Context context, String str, String str2, String str3) throws Exception {
        File fileSafeProjectFile = safeProjectFile(context, str, str2);
        if (str3 == null) {
            str3 = "";
        }
        writeUtf8(fileSafeProjectFile, str3);
        return new JSONObject().put("success", true).put("message", "Written: " + str2);
    }

    public static JSONObject editFile(Context context, String str, String str2, String str3, String str4) throws Exception {
        File fileSafeProjectFile = safeProjectFile(context, str, str2);
        if (!fileSafeProjectFile.exists()) {
            return new JSONObject().put("success", false).put("message", "File not found: " + str2);
        }
        String str5 = new String(readAll(new FileInputStream(fileSafeProjectFile)), StandardCharsets.UTF_8);
        if (!str5.contains(str3)) {
            return new JSONObject().put("success", false).put("message", "Target snippet not found in " + str2);
        }
        if (str4 == null) {
            str4 = "";
        }
        writeUtf8(fileSafeProjectFile, str5.replace(str3, str4));
        return new JSONObject().put("success", true).put("message", "Edited: " + str2);
    }

    public static JSONObject deleteFile(Context context, String str, String str2) throws Exception {
        File fileSafeProjectFile = safeProjectFile(context, str, str2);
        boolean z = fileSafeProjectFile.exists() && fileSafeProjectFile.delete();
        return new JSONObject().put("success", z).put("message", z ? "Deleted: " + str2 : "Not found: " + str2);
    }

    public static JSONObject listFiles(Context context, String str) throws Exception {
        File projectDir = getProjectDir(context, sanitizeName(str, "my_compose_app"));
        JSONArray jSONArray = new JSONArray();
        collectFiles(projectDir, projectDir, jSONArray);
        return new JSONObject().put("success", true).put("files", jSONArray).put("count", jSONArray.length());
    }

    public static JSONObject pushSingleCommit(Context context, String str, String str2, String str3) throws Exception {
        String token = GitHubBuilderClient.getToken(context);
        if (token.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub token save nahi hai.");
        }
        String strSanitizeName = sanitizeName(str, "my_compose_app");
        String strSanitizeName2 = sanitizeName(str2, strSanitizeName);
        File projectDir = getProjectDir(context, strSanitizeName);
        if (!projectDir.exists()) {
            return new JSONObject().put("success", false).put("message", "Project folder not found.");
        }
        String strTrim = SecurePrefsHelper.getSecret(context, "gh_username", PREFS, "gh_username").trim();
        String strOptString = strTrim.isEmpty() ? ghJson("GET", "https://api.github.com/user", token, null).optString("login", "") : strTrim;
        if (strOptString.isEmpty()) {
            return new JSONObject().put("success", false).put("message", "GitHub username missing.");
        }
        String str4 = "https://api.github.com/repos/" + strOptString + "/" + strSanitizeName2;
        String strOptString2 = ghJson("GET", str4, token, null).optString("default_branch", "main");
        String string = ghJson("GET", str4 + "/git/ref/heads/" + strOptString2, token, null).getJSONObject("object").getString("sha");
        String string2 = ghJson("GET", str4 + "/git/commits/" + string, token, null).getJSONObject("tree").getString("sha");
        ArrayList arrayList = new ArrayList();
        collectFileObjects(projectDir, arrayList);
        JSONArray jSONArray = new JSONArray();
        int i = 0;
        int i2 = 0;
        while (true) {
            int i3 = i2;
            if (i3 >= arrayList.size()) {
                break;
            }
            File file = (File) arrayList.get(i3);
            if (file.length() <= 524288 && !isBinaryExt(file.getName())) {
                String path = projectDir.toURI().relativize(file.toURI()).getPath();
                JSONObject jSONObjectGhJson = ghJson("POST", str4 + "/git/blobs", token, new JSONObject().put("content", new String(readAll(new FileInputStream(file)), StandardCharsets.UTF_8)).put("encoding", "utf-8").toString());
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("path", path);
                jSONObject.put("mode", "100644");
                jSONObject.put("type", "blob");
                jSONObject.put("sha", jSONObjectGhJson.getString("sha"));
                jSONArray.put(jSONObject);
                i++;
            }
            i2 = i3 + 1;
        }
        JSONObject jSONObjectGhJson2 = ghJson("POST", str4 + "/git/trees", token, new JSONObject().put("base_tree", string2).put("tree", jSONArray).toString());
        JSONObject jSONObject2 = new JSONObject();
        if (str3 == null) {
            str3 = "feat: update via Yunay Builder";
        }
        JSONObject jSONObjectGhJson3 = ghJson("POST", str4 + "/git/commits", token, jSONObject2.put("message", str3).put("tree", jSONObjectGhJson2.getString("sha")).put("parents", new JSONArray().put(string)).toString());
        ghJson("PATCH", str4 + "/git/refs/heads/" + strOptString2, token, new JSONObject().put("sha", jSONObjectGhJson3.getString("sha")).toString());
        return new JSONObject().put("success", true).put("pushedFiles", i).put("commitSha", jSONObjectGhJson3.getString("sha")).put("message", "Single commit pushed (" + i + " files) to " + strOptString + "/" + strSanitizeName2);
    }

    private static String generateCodeWithGeminiText(Context context, String str, String str2, String str3) {
        String str4;
        try {
            String strTrim = SecurePrefsHelper.decryptString(context.getSharedPreferences("jarvis_prefs", 0).getString("key_api_key", "")).trim();
            if (strTrim.isEmpty()) {
                return null;
            }
            String textModel = getTextModel(context);
            if ("webview".equalsIgnoreCase(str2)) {
                str4 = "Return ONLY complete valid index.html code (no markdown fences) for: " + str;
            } else {
                str4 = "Return ONLY complete valid Kotlin Jetpack Compose MainActivity.kt for package " + str3 + " (no markdown fences) for: " + str;
            }
            JSONObject jSONObjectPut = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", str4)))));
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://generativelanguage.googleapis.com/v1beta/models/" + textModel + ":generateContent?key=" + strTrim).openConnection();
            httpURLConnection.setRequestMethod("POST");
            httpURLConnection.setConnectTimeout(15000);
            httpURLConnection.setReadTimeout(30000);
            httpURLConnection.setDoOutput(true);
            httpURLConnection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream outputStream = httpURLConnection.getOutputStream();
            outputStream.write(jSONObjectPut.toString().getBytes(StandardCharsets.UTF_8));
            outputStream.close();
            if (httpURLConnection.getResponseCode() >= 400) {
                return null;
            }
            return new JSONObject(new String(readAll(httpURLConnection.getInputStream()), StandardCharsets.UTF_8)).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").replaceAll("^```[a-zA-Z]*\\n?", "").replaceAll("\\n?```$", "").trim();
        } catch (Throwable th) {
            Log.w(TAG, "Gemini text generation failed: " + th.getMessage());
            return null;
        }
    }

    private static void writeBuildWorkflow(File file, String str) throws Exception {
        writeUtf8(new File(file, ".github/workflows/build-apk.yml"), "name: Build Android APK\n\non:\n  workflow_dispatch:\n  push:\n    branches: [ main ]\n\njobs:\n  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - uses: actions/setup-java@v4\n        with:\n          distribution: 'temurin'\n          java-version: '17'\n      - uses: gradle/actions/setup-gradle@v3\n        with:\n          gradle-version: '8.5'\n      - name: Build Debug APK\n        run: gradle assembleDebug --no-daemon\n      - name: Upload APK Artifact\n        uses: actions/upload-artifact@v4\n        with:\n          name: " + str + "-debug-apk\n          path: app/build/outputs/apk/debug/*.apk\n");
    }

    private static void writeComposeTemplate(File file, String str, String str2) throws Exception {
        String str3 = "app/src/main/java/" + str2.replace('.', '/');
        writeUtf8(new File(file, "settings.gradle.kts"), "rootProject.name = \"" + str + "\"\ninclude(\":app\")\n");
        writeUtf8(new File(file, "build.gradle.kts"), "plugins {\n    id(\"com.android.application\") version \"8.2.2\" apply false\n    id(\"org.jetbrains.kotlin.android\") version \"1.9.22\" apply false\n}\n");
        writeUtf8(new File(file, "app/build.gradle.kts"), "plugins {\n    id(\"com.android.application\")\n    id(\"org.jetbrains.kotlin.android\")\n}\nandroid {\n    namespace = \"" + str2 + "\"\n    compileSdk = 34\n    defaultConfig {\n        applicationId = \"" + str2 + "\"\n        minSdk = 24\n        targetSdk = 34\n        versionCode = 1\n        versionName = \"1.0\"\n    }\n    buildFeatures { compose = true }\n    composeOptions { kotlinCompilerExtensionVersion = \"1.5.10\" }\n}\ndependencies {\n    implementation(\"androidx.activity:activity-compose:1.8.2\")\n    implementation(\"androidx.compose.material3:material3:1.2.0\")\n}\n");
        writeUtf8(new File(file, "app/src/main/AndroidManifest.xml"), "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n    <application android:label=\"" + str + "\">\n        <activity android:name=\".MainActivity\" android:exported=\"true\">\n            <intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter>\n        </activity>\n    </application>\n</manifest>\n");
        writeUtf8(new File(file, str3 + "/MainActivity.kt"), "package " + str2 + "\n\nimport android.os.Bundle\nimport androidx.activity.ComponentActivity\nimport androidx.activity.compose.setContent\nimport androidx.compose.material3.*\n\nclass MainActivity : ComponentActivity() {\n    override fun onCreate(savedInstanceState: Bundle?) {\n        super.onCreate(savedInstanceState)\n        setContent { MaterialTheme { Surface { Text(\"Hello from " + str + "\") } } }\n    }\n}\n");
    }

    private static void writeWebViewTemplate(File file, String str, String str2) throws Exception {
        String str3 = "app/src/main/java/" + str2.replace('.', '/');
        writeUtf8(new File(file, "settings.gradle.kts"), "rootProject.name = \"" + str + "\"\ninclude(\":app\")\n");
        writeUtf8(new File(file, "build.gradle.kts"), "plugins {\n    id(\"com.android.application\") version \"8.2.2\" apply false\n    id(\"org.jetbrains.kotlin.android\") version \"1.9.22\" apply false\n}\n");
        writeUtf8(new File(file, "app/build.gradle.kts"), "plugins {\n    id(\"com.android.application\")\n    id(\"org.jetbrains.kotlin.android\")\n}\nandroid {\n    namespace = \"" + str2 + "\"\n    compileSdk = 34\n    defaultConfig {\n        applicationId = \"" + str2 + "\"\n        minSdk = 24\n        targetSdk = 34\n        versionCode = 1\n        versionName = \"1.0\"\n    }\n}\n");
        writeUtf8(new File(file, "app/src/main/AndroidManifest.xml"), "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n    <uses-permission android:name=\"android.permission.INTERNET\"/>\n    <application android:label=\"" + str + "\">\n        <activity android:name=\".MainActivity\" android:exported=\"true\">\n            <intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter>\n        </activity>\n    </application>\n</manifest>\n");
        writeUtf8(new File(file, str3 + "/MainActivity.kt"), "package " + str2 + "\n\nimport android.os.Bundle\nimport android.webkit.*\nimport androidx.activity.ComponentActivity\n\nclass MainActivity : ComponentActivity() {\n    override fun onCreate(savedInstanceState: Bundle?) {\n        super.onCreate(savedInstanceState)\n        val wv = WebView(this)\n        wv.settings.javaScriptEnabled = true\n        wv.settings.domStorageEnabled = true\n        wv.webViewClient = WebViewClient()\n        setContentView(wv)\n        wv.loadUrl(\"file:///android_asset/index.html\")\n    }\n}\n");
        writeUtf8(new File(file, "app/src/main/assets/index.html"), "<!DOCTYPE html><html><body style=\"background:#08101c;color:#38bdf8;font-family:sans-serif;text-align:center;padding-top:35vh\"><h2>" + str + "</h2></body></html>\n");
    }

    private static JSONObject ghJson(String str, String str2, String str3, String str4) throws Exception {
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
        String str5 = errorStream != null ? new String(readAll(errorStream), StandardCharsets.UTF_8) : "{}";
        if (responseCode >= 400) {
            throw new Exception("GitHub HTTP " + responseCode + ": " + str5);
        }
        if (str5.isEmpty()) {
            str5 = "{}";
        }
        return new JSONObject(str5);
    }

    private static File getProjectDir(Context context, String str) {
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "YunayBuilder");
        if (!file.exists()) {
            file.mkdirs();
        }
        return new File(file, str);
    }

    private static File safeProjectFile(Context context, String str, String str2) throws Exception {
        String strSanitizeName = sanitizeName(str, "my_compose_app");
        String strReplace = str2 == null ? "" : str2.trim().replace("\\", "/");
        while (strReplace.startsWith("/")) {
            strReplace = strReplace.substring(1);
        }
        if (strReplace.isEmpty() || strReplace.contains("..")) {
            throw new IllegalArgumentException("Invalid path");
        }
        return new File(getProjectDir(context, strSanitizeName), strReplace);
    }

    private static void collectFiles(File file, File file2, JSONArray jSONArray) {
        File[] fileArrListFiles = file2.listFiles();
        if (fileArrListFiles != null) {
            for (int i = 0; i < fileArrListFiles.length; i++) {
                if (fileArrListFiles[i].isDirectory()) {
                    collectFiles(file, fileArrListFiles[i], jSONArray);
                } else {
                    jSONArray.put(file.toURI().relativize(fileArrListFiles[i].toURI()).getPath());
                }
            }
        }
    }

    private static void collectFileObjects(File file, List<File> list) {
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles != null) {
            for (int i = 0; i < fileArrListFiles.length; i++) {
                if (fileArrListFiles[i].isDirectory()) {
                    collectFileObjects(fileArrListFiles[i], list);
                } else {
                    list.add(fileArrListFiles[i]);
                }
            }
        }
    }

    private static boolean isBinaryExt(String str) {
        String lowerCase = str.toLowerCase(Locale.US);
        return lowerCase.endsWith(".png") || lowerCase.endsWith(".jpg") || lowerCase.endsWith(".webp") || lowerCase.endsWith(".apk") || lowerCase.endsWith(".jar") || lowerCase.endsWith(".so");
    }

    private static void writeUtf8(File file, String str) throws Exception {
        if (file.getParentFile() != null && !file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        fileOutputStream.write(str.getBytes(StandardCharsets.UTF_8));
        fileOutputStream.close();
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

    private static String sanitizeName(String str, String str2) {
        if (str != null) {
            String strReplaceAll = str.trim().replaceAll("[^a-zA-Z0-9._-]", "-");
            return !strReplaceAll.isEmpty() ? strReplaceAll : str2;
        }
        return str2;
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
}
