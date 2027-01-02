package com.jarvis.assistant.builder;

import android.content.Context;
import android.webkit.JavascriptInterface;

import org.json.JSONObject;

/**
 * WebView JavaScript bridge exposing all 6 Advanced Coding Agent modules
 * to assets/hud/index.html as `window.YunayAgent`.
 *
 * Register in MainActivity:
 *   webView.addJavascriptInterface(new AgentBridge(this), "YunayAgent");
 */
public final class AgentBridge {
    private final Context ctx;

    public AgentBridge(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    @JavascriptInterface
    public String getToolDeclarations() {
        try {
            return CodingAgentTools.getToolDeclarations().toString();
        } catch (Throwable t) {
            return "[]";
        }
    }

    @JavascriptInterface
    public String executeTool(String ownerRepo, String toolName, String argsJson) {
        try {
            JSONObject args = (argsJson == null || argsJson.trim().isEmpty())
                    ? new JSONObject()
                    : new JSONObject(argsJson);
            return CodingAgentTools.executeTool(ctx, ownerRepo, toolName, args);
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":\"" + CodingAgentTools.safe(t.getMessage()) + "\"}";
        }
    }

    @JavascriptInterface
    public String fetchFailedRunLog(String ownerRepo, int maxChars) {
        return GitHubAutoFixLoop.fetchLatestFailedRunLog(ctx, ownerRepo, maxChars <= 0 ? 4000 : maxChars);
    }

    @JavascriptInterface
    public String buildAutoFixPrompt(String ownerRepo, String logTail) {
        return GitHubAutoFixLoop.buildAutoFixPrompt(ownerRepo, logTail);
    }

    @JavascriptInterface
    public String chooseModel(String prompt, boolean hasErrorLog) {
        return SmartModelRouter.chooseModel(prompt, hasErrorLog);
    }

    @JavascriptInterface
    public String getRepoContext(String ownerRepo, String branch, int maxFiles) {
        return RepoContextIndexer.buildContextSummary(ctx, ownerRepo, branch, maxFiles <= 0 ? 80 : maxFiles);
    }

    @JavascriptInterface
    public void addMemory(String ownerRepo, String note) {
        AgentProjectMemory.addRuleOrLesson(ctx, ownerRepo, note);
    }

    @JavascriptInterface
    public String getMemory(String ownerRepo) {
        return AgentProjectMemory.getMemoryJson(ctx, ownerRepo);
    }

    @JavascriptInterface
    public String getMemoryPrompt(String ownerRepo) {
        return AgentProjectMemory.formatForPrompt(ctx, ownerRepo);
    }

    @JavascriptInterface
    public String buildApprovalRequest(String actionName, String targetPath,
                                       String oldContent, String newContent) {
        return AgentApprovalGate.buildApprovalRequest(actionName, targetPath, oldContent, newContent);
    }
}
