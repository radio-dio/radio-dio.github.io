package kr.radiodio.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** 이야기 없이, 지금 하는 일에 맞는 곡만 이어진다. 빠르기로 먼저 거르고 분위기로 줄 세운다. 웹 라디오와 같은 규칙 */
final class Now {
    static final String[] KEYS = {"walk", "workout", "labor", "desk", "road", "sleep", "weather"}, NAMES = {"Walk", "Workout", "Labor", "Desk", "Road", "Easy", "Weather"};
    private static final String[][] SKY = {{"clear", "Clear", "bright", "driving"}, {"clearnight", "Clear", "dreamy", "calm"}, {"cloudy", "Cloudy", "wistful", "calm"}, {"fog", "Fog", "dreamy", "lonely"},
        {"rain", "Rain", "lonely", "wistful"}, {"snow", "Snow", "tender", "warm"}, {"storm", "Storm", "grand", "intense"}, {"windy", "Windy", "grand", "intense"}};

    static final class Spec { int lo, hi, c; List<String> moods; boolean inst, must; }

    private static Spec s(int lo, int hi, int c, String... m) { Spec s = new Spec(); s.lo = lo; s.hi = hi; s.c = c; s.moods = Arrays.asList(m); return s; }

    static String name(String scene) { return NAMES[Math.max(0, Arrays.asList(KEYS).indexOf(scene))]; }
    static String skyName(String sky) { for (String[] k : SKY) if (k[0].equals(sky)) return k[1]; return ""; }

    /** WMO 날씨 코드 */
    static String sky(int code, boolean day, double wind) {
        if (code >= 95) return "storm";
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return "snow";
        if (code >= 51 && code <= 82) return "rain";
        if (wind >= 36) return "windy";
        if (code == 45 || code == 48) return "fog";
        return code >= 2 ? "cloudy" : day ? "clear" : "clearnight";
    }

    static Spec spec(String scene, int tempo, String sky, int hour, int n) {
        if (scene.equals("workout")) return s(116, 185, 132, "driving", "intense");
        if (scene.equals("labor")) return s(94, 130, 112, "bright", "playful");
        if (scene.equals("desk")) { Spec d = s(0, 112, 84, "calm", "dreamy"); d.inst = true; return d; }
        if (scene.equals("road")) return s(94, 142, 116, "driving", "bright");
        if (scene.equals("sleep")) return s(0, 82, 74 - Math.min(14, n), "calm", "tender");      // 갈수록 느리게
        if (scene.equals("weather")) {
            Spec w = tempo == Plan.FAST ? s(111, 999, 122) : tempo == Plan.SLOW ? s(0, 79, 68) : s(80, 110, 95);
            String k = sky != null ? sky : hour >= 6 && hour < 18 ? "clear" : "clearnight";
            for (String[] x : SKY) if (x[0].equals(k)) w.moods = Arrays.asList(x[2], x[3]);
            w.must = true;
            return w;
        }
        return s(86, 116, 100, "warm", "bright");
    }

    private static final class Row { Song t; double v; int turn; boolean rested; long last; }

    /** 뒤에 n곡을 붙인다 */
    static void add(Plan p, List<Song> all, Map<String, Long> played, int tempo, String sky, int hour, long now, Random r, int n) {
        Spec q = spec(p.scene, tempo, sky, hour, p.songs);
        p.sky = sky; p.note = "";
        List<Song> pool = new ArrayList<Song>(), maybe = new ArrayList<Song>(), list = new ArrayList<Song>();
        for (Song t : all) if (t.bpm > 0) { if (!q.inst || t.inst == '1') pool.add(t); else if (t.inst == 'y') maybe.add(t); }
        if (p.foreign && !q.inst) {
            List<Song> f = new ArrayList<Song>();
            for (Song t : pool) if (!Facts.korean(t)) f.add(t);
            if (f.size() >= 8) pool = f; else p.note = "한국어가 아닌 곡이 모자라 모든 곡에서 골랐어요";
        }
        if (q.inst && pool.isEmpty()) pool = maybe;
        if (q.inst && pool.isEmpty()) { p.note = "연주곡으로 확인된 곡이 아직 없어요"; return; }
        for (Song t : pool) if (t.bpm >= q.lo && t.bpm <= q.hi) list.add(t);
        if (list.size() < 8) {                                 // 맞는 빠르기가 모자라면 가까운 곡까지
            final int c = q.c; int keep = Math.max(8, list.size());
            list = new ArrayList<Song>(pool);
            Collections.sort(list, new Comparator<Song>() { @Override public int compare(Song a, Song b) { return Math.abs(a.bpm - c) - Math.abs(b.bpm - c); } });
            if (list.size() > keep) list = new ArrayList<Song>(list.subList(0, keep));
        }
        if (q.must) {
            List<Song> fit = new ArrayList<Song>();
            for (Song t : list) if (t.mood != null && !t.mood.isEmpty() && Mood.fit(t.mood, q.moods) > 0) fit.add(t);
            if (fit.size() >= 8) list = fit; else p.note = "날씨에 맞는 곡이 모자라 빠르기로 골랐어요";
        }
        if (list.isEmpty()) { if (p.note.isEmpty()) p.note = "아직 빠르기를 잰 곡이 없어요"; return; }
        Set<String> singers = new HashSet<String>();
        for (Song t : list) singers.add(Names.who(t));
        int near = Math.min(12, singers.size() / 2);
        List<String> recent = new ArrayList<String>();
        for (Plan.Item x : p.items) recent.add(Names.who(x.song));
        Song last = p.items.isEmpty() ? null : p.items.get(p.items.size() - 1).song;
        List<Song> out = new ArrayList<Song>();
        List<Song> rows = new ArrayList<Song>();
        Plan.Past past = new Plan.Past(all, played);
        Set<String> done = new HashSet<String>();               // 이번 순서에 나온 노래
        for (Song t : all) if (p.used.contains(t.path)) done.add(Names.same(t));
        while (out.size() < n) {
            if (rows.isEmpty()) {
                List<Song> free = new ArrayList<Song>();
                for (Song t : list) if (!done.contains(Names.same(t))) free.add(t);
                if (free.isEmpty()) {                          // 한 바퀴 다 돌았으면 처음부터
                    p.used.clear(); done.clear();
                    Song before = out.isEmpty() ? last : out.get(out.size() - 1);
                    for (Song t : list) if (list.size() < 3 || before == null || !t.path.equals(before.path)) free.add(t);
                }
                rows = line(free, q, p.scene, past, now, r, new Facts.Want("now", "", now));
            }
            int k = 0;
            for (int i = 0; near > 0 && i < rows.size(); i++) if (!recent.subList(Math.max(0, recent.size() - near), recent.size()).contains(Names.who(rows.get(i)))) { k = i; break; }
            Song t = rows.remove(k);
            if (!done.add(Names.same(t))) continue;              // 같은 노래의 다른 파일
            out.add(t); recent.add(Names.who(t)); p.used.add(t.path);
        }
        boolean sleep = p.scene.equals("sleep");
        if (sleep) Collections.sort(out, new Comparator<Song>() { @Override public int compare(Song a, Song b) { return b.bpm - a.bpm; } });
        for (Song t : out) {
            Plan.Item x = new Plan.Item(); x.kind = Plan.SONG; x.song = t; x.no = ++p.songs;
            if (sleep) { x.slow = true; x.step = Math.min(5, (x.no - 1) / 3); }
            p.items.add(x);
        }
    }

    /** 두 달 안에 나온 곡은 뒤로(오래된 것부터). 나머지는 가수마다 가장 어울리는 한 곡씩 앞에 세운다 */
    private static List<Song> line(List<Song> free, Spec q, String scene, Plan.Past past, long now, Random r, Facts.Want fit) {
        Map<String, List<Row>> by = new HashMap<String, List<Row>>();
        for (Song t : free) {
            Row o = new Row(); o.t = t;
            o.last = past.last(t); o.rested = past.rested(t, now);
            o.v = 2 * Mood.fit(t.mood, q.moods, r.nextDouble()) - Math.abs(t.bpm - q.c) / 40.0 - (t.density > 6.5 && (scene.equals("desk") || scene.equals("sleep")) ? 0.8 : 0)
                - past.tired(Names.who(t), now) - (!scene.equals("workout") && !q.must && t.mood != null && t.mood.contains("intense") ? 1.5 : 0) + 1.2 * r.nextDouble() + fit.score(t);
            String w = Names.who(t);
            if (!by.containsKey(w)) by.put(w, new ArrayList<Row>());
            by.get(w).add(o);
        }
        Comparator<Row> best = new Comparator<Row>() { @Override public int compare(Row a, Row b) { return a.rested != b.rested ? (a.rested ? -1 : 1) : !a.rested && a.last != b.last ? Long.compare(a.last, b.last) : a.turn != b.turn ? a.turn - b.turn : Double.compare(b.v, a.v); } };
        List<Row> all = new ArrayList<Row>();
        for (List<Row> l : by.values()) {
            Collections.sort(l, best);
            double g = 1.2 * r.nextDouble();
            for (int i = 0; i < l.size(); i++) { l.get(i).turn = i; l.get(i).v += g; }
            all.addAll(l);
        }
        Collections.sort(all, best);
        List<Song> out = new ArrayList<Song>();
        for (Row o : all) out.add(o.t);
        return out;
    }
}
