package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class DailyNotesHelper {
    private static final String PREFS = "yunay_daily_notes";
    private static final String TAG = "DailyNotesHelper";

    private DailyNotesHelper() {
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("type", "OBJECT");
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("action", new JSONObject().put("type", "STRING").put("description", "One of: add_expense, add_note, get_today_summary, get_morning_briefing"));
                jSONObject2.put("amount", new JSONObject().put("type", "NUMBER").put("description", "Expense amount in INR"));
                jSONObject2.put("text", new JSONObject().put("type", "STRING").put("description", "Expense item or note text"));
                jSONObject.put("properties", jSONObject2);
                jSONObject.put("required", new JSONArray().put("action"));
                jSONArray.put(new JSONObject().put("name", "daily_notes_and_briefing").put("description", "Save daily expenses or voice notes, get today's expense/notes summary, or get morning briefing (time, battery, reminders).").put("parameters", jSONObject));
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations error", th);
            }
        }
    }

    public static boolean handleAiTool(Context context, String str, JSONObject jSONObject, JSONObject jSONObject2) {
        String strOptString;
        if (!"daily_notes_and_briefing".equals(str) || jSONObject2 == null) {
            return false;
        }
        if (jSONObject == null) {
            strOptString = "get_today_summary";
        } else {
            try {
                strOptString = jSONObject.optString("action", "get_today_summary");
            } catch (Throwable th) {
                try {
                    jSONObject2.put("success", false);
                    jSONObject2.put("message", "Error: " + th.getMessage());
                    return true;
                } catch (Throwable th2) {
                    return true;
                }
            }
        }
        if ("add_expense".equals(strOptString)) {
            double dOptDouble = jSONObject != null ? jSONObject.optDouble("amount", 0.0d) : 0.0d;
            String strOptString2 = jSONObject != null ? jSONObject.optString("text", "Expense") : "Expense";
            addExpense(context, dOptDouble, strOptString2);
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Note kar liya: " + strOptString2 + " - ₹" + Math.round(dOptDouble));
            return true;
        }
        if ("add_note".equals(strOptString)) {
            String strOptString3 = jSONObject != null ? jSONObject.optString("text", "") : "";
            addNote(context, strOptString3);
            jSONObject2.put("success", true);
            jSONObject2.put("message", "Voice note save ho gaya: " + strOptString3);
            return true;
        }
        if ("get_morning_briefing".equals(strOptString)) {
            JSONObject morningBriefing = getMorningBriefing(context);
            jSONObject2.put("success", true);
            jSONObject2.put("briefing", morningBriefing);
            jSONObject2.put("message", morningBriefing.optString("summary", ""));
            return true;
        }
        JSONObject todaySummary = getTodaySummary(context);
        jSONObject2.put("success", true);
        jSONObject2.put("summary", todaySummary);
        jSONObject2.put("message", todaySummary.optString("message", ""));
        return true;
    }

    public static void addExpense(Context context, double d, String str) throws Exception {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS, 0);
        JSONArray jSONArray = new JSONArray(sharedPreferences.getString("expenses", "[]"));
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("date", todayKey());
        jSONObject.put("amount", d);
        jSONObject.put("item", str);
        jSONArray.put(jSONObject);
        sharedPreferences.edit().putString("expenses", jSONArray.toString()).apply();
    }

    public static void addNote(Context context, String str) throws Exception {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS, 0);
        JSONArray jSONArray = new JSONArray(sharedPreferences.getString("notes", "[]"));
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("date", todayKey());
        jSONObject.put("text", str);
        jSONArray.put(jSONObject);
        sharedPreferences.edit().putString("notes", jSONArray.toString()).apply();
    }

    public static JSONObject getTodaySummary(Context context) throws Exception {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREFS, 0);
        String str = todayKey();
        JSONArray jSONArray = new JSONArray(sharedPreferences.getString("expenses", "[]"));
        StringBuilder sb = new StringBuilder();
        int i = 0;
        double d = 0.0d;
        for (int i2 = 0; i2 < jSONArray.length(); i2++) {
            JSONObject jSONObject = jSONArray.getJSONObject(i2);
            if (str.equals(jSONObject.optString("date"))) {
                double dOptDouble = jSONObject.optDouble("amount", 0.0d);
                d += dOptDouble;
                i++;
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(jSONObject.optString("item")).append(" (₹").append(Math.round(dOptDouble)).append(")");
            }
        }
        JSONArray jSONArray2 = new JSONArray(sharedPreferences.getString("notes", "[]"));
        int i3 = 0;
        for (int i4 = 0; i4 < jSONArray2.length(); i4++) {
            if (str.equals(jSONArray2.getJSONObject(i4).optString("date"))) {
                i3++;
            }
        }
        return new JSONObject().put("date", str).put("totalExpense", d).put("expenseCount", i).put("noteCount", i3).put("message", "Aaj (" + str + ") ka total kharch: ₹" + Math.round(d) + (i > 0 ? " [" + ((Object) sb) + "]" : "") + " | Notes: " + i3);
    }

    public static JSONObject getMorningBriefing(Context context) throws Exception {
        String str = new SimpleDateFormat("hh:mm a, dd MMM", Locale.US).format(new Date());
        int batteryPercent = getBatteryPercent(context);
        JSONArray jSONArray = new JSONArray(context.getSharedPreferences("yunay_reminders", 0).getString("items", "[]"));
        return new JSONObject().put("time", str).put("batteryPercent", batteryPercent).put("reminderCount", jSONArray.length()).put("summary", "Good morning! Abhi samay hai " + str + ", battery " + batteryPercent + "% hai, aur aapke " + jSONArray.length() + " reminders saved hain.");
    }

    public static String openWhatsAppOrCall(Context context, String str, String str2) {
        String strReplaceAll;
        Intent intent;
        String strSubstring;
        if (str2 == null) {
            strReplaceAll = "";
        } else {
            try {
                strReplaceAll = str2.replaceAll("[^0-9+]", "");
            } catch (Throwable th) {
                return "{\"ok\":false,\"message\":\"Error: " + th.getMessage() + "\"}";
            }
        }
        if (strReplaceAll.isEmpty()) {
            return "{\"ok\":false,\"message\":\"Phone number daalein.\"}";
        }
        if ("whatsapp".equalsIgnoreCase(str)) {
            if (strReplaceAll.startsWith("+")) {
                strSubstring = strReplaceAll.substring(1);
            } else {
                strSubstring = strReplaceAll.length() == 10 ? "91" + strReplaceAll : strReplaceAll;
            }
            intent = new Intent("android.intent.action.VIEW", Uri.parse("https://wa.me/" + strSubstring));
        } else {
            intent = new Intent("android.intent.action.DIAL", Uri.parse("tel:" + strReplaceAll));
        }
        intent.addFlags(268435456);
        context.startActivity(intent);
        return "{\"ok\":true,\"message\":\"Opening " + str + " for " + strReplaceAll + "\"}";
    }

    private static int getBatteryPercent(Context context) {
        try {
            Intent intentRegisterReceiver = context.registerReceiver(null, new IntentFilter("android.intent.action.BATTERY_CHANGED"));
            if (intentRegisterReceiver == null) {
                return -1;
            }
            int intExtra = intentRegisterReceiver.getIntExtra("level", -1);
            int intExtra2 = intentRegisterReceiver.getIntExtra("scale", -1);
            if (intExtra < 0 || intExtra2 <= 0) {
                return -1;
            }
            return (intExtra * 100) / intExtra2;
        } catch (Throwable th) {
            return -1;
        }
    }

    private static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
}
