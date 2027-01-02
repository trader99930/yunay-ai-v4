package com.jarvis.assistant.voice;

import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class CricketFantasyHelper {
    private static final String TAG = "CricketFantasyHelper";

    private CricketFantasyHelper() {
    }

    public static void appendToolDeclarations(JSONArray jSONArray) {
        if (jSONArray != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("type", "OBJECT");
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("match_query", strProp("Match teams or tournament name (e.g. India vs England, MI vs CSK)"));
                jSONObject2.put("venue", strProp("Optional stadium or city name"));
                jSONObject.put("properties", jSONObject2);
                jSONObject.put("required", new JSONArray().put("match_query"));
                JSONObject jSONObject3 = new JSONObject();
                jSONObject3.put("name", "get_match_pitch_and_players");
                jSONObject3.put("description", "Fetch live upcoming cricket match Playing 11 / Squad player names, pitch report, venue stats, and Dream11 analysis from web articles.");
                jSONObject3.put("parameters", jSONObject);
                jSONArray.put(jSONObject3);
            } catch (Throwable th) {
                Log.e(TAG, "appendToolDeclarations failed", th);
            }
        }
    }

    public static boolean handleAiTool(String str, JSONObject jSONObject, JSONObject jSONObject2) {
        String strTrim;
        Object obj;
        if (!"get_match_pitch_and_players".equals(str) || jSONObject2 == null) {
            return false;
        }
        if (jSONObject == null) {
            strTrim = "";
        } else {
            try {
                strTrim = jSONObject.optString("match_query", "").trim();
            } catch (Throwable th) {
                Log.e(TAG, "handleAiTool error", th);
                try {
                    jSONObject2.put("success", false);
                    jSONObject2.put("message", "Cricket fetch error: " + th.getMessage());
                    return true;
                } catch (Throwable th2) {
                    return true;
                }
            }
        }
        String strTrim2 = jSONObject != null ? jSONObject.optString("venue", "").trim() : "";
        if (strTrim.isEmpty()) {
            jSONObject2.put("success", false);
            jSONObject2.put("message", "Match name is required.");
            return true;
        }
        String str2 = strTrim + (strTrim2.isEmpty() ? "" : " " + strTrim2) + " playing 11 squad pitch report";
        JSONArray jSONArrayFetchPlayingXiArticles = fetchPlayingXiArticles(str2);
        JSONArray jSONArray = new JSONArray();
        if (jSONArrayFetchPlayingXiArticles.length() == 0) {
            fetchNewsRss(str2, jSONArray, 6);
        } else {
            fetchNewsRss(strTrim + " dream11 prediction", jSONArray, 3);
        }
        boolean z = jSONArrayFetchPlayingXiArticles.length() > 0 || jSONArray.length() > 0;
        jSONObject2.put("success", z);
        jSONObject2.put("matchQuery", strTrim);
        jSONObject2.put("venue", strTrim2);
        jSONObject2.put("squadAndPitchPages", jSONArrayFetchPlayingXiArticles);
        jSONObject2.put("newsHeadlines", jSONArray);
        jSONObject2.put("instruction", "STRICT: Pick players ONLY from the Playing 11 / Squads found in squadAndPitchPages. Do NOT guess or include retired/out-of-squad players. If user asks for 11 or 14 players, list the probable Playing 11 / 14-player squad pool first, then give the best 11-player Dream11 team (WK, BAT, AR, BOWL) with Captain & Vice-Captain based on the pitch report.");
        if (z) {
            obj = "Fetched " + jSONArrayFetchPlayingXiArticles.length() + " squad/pitch pages and " + jSONArray.length() + " news items for " + strTrim;
        } else {
            obj = "No live squad/pitch reports found for " + strTrim;
        }
        jSONObject2.put("message", obj);
        return true;
    }

    private static JSONArray fetchPlayingXiArticles(String str) {
        int length;
        JSONArray jSONArray = new JSONArray();
        try {
            String strHttpGet = httpGet("https://lite.duckduckgo.com/lite/?q=" + URLEncoder.encode(str, "UTF-8"), 12000);
            if (strHttpGet.isEmpty()) {
                return jSONArray;
            }
            List<String> listExtractDdgLinks = extractDdgLinks(strHttpGet);
            int i = 0;
            int i2 = 0;
            while (i < listExtractDdgLinks.size() && jSONArray.length() < 3 && i2 < 6500) {
                String str2 = listExtractDdgLinks.get(i);
                String lowerCase = str2.toLowerCase(Locale.US);
                if (lowerCase.contains("cricbuzz.com")) {
                    length = i2;
                } else if (lowerCase.contains("youtube.com")) {
                    length = i2;
                } else {
                    String strHttpGet2 = httpGet(str2, 10000);
                    if (strHttpGet2.length() < 400) {
                        length = i2;
                    } else {
                        String strTrim = strHttpGet2.replaceAll("(?is)<script[^>]*>.*?</script>", " ").replaceAll("(?is)<style[^>]*>.*?</style>", " ").replaceAll("(?s)<[^>]+>", " ").replaceAll("&amp;", "&").replaceAll("&#x27;|&#39;", "'").replaceAll("&quot;", "\"").replaceAll("\\s+", " ").trim();
                        if (strTrim.length() < 300) {
                            length = i2;
                        } else {
                            String strExtractRelevantSection = extractRelevantSection(strTrim, 2400);
                            JSONObject jSONObject = new JSONObject();
                            jSONObject.put("sourceUrl", str2);
                            jSONObject.put("content", strExtractRelevantSection);
                            jSONArray.put(jSONObject);
                            length = strExtractRelevantSection.length() + i2;
                        }
                    }
                }
                i++;
                i2 = length;
            }
        } catch (Throwable th) {
            Log.w(TAG, "fetchPlayingXiArticles error: " + th.getMessage());
        }
        return jSONArray;
    }

    private static List<String> extractDdgLinks(String str) {
        ArrayList arrayList = new ArrayList();
        Matcher matcher = Pattern.compile("href=\"(https?://[^\"]+)\"[^>]*class=['\"]result-link['\"]").matcher(str);
        while (matcher.find()) {
            addUnique(arrayList, matcher.group(1));
        }
        if (arrayList.isEmpty()) {
            Matcher matcher2 = Pattern.compile("uddg=(https?%3A%2F%2F[^&\"]+)").matcher(str);
            while (matcher2.find()) {
                addUnique(arrayList, URLDecoder.decode(matcher2.group(1), "UTF-8"));
            }
        }
        return arrayList;
    }

    private static void addUnique(List<String> list, String str) {
        if (str != null && !str.isEmpty() && !list.contains(str)) {
            list.add(str);
        }
    }

    private static String extractRelevantSection(String str, int i) {
        String lowerCase = str.toLowerCase(Locale.US);
        int iIndexOf = lowerCase.indexOf("playing xi");
        if (iIndexOf < 0) {
            iIndexOf = lowerCase.indexOf("playing 11");
        }
        if (iIndexOf < 0) {
            iIndexOf = lowerCase.indexOf("probable xi");
        }
        if (iIndexOf < 0) {
            iIndexOf = lowerCase.indexOf("squad");
        }
        if (iIndexOf < 0) {
            iIndexOf = lowerCase.indexOf("pitch report");
        }
        if (iIndexOf < 0) {
            iIndexOf = 0;
        }
        int iMax = Math.max(0, iIndexOf - 300);
        return str.substring(iMax, Math.min(str.length(), iMax + i));
    }

    private static void fetchNewsRss(String str, JSONArray jSONArray, int i) {
        try {
            String strHttpGet = httpGet("https://news.google.com/rss/search?q=" + URLEncoder.encode(str, "UTF-8") + "&hl=en-IN&gl=IN&ceid=IN:en", 10000);
            if (!strHttpGet.isEmpty()) {
                XmlPullParser xmlPullParserNewPullParser = XmlPullParserFactory.newInstance().newPullParser();
                xmlPullParserNewPullParser.setInput(new StringReader(strHttpGet));
                String name = "";
                String str2 = "";
                String str3 = "";
                String str4 = "";
                int i2 = 0;
                boolean z = false;
                for (int eventType = xmlPullParserNewPullParser.getEventType(); eventType != 1 && i2 < i; eventType = xmlPullParserNewPullParser.next()) {
                    if (eventType == 2) {
                        name = xmlPullParserNewPullParser.getName();
                        if ("item".equalsIgnoreCase(name)) {
                            str2 = "";
                            str3 = "";
                            str4 = "";
                            z = true;
                        }
                    } else if (eventType == 4 && z) {
                        String text = xmlPullParserNewPullParser.getText();
                        if ("title".equalsIgnoreCase(name)) {
                            str2 = str2 + text;
                        } else if ("pubDate".equalsIgnoreCase(name)) {
                            str3 = str3 + text;
                        } else if ("description".equalsIgnoreCase(name)) {
                            str4 = str4 + text;
                        }
                    } else if (eventType == 3) {
                        if ("item".equalsIgnoreCase(xmlPullParserNewPullParser.getName()) && z) {
                            String strTrim = str4.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
                            if (strTrim.length() > 240) {
                                strTrim = strTrim.substring(0, 240);
                            }
                            JSONObject jSONObject = new JSONObject();
                            jSONObject.put("title", str2.trim());
                            jSONObject.put("pubDate", str3.trim());
                            jSONObject.put("snippet", strTrim);
                            jSONArray.put(jSONObject);
                            i2++;
                            z = false;
                        }
                        name = "";
                    }
                }
            }
        } catch (Throwable th) {
            Log.w(TAG, "fetchNewsRss error: " + th.getMessage());
        }
    }

    private static String httpGet(String str, int i) {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(i);
            httpURLConnection.setReadTimeout(i);
            httpURLConnection.setInstanceFollowRedirects(true);
            httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36");
            return httpURLConnection.getResponseCode() >= 400 ? "" : new String(readAll(httpURLConnection.getInputStream()), StandardCharsets.UTF_8);
        } catch (Throwable th) {
            return "";
        }
    }

    private static byte[] readAll(InputStream inputStream) throws Exception {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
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

    private static JSONObject strProp(String str) throws Exception {
        JSONObject jSONObject = new JSONObject();
        jSONObject.put("type", "STRING");
        jSONObject.put("description", str);
        return jSONObject;
    }
}
