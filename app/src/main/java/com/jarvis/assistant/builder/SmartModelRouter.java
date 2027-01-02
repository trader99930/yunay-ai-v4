package com.jarvis.assistant.builder;

/**
 * Upgrade 2: Smart Model Router.
 * Routes heavy coding/debugging/architecture tasks to a stronger model
 * and quick voice/summary/chat tasks to a fast, low-cost model.
 */
public final class SmartModelRouter {
    public static final String MODEL_FAST = "gemini-2.5-flash";
    public static final String MODEL_PRO = "gemini-2.5-pro";

    private static final String[] HEAVY_KEYWORDS = {
            "debug", "fix bug", "build fail", "stacktrace", "exception", "crash",
            "refactor", "architecture", "compile error", "gradle", "ndk", "security",
            "diff", "patch", "multi-file", "algorithm", "optimize", "agent loop",
            "edit_file", "search_code", "get_build_logs"
    };

    private SmartModelRouter() {}

    /**
     * Selects the best Gemini model for the given user prompt or task type.
     */
    public static String chooseModel(String prompt, boolean hasErrorLog) {
        if (hasErrorLog) return MODEL_PRO;
        if (prompt == null || prompt.trim().isEmpty()) return MODEL_FAST;

        String lower = prompt.toLowerCase();
        if (lower.length() > 600) return MODEL_PRO;

        for (String kw : HEAVY_KEYWORDS) {
            if (lower.contains(kw)) {
                return MODEL_PRO;
            }
        }
        return MODEL_FAST;
    }

    public static String describeChoice(String model) {
        return MODEL_PRO.equals(model)
                ? "Pro Coding Mode (" + MODEL_PRO + ")"
                : "Fast Voice Mode (" + MODEL_FAST + ")";
    }
}
