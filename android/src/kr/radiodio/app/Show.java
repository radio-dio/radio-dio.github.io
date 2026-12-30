package kr.radiodio.app;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 한 회의 대본과, 서버가 미리 만든 목소리 */
final class Show {
    static final String SITE = "https://radio-dio.github.io/", VOICES = "https://raw.githubusercontent.com/radio-dio/radio-dio.github.io/audio/";

    static final class Talk {
        String key, stop, url;
        final List<String> paras = new ArrayList<String>();
        double sec;
        /** 「공간으로 읽는 소설」 낭독 */
        boolean read;

        String text() {
            StringBuilder b = new StringBuilder();
            for (String p : paras) b.append(b.length() > 0 ? "\n\n" : "").append(p);
            return b.toString();
        }
        int chars() { return text().replaceAll("[「」『』]", "").length(); }
    }

    String ch, date, corner = "", title = "";
    final List<String> moods = new ArrayList<String>();
    final List<Talk> talks = new ArrayList<Talk>();

    boolean hasHi() { return talks.size() > 1 && talks.get(0).key.equals("hi"); }

    /** 목소리가 붙은 꼭지만 남았고, 빠진 것이 없는지 */
    int voiced() { int n = 0; for (Talk t : talks) if (t.url != null) n++; return n; }

    static String indexUrl(String ch) { return SITE + "episodes/" + ch + "/index.json"; }
    static String showUrl(String ch, String date) { return SITE + "episodes/" + ch + "/" + date + ".json"; }
    static String voiceUrl(String ch, String date) { return VOICES + ch + "/" + date + ".json"; }

    /** 목록에서 고를 날짜. want가 있으면 그날. Drive는 가장 새 회, Night는 오늘(새벽 5시 전에는 어제)까지 가운데 가장 새 회 */
    static String pick(String index, String ch, String today, String want) throws JSONException {
        JSONArray a = new JSONArray(index);
        String best = null, first = null;
        for (int i = 0; i < a.length(); i++) {
            String d = a.getJSONObject(i).getString("date");
            if (d.equals(want)) return d;
            if (first == null || d.compareTo(first) < 0) first = d;
            if ((ch.equals("drive") || d.compareTo(today) <= 0) && (best == null || d.compareTo(best) > 0)) best = d;
        }
        return best == null ? first : best;
    }

    /** 앱을 열지 않고 위젯에 보일 가장 새 회. {코너, 제목} */
    static String[] newest(String index, String ch, String today) throws JSONException {
        JSONArray a = new JSONArray(index);
        String d = pick(index, ch, today, null);
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (o.getString("date").equals(d)) return new String[]{o.optString("corner"), o.optString("title")}; }
        return null;
    }

    private static final String[] NIGHT = {"Hello, Human", "Meet Cute", "Light-years", "Departures", "Most Wanted", "One Question", "To Be Continued"},
        DRIVE = {"Gods & Mortals", "Courtly Love", "Victorian", "Belle Époque", "On the Road", "Flower Power", "Modern Boys & Girls"};
    static final int STACK = 3;

    /** 타이틀마다 그동안의 회(최신부터 셋까지. 목소리를 21일 남기므로). 가장 새 회의 타이틀이 맨 위, 그 아래는 도는 차례대로 */
    static java.util.LinkedHashMap<String, List<String[]>> stack(List<String[]> past, String ch) {
        List<String> names = new ArrayList<String>(java.util.Arrays.asList(ch.equals("drive") ? DRIVE : NIGHT));
        for (String[] e : past) if (!names.contains(e[1])) names.add(e[1]);
        if (!past.isEmpty()) java.util.Collections.rotate(names, -names.indexOf(past.get(0)[1]));
        java.util.LinkedHashMap<String, List<String[]>> out = new java.util.LinkedHashMap<String, List<String[]>>();
        for (String n : names) out.put(n, new ArrayList<String[]>());
        for (String[] e : past) if (out.get(e[1]).size() < STACK) out.get(e[1]).add(e);
        return out;
    }

    /** 고를 수 있는 지난 회(목소리가 남아 있는 날까지. tools/voice.py의 KEEP). {날짜, 코너, 제목}, 최신부터 */
    static List<String[]> past(String index, String ch, String today, String since) throws JSONException {
        JSONArray a = new JSONArray(index);
        List<String[]> out = new ArrayList<String[]>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); String d = o.getString("date");
            if (d.compareTo(since) >= 0 && d.compareTo("2026-12-23") >= 0 && (ch.equals("drive") || d.compareTo(today) <= 0)) out.add(new String[]{d, o.optString("corner"), o.optString("title")});
        }
        java.util.Collections.sort(out, new java.util.Comparator<String[]>() { @Override public int compare(String[] x, String[] y) { return y[0].compareTo(x[0]); } });
        return out;
    }

    static Show parse(String ch, String episode, String voices) throws JSONException {
        JSONObject e = new JSONObject(episode);
        Show s = new Show();
        s.ch = ch; s.date = e.getString("date"); s.corner = e.optString("corner"); s.title = e.optString("title");
        JSONArray w = e.optJSONArray("moods");
        for (int i = 0; w != null && i < w.length(); i++) if (Mood.KEYS.contains(w.optString(i))) s.moods.add(w.optString(i));
        JSONArray a = e.getJSONArray("talks");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (o.has("from")) continue;
            Talk t = new Talk();
            t.key = o.getString("key"); t.stop = o.optString("stop");
            JSONArray p = o.getJSONArray("paras");
            for (int j = 0; j < p.length(); j++) t.paras.add(p.getString(j));
            s.talks.add(t);
        }
        JSONObject v = voices == null ? new JSONObject() : new JSONObject(voices).optJSONObject("talks");
        if (v == null) v = new JSONObject();
        // 목소리에서 인사말을 나누지 못한 회는 첫 이야기와 이어서 튼다
        if (s.hasHi() && !v.has("hi")) {
            Talk hi = s.talks.get(0), f = s.talks.get(1);
            JSONObject o = v.optJSONObject(f.key);
            if (o != null && o.optInt("chars") == hi.chars() + 2 + f.chars()) { f.paras.addAll(0, hi.paras); s.talks.remove(0); }
        }
        for (Talk t : s.talks) {
            JSONObject o = v.optJSONObject(t.key);
            if (o != null && o.optInt("chars") == t.chars()) { t.url = VOICES + ch + "/" + o.getString("file"); t.sec = o.optDouble("seconds", 0); }
        }
        return s;
    }
}
