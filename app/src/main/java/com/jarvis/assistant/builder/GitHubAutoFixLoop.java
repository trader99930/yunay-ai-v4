package com.jarvis.assistant.builder;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * GitHub Actions Build Log Reader & Auto-Fix Prompt Builder.
 * Fetches the latest failed workflow run logs so Gemini can diagnose
 * and patch errors automatically via CodingAgentTools.
 */
public final class GitHubAutoFixLoop {
    private static final String TAG = "GitHubAutoFixLoop";

    private GitHubAutoFixLoop() {}

    /**
     * Fetches the latest failed GitHub Actions workflow run and extracts
     * the tail of its logs as JSON.
     */
    public static String fetchLatestFailedRunLog(Context ctx, String ownerRepo, int maxChars) {
        try {
            String pat = CodingAgentTools.getToken(ctx);
            if (pat.isEmpty()) {
                return "{\"ok\":false,\"error\":\"GitHub token missing.\"}";
            }
            String runsUrl = "https://api.github.com/repos/" + ownerRepo
                    + "/actions/runs?status=failure&per_page=1";
            CodingAgentTools.Resp runsResp = CodingAgentTools.request("GET", runsUrl, pat, null);
            if (runsResp.code >= 400) {
                return new JSONObject().put("ok", false).put("status", runsResp.code)
                        .put("error", runsResp.body).toString();
            }

            JSONObject runsJson = new JSONObject(runsResp.body);
            JSONArray runs = runsJson.optJSONArray("workflow_runs");
            if (runs == null || runs.length() == 0) {
                return "{\"ok\":true,\"hasFailure\":false,\"message\":\"Koi failed workflow run nahi mila.\"}";
            }

            JSONObject run = runs.getJSONObject(0);
            long runId = run.optLong("id", 0);
            String runName = run.optString("name", "workflow");
            String headBranch = run.optString("head_branch", "main");
            String htmlUrl = run.optString("html_url", "");

            String logTail = downloadAndExtractLogTail(pat, ownerRepo, runId,
                    Math.max(500, Math.min(maxChars, 12000)));

            return new JSONObject()
                    .put("ok", true)
                    .put("hasFailure", true)
                    .put("runId", runId)
                    .put("name", runName)
                    .put("branch", headBranch)
                    .put("url", htmlUrl)
                    .put("logTail", logTail)
                    .toString();
        } catch (Throwable t) {
            Log.e(TAG, "fetchLatestFailedRunLog failed", t);
            return "{\"ok\":false,\"error\":\"" + CodingAgentTools.safe(t.getMessage()) + "\"}";
        }
    }

    /**
     * Builds a focused prompt instructing Gemini to inspect the build log,
     * locate the root cause with search_code/read_file, and commit a fix via edit_file.
     */
    public static String buildAutoFixPrompt(String ownerRepo, String logTail) {
        return "You are Yunay, an autonomous Android coding agent.\n"
                + "The latest GitHub Actions build for `" + ownerRepo + "` FAILED.\n"
                + "Follow these steps:\n"
                + "1. Carefully read the error log below.\n"
                + "2. Use `search_code` and `read_file` to inspect the failing file(s).\n"
                + "3. Make the minimal, exact fix using `edit_file` with a clear commit message.\n"
                + "4. Summarize the root cause and fix in 2 short sentences.\n\n"
                + "--- BUILD ERROR LOG (TAIL) ---\n"
                + (logTail == null ? "" : logTail);
    }

    private static String downloadAndExtractLogTail(String pat, String ownerRepo, long runId, int maxChars)
            throws Exception {
        String logUrl = "https://api.github.com/repos/" + ownerRepo + "/actions/runs/" + runId + "/logs";
        HttpURLConnection conn = (HttpURLConnection) new URL(logUrl).openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + pat);
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");

        int code = conn.getResponseCode();
        if (code >= 400) {
            return "Unable to download logs (HTTP " + code + ")";
        }

        byte[] zipBytes;
        try (InputStream is = conn.getInputStream()) {
            zipBytes = CodingAgentTools.readAll(is);
        }

        StringBuilder combined = new StringBuilder();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = zis.read(buf)) != -1) out.write(buf, 0, n);
                String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
                if (text.toLowerCase().contains("error") || text.toLowerCase().contains("failed")
                        || text.toLowerCase().contains("exception")) {
                    combined.append("\n=== ").append(entry.getName()).append(" ===\n");
                    combined.append(text);
                }
                zis.closeEntry();
            }
        }

        String full = combined.toString();
        if (full.length() <= maxChars) return full;
        return full.substring(full.length() - maxChars);
    }
}
