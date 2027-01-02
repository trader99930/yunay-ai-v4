package com.jarvis.assistant.builder;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;

/**
 * Upgrade 3: Repo Context Indexer.
 * Fetches a compact GitHub file tree and recent commit list so the
 * coding agent has full project awareness without wasting tokens.
 */
public final class RepoContextIndexer {
    private static final String TAG = "RepoContextIndexer";

    private RepoContextIndexer() {}

    /**
     * Returns a compact JSON summary containing repo tree paths (up to maxFiles)
     * and the latest commits for context injection into Gemini prompts.
     */
    public static String buildContextSummary(Context ctx, String ownerRepo, String branch, int maxFiles) {
        try {
            String pat = CodingAgentTools.getToken(ctx);
            if (pat.isEmpty()) {
                return "{\"ok\":false,\"error\":\"GitHub token missing.\"}";
            }
            if (ownerRepo == null || !ownerRepo.contains("/")) {
                return "{\"ok\":false,\"error\":\"Invalid repo format. Expected owner/repo.\"}";
            }
            String br = (branch == null || branch.trim().isEmpty()) ? "main" : branch.trim();
            int limit = Math.max(10, Math.min(maxFiles, 200));

            // 1. Recursive file tree
            String treeUrl = "https://api.github.com/repos/" + ownerRepo
                    + "/git/trees/" + URLEncoder.encode(br, "UTF-8") + "?recursive=1";
            CodingAgentTools.Resp treeResp = CodingAgentTools.request("GET", treeUrl, pat, null);
            JSONArray files = new JSONArray();
            if (treeResp.code == 200) {
                JSONArray tree = new JSONObject(treeResp.body).optJSONArray("tree");
                if (tree != null) {
                    for (int i = 0; i < tree.length() && files.length() < limit; i++) {
                        JSONObject node = tree.getJSONObject(i);
                        if ("blob".equals(node.optString("type"))) {
                            String p = node.optString("path", "");
                            if (!shouldIgnore(p)) {
                                files.put(p);
                            }
                        }
                    }
                }
            }

            // 2. Recent 5 commits
            String commitsUrl = "https://api.github.com/repos/" + ownerRepo
                    + "/commits?sha=" + URLEncoder.encode(br, "UTF-8") + "&per_page=5";
            CodingAgentTools.Resp cResp = CodingAgentTools.request("GET", commitsUrl, pat, null);
            JSONArray recentCommits = new JSONArray();
            if (cResp.code == 200) {
                JSONArray arr = new JSONArray(cResp.body);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.getJSONObject(i);
                    JSONObject commit = item.optJSONObject("commit");
                    String msg = commit == null ? "" : commit.optString("message", "").split("\n")[0];
                    String sha = item.optString("sha", "");
                    if (sha.length() > 7) sha = sha.substring(0, 7);
                    recentCommits.put(sha + " " + msg);
                }
            }

            return new JSONObject()
                    .put("ok", true)
                    .put("repo", ownerRepo)
                    .put("branch", br)
                    .put("fileCount", files.length())
                    .put("files", files)
                    .put("recentCommits", recentCommits)
                    .toString();
        } catch (Throwable t) {
            Log.e(TAG, "buildContextSummary failed", t);
            return "{\"ok\":false,\"error\":\"" + CodingAgentTools.safe(t.getMessage()) + "\"}";
        }
    }

    private static boolean shouldIgnore(String path) {
        String lower = path.toLowerCase();
        return lower.startsWith(".git/")
                || lower.contains("/build/")
                || lower.contains("node_modules/")
                || lower.endsWith(".png")
                || lower.endsWith(".jpg")
                || lower.endsWith(".webp")
                || lower.endsWith(".onnx")
                || lower.endsWith(".fst")
                || lower.endsWith(".mdl");
    }
}
