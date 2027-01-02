package com.jarvis.assistant.builder;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import com.jarvis.assistant.voice.SecurePrefsHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Gemini Function-Calling Tools for Yunay Coding Agent.
 * Supports: read_file, edit_file, search_code, get_build_logs.
 */
public final class CodingAgentTools {
    private static final String TAG = "CodingAgentTools";
    private static final String PREFS = "yunay_updater_prefs";
    private static final String KEY_PAT = "gh_pat";

    private CodingAgentTools() {}

    /**
     * Returns Gemini `tools` JSON array containing functionDeclarations
     * ready to attach to a generateContent request payload.
     */
    public static JSONArray getToolDeclarations() throws Exception {
        JSONArray decls = new JSONArray();

        // 1. read_file
        decls.put(new JSONObject()
                .put("name", "read_file")
                .put("description", "Read a file from the GitHub repository.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject()
                                .put("path", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Relative file path in the repo, e.g. app/build.gradle"))
                                .put("branch", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional branch name (default: main)")))
                        .put("required", new JSONArray().put("path"))));

        // 2. edit_file
        decls.put(new JSONObject()
                .put("name", "edit_file")
                .put("description", "Create or update a file in the GitHub repository with a commit.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject()
                                .put("path", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Relative file path in the repo"))
                                .put("content", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Full new content for the file"))
                                .put("commit_message", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Short commit message describing the fix"))
                                .put("branch", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional branch name (default: main)")))
                        .put("required", new JSONArray().put("path").put("content").put("commit_message"))));

        // 3. search_code
        decls.put(new JSONObject()
                .put("name", "search_code")
                .put("description", "Search code across the GitHub repository.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject()
                                .put("query", new JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Code symbol, error text, or keyword to search")))
                        .put("required", new JSONArray().put("query"))));

        // 4. get_build_logs
        decls.put(new JSONObject()
                .put("name", "get_build_logs")
                .put("description", "Fetch the latest failed GitHub Actions workflow run log tail.")
                .put("parameters", new JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", new JSONObject()
                                .put("max_chars", new JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Optional max characters from end of log (default: 4000)")))));

        return new JSONArray().put(new JSONObject().put("functionDeclarations", decls));
    }

    /**
     * Executes a single tool call requested by Gemini and returns a JSON result string.
     */
    public static String executeTool(Context ctx, String ownerRepo, String toolName, JSONObject args) {
        try {
            String pat = getToken(ctx);
            if (pat.isEmpty()) {
                return "{\"ok\":false,\"error\":\"GitHub token missing. Save token first.\"}";
            }
            if (ownerRepo == null || !ownerRepo.contains("/")) {
                return "{\"ok\":false,\"error\":\"Invalid repo format. Expected owner/repo.\"}";
            }
            JSONObject safeArgs = args == null ? new JSONObject() : args;
            switch (toolName) {
                case "read_file":
                    return readFile(pat, ownerRepo, safeArgs.optString("path", ""),
                            safeArgs.optString("branch", "main"));
                case "edit_file":
                    return editFile(pat, ownerRepo, safeArgs.optString("path", ""),
                            safeArgs.optString("content", ""),
                            safeArgs.optString("commit_message", "Auto-fix by Yunay Agent"),
                            safeArgs.optString("branch", "main"));
                case "search_code":
                    return searchCode(pat, ownerRepo, safeArgs.optString("query", ""));
                case "get_build_logs":
                    int maxChars = safeArgs.optInt("max_chars", 4000);
                    return GitHubAutoFixLoop.fetchLatestFailedRunLog(ctx, ownerRepo, maxChars);
                default:
                    return "{\"ok\":false,\"error\":\"Unknown tool: " + safe(toolName) + "\"}";
            }
        } catch (Throwable t) {
            Log.e(TAG, "executeTool failed: " + toolName, t);
            return "{\"ok\":false,\"error\":\"" + safe(t.getMessage()) + "\"}";
        }
    }

    private static String readFile(String pat, String ownerRepo, String path, String branch) throws Exception {
        if (path.trim().isEmpty()) {
            return "{\"ok\":false,\"error\":\"path is required\"}";
        }
        String url = "https://api.github.com/repos/" + ownerRepo + "/contents/" + encodePath(path)
                + "?ref=" + URLEncoder.encode(branch.isEmpty() ? "main" : branch, "UTF-8");
        Resp r = request("GET", url, pat, null);
        if (r.code >= 400) {
            return new JSONObject().put("ok", false).put("status", r.code).put("error", r.body).toString();
        }
        JSONObject obj = new JSONObject(r.body);
        String encoded = obj.optString("content", "").replace("\n", "");
        byte[] decoded = Base64.decode(encoded, Base64.DEFAULT);
        return new JSONObject()
                .put("ok", true)
                .put("path", obj.optString("path", path))
                .put("sha", obj.optString("sha", ""))
                .put("content", new String(decoded, StandardCharsets.UTF_8))
                .toString();
    }

    private static String editFile(String pat, String ownerRepo, String path, String content,
                                   String commitMsg, String branch) throws Exception {
        if (path.trim().isEmpty()) {
            return "{\"ok\":false,\"error\":\"path is required\"}";
        }
        String br = branch.isEmpty() ? "main" : branch;
        String baseUrl = "https://api.github.com/repos/" + ownerRepo + "/contents/" + encodePath(path);

        // Fetch existing SHA if the file already exists
        String sha = "";
        Resp getR = request("GET", baseUrl + "?ref=" + URLEncoder.encode(br, "UTF-8"), pat, null);
        if (getR.code == 200) {
            sha = new JSONObject(getR.body).optString("sha", "");
        }

        String b64 = Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        JSONObject body = new JSONObject()
                .put("message", commitMsg)
                .put("content", b64)
                .put("branch", br);
        if (!sha.isEmpty()) {
            body.put("sha", sha);
        }

        Resp putR = request("PUT", baseUrl, pat, body.toString());
        if (putR.code >= 400) {
            return new JSONObject().put("ok", false).put("status", putR.code).put("error", putR.body).toString();
        }
        JSONObject out = new JSONObject(putR.body);
        JSONObject commit = out.optJSONObject("commit");
        return new JSONObject()
                .put("ok", true)
                .put("path", path)
                .put("commitSha", commit == null ? "" : commit.optString("sha", ""))
                .put("message", "File committed successfully.")
                .toString();
    }

    private static String searchCode(String pat, String ownerRepo, String query) throws Exception {
        if (query.trim().isEmpty()) {
            return "{\"ok\":false,\"error\":\"query is required\"}";
        }
        String q = URLEncoder.encode(query.trim() + " repo:" + ownerRepo, "UTF-8");
        String url = "https://api.github.com/search/code?per_page=10&q=" + q;
        Resp r = request("GET", url, pat, null);
        if (r.code >= 400) {
            return new JSONObject().put("ok", false).put("status", r.code).put("error", r.body).toString();
        }
        JSONObject obj = new JSONObject(r.body);
        JSONArray items = obj.optJSONArray("items");
        JSONArray results = new JSONArray();
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                results.put(new JSONObject()
                        .put("path", it.optString("path", ""))
                        .put("name", it.optString("name", ""))
                        .put("html_url", it.optString("html_url", "")));
            }
        }
        return new JSONObject()
                .put("ok", true)
                .put("total_count", obj.optInt("total_count", results.length()))
                .put("matches", results)
                .toString();
    }

    static String getToken(Context ctx) {
        try {
            String pat = SecurePrefsHelper.getSecret(ctx, KEY_PAT, PREFS, KEY_PAT);
            return pat == null ? "" : pat.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    static Resp request(String method, String urlStr, String pat, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + pat);
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        if (jsonBody != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = is != null ? new String(readAll(is), StandardCharsets.UTF_8) : "";
        return new Resp(code, body);
    }

    static byte[] readAll(InputStream is) throws Exception {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
            return baos.toByteArray();
        } finally {
            is.close();
        }
    }

    private static String encodePath(String path) throws Exception {
        String[] parts = path.replaceAll("^/+", "").split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append("/");
            sb.append(URLEncoder.encode(parts[i], "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    static String safe(String s) {
        return s == null ? "" : s.replace("\"", "'").replace("\n", " ");
    }

    static final class Resp {
        final int code;
        final String body;

        Resp(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }
}
