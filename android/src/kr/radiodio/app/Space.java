package kr.radiodio.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lit 채널: The Literary Morning 「공간으로 읽는 소설」과 「이 작가가 궁금하다」의 낭독. 코드의 이름은 옛 이름 space 그대로 */
final class Space {
    static final String SITE = "https://literarymorning.github.io/";
    /** 낭독 파일 앞뒤에 붙은 시그널의 길이(문장을 맞춰 밝히려고) */
    static final double IN = 16.3, OUT = 21;

    static final class Entry {
        /** id: 공간 글은 날짜, 작가론은 author-날짜 */
        String id, date, series, stop, title; boolean who;
        String path() { return (who ? "authors/" : "essays/") + date + ".json"; }
    }

    static List<Entry> index(String json) throws JSONException { return index(json, null); }

    /** authors: 작가론 목록. 없으면 null */
    static List<Entry> index(String json, String authors) throws JSONException {
        List<Entry> out = new ArrayList<Entry>();
        for (int k = 0; k < (authors == null ? 1 : 2); k++) {
        JSONArray a = new JSONObject(k == 0 ? json : authors).getJSONArray("essays");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Entry e = new Entry();
            e.date = o.getString("date"); e.series = o.optString("series", ""); e.title = o.optString("title");
            e.who = k == 1; e.id = (e.who ? "author-" : "") + e.date;
            e.stop = e.who ? o.optString("author") : "「" + o.optString("work") + "」" + (o.has("part") ? " " + o.optInt("part") + "/" + o.optInt("of") : "");
            out.add(e);
        }
        }
        Collections.sort(out, new Comparator<Entry>() { @Override public int compare(Entry x, Entry y) { return y.date.compareTo(x.date); } });
        return out;
    }

    /** List에서 접어 쌓을 두 묶음. 지금 최신 글이 있는 쪽이 위 */
    static Map<String, List<String[]>> stack(List<String[]> past) {
        Map<String, List<String[]>> out = new LinkedHashMap<String, List<String[]>>();
        for (String[] e : past) { if (!out.containsKey(e[1])) out.put(e[1], new ArrayList<String[]>()); out.get(e[1]).add(e); }
        return out;
    }

    private static final class Unit { List<Entry> list = new ArrayList<Entry>(); int rank, cut; String newest; long old; }

    /** 듣는 차례: 고른 글 → 듣던 연재의 다음 편 → 안 들은 글(최신부터) → 들은 지 오래된 글. 연재는 첫 편부터 이어서 */
    static List<Entry> order(List<Entry> index, Map<String, Long> heard, String lead) {
        Map<String, List<Entry>> units = new LinkedHashMap<String, List<Entry>>();
        for (Entry e : index) { String k = e.series.isEmpty() ? e.id : e.series; if (!units.containsKey(k)) units.put(k, new ArrayList<Entry>()); units.get(k).add(0, e); }
        List<Unit> rows = new ArrayList<Unit>();
        for (List<Entry> u : units.values()) {
            Unit r = new Unit(); int at = -1; List<Entry> left = new ArrayList<Entry>(), done = new ArrayList<Entry>();
            for (int i = 0; i < u.size(); i++) { Entry e = u.get(i); if (e.id.equals(lead)) at = i; Long h = heard.get(e.id); if (h == null) left.add(e); else { done.add(e); r.old = Math.max(r.old, h); } }
            if (at >= 0) { r.list.addAll(u.subList(at, u.size())); r.list.addAll(u.subList(0, at)); }
            else if (!left.isEmpty()) { r.list.addAll(left); r.list.addAll(done); } else r.list.addAll(u);
            r.rank = at >= 0 ? 0 : left.isEmpty() ? 3 : done.isEmpty() ? 2 : 1;
            r.cut = r.rank == 1 ? left.size() : r.list.size();
            r.newest = u.get(u.size() - 1).date;
            rows.add(r);
        }
        Collections.sort(rows, new Comparator<Unit>() { @Override public int compare(Unit a, Unit b) { return a.rank != b.rank ? a.rank - b.rank : a.rank == 3 ? Long.compare(a.old, b.old) : b.newest.compareTo(a.newest); } });
        List<Entry> out = new ArrayList<Entry>();
        for (Unit r : rows) out.addAll(r.list.subList(0, r.cut));
        for (Unit r : rows) out.addAll(r.list.subList(r.cut, r.list.size()));
        return out;
    }

    /** 아직 낭독이 없는 글은 null */
    static Show.Talk talk(Entry e, String json) throws JSONException {
        JSONObject o = new JSONObject(json), a = o.optJSONObject("audio");
        String read = o.optString("readAloud", "");
        if (a == null || a.optString("url").isEmpty() || read.isEmpty()) return null;
        Show.Talk t = new Show.Talk();
        t.key = e.id; t.stop = e.stop; t.read = true; t.sec = a.optDouble("seconds", 0);
        t.url = SITE + a.getString("url") + "?v=" + a.optString("hash");
        for (String p : read.split("\n\\s*\n")) if (!p.trim().isEmpty()) t.paras.add(p.trim());
        return t;
    }
}
