package com.jarvis.assistant.builder;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Upgrade 6: Safety & Approval Gate.
 * Classifies agent actions by risk level and builds a concise diff preview
 * so destructive/sensitive operations require explicit user confirmation.
 */
public final class AgentApprovalGate {
    public static final String RISK_LOW = "LOW";
    public static final String RISK_MEDIUM = "MEDIUM";
    public static final String RISK_HIGH = "HIGH";

    private static final Set<String> HIGH_RISK_ACTIONS = new HashSet<>(Arrays.asList(
            "delete_file", "git_push_force", "install_apk", "send_message", "wipe_memory"
    ));

    private static final Set<String> MEDIUM_RISK_ACTIONS = new HashSet<>(Arrays.asList(
            "edit_file", "create_commit", "trigger_workflow", "update_settings"
    ));

    private AgentApprovalGate() {}

    public static String assessRisk(String actionName) {
        if (actionName == null) return RISK_LOW;
        String a = actionName.trim().toLowerCase();
        if (HIGH_RISK_ACTIONS.contains(a)) return RISK_HIGH;
        if (MEDIUM_RISK_ACTIONS.contains(a)) return RISK_MEDIUM;
        return RISK_LOW;
    }

    public static boolean requiresApproval(String actionName) {
        return !RISK_LOW.equals(assessRisk(actionName));
    }

    /**
     * Generates a compact approval payload JSON with risk level and preview diff.
     */
    public static String buildApprovalRequest(String actionName, String targetPath,
                                              String oldContent, String newContent) {
        try {
            String risk = assessRisk(actionName);
            String diff = buildSimpleDiff(oldContent, newContent, 80);
            return new JSONObject()
                    .put("action", actionName == null ? "" : actionName)
                    .put("target", targetPath == null ? "" : targetPath)
                    .put("risk", risk)
                    .put("requiresApproval", !RISK_LOW.equals(risk))
                    .put("diffPreview", diff)
                    .toString();
        } catch (Throwable t) {
            return "{\"requiresApproval\":true,\"risk\":\"HIGH\",\"diffPreview\":\"Preview unavailable\"}";
        }
    }

    private static String buildSimpleDiff(String oldText, String newText, int maxLines) {
        String[] oldLines = (oldText == null ? "" : oldText).split("\n", -1);
        String[] newLines = (newText == null ? "" : newText).split("\n", -1);
        int max = Math.max(oldLines.length, newLines.length);
        int shown = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < max && shown < maxLines; i++) {
            String o = i < oldLines.length ? oldLines[i] : null;
            String n = i < newLines.length ? newLines[i] : null;
            if (o != null && o.equals(n)) continue;
            if (o != null) {
                sb.append("- ").append(i + 1).append(": ").append(o).append("\n");
                shown++;
            }
            if (n != null && shown < maxLines) {
                sb.append("+ ").append(i + 1).append(": ").append(n).append("\n");
                shown++;
            }
        }
        return sb.length() == 0 ? "(No line changes)" : sb.toString();
    }
}
