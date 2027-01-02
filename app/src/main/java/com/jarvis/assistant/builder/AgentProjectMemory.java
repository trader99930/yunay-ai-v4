package com.jarvis.assistant.builder;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Upgrade 5: Persistent Project Memory (per-repo rules & past fixes).
 * Stores architecture notes, conventions, and bug-fix learnings so the
 * agent doesn't need to be re-briefed on every session.
 */
public final class AgentProjectMemory {
    private static final String PREFS_NAME = "yunay_agent_project_memory";
    private static final int MAX_ENTRIES = 30;

    private AgentProjectMemory() {}

    public static void addRuleOrLesson(Context ctx, String ownerRepo, String note) {
        if (ctx == null || ownerRepo == null || note == null || note.trim().isEmpty()) return;
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String raw = sp.getString(key(ownerRepo), "[]");
            JSONArray arr = new JSONArray(raw);

            JSONObject entry = new JSONObject()
                    .put("time", System.currentTimeMillis())
                    .put("note", note.trim());
            arr.put(entry);

            // Keep only the most recent MAX_ENTRIES
            JSONArray trimmed = new JSONArray();
            int start = Math.max(0, arr.length() - MAX_ENTRIES);
            for (int i = start; i < arr.length(); i++) {
                trimmed.put(arr.get(i));
            }
            sp.edit().putString(key(ownerRepo), trimmed.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static String getMemoryJson(Context ctx, String ownerRepo) {
        if (ctx == null || ownerRepo == null) return "[]";
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return sp.getString(key(ownerRepo), "[]");
    }

    /**
     * Formats stored rules/lessons as a compact prompt block for Gemini.
     */
    public static String formatForPrompt(Context ctx, String ownerRepo) {
        try {
            JSONArray arr = new JSONArray(getMemoryJson(ctx, ownerRepo));
            if (arr.length() == 0) return "";
            StringBuilder sb = new StringBuilder("PROJECT MEMORY (" + ownerRepo + "):\n");
            for (int i = 0; i < arr.length(); i++) {
                String note = arr.getJSONObject(i).optString("note", "");
                if (!note.isEmpty()) {
                    sb.append("- ").append(note).append("\n");
                }
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context ctx, String ownerRepo) {
        if (ctx == null || ownerRepo == null) return;
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(key(ownerRepo)).apply();
    }

    private static String key(String ownerRepo) {
        return "repo_" + ownerRepo.trim().toLowerCase().replaceAll("[^a-z0-9_.-]", "_");
    }
}
