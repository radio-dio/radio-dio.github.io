package kr.radiodio.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 앱의 곡 목록에 들지 않은 파일과 그 까닭 */
final class Left {
    static final String SHORT = "45초보다 짧음", LONG = "12분보다 긺", BLANK = "길이를 읽을 수 없음(열리지 않는 파일)", PLACE = "녹음 폴더", OTHER = "폰이 음악으로 치지 않음",
        BELL = "알람·벨소리", TWIN = "알람·벨소리로 쓰는 파일(원래 곡은 앱에 있음)",
        SAME = "이름이 같은 곡이 이미 있음", UNSEEN = "폰의 음악 목록에 없음";
    static final String[] ORDER = {UNSEEN, OTHER, BLANK, TWIN, SHORT, LONG, PLACE, SAME};

    String path; double sec; long size;
    /** null이면 목록에 든 곡 */
    String why;
    Song song;
    /** 전에는 빠졌으나 이제 넣은 곡 */
    boolean bell, timed;

    Left(String path, double sec, long size, String why) { this.path = path; this.sec = sec; this.size = size; this.why = why; }

    static String reason(String path, double sec, boolean music, boolean bell) {
        if (path.contains("/Recordings/")) return PLACE;
        if (bell || path.matches("(?s).*/(Ringtones|Alarms|Notifications)/.*")) return BELL;
        return music ? length(sec) : OTHER;
    }

    /** 파일 이름에서 확장자와, 복사할 때 붙는 (1)을 뗀 것 */
    private static String base(String path) { return Names.plain(path.substring(path.lastIndexOf('/') + 1).replaceAll("\\.[^.]+$", "").replaceAll("\\s*\\(\\d+\\)$", "")).replaceAll("^(track|audio|트랙)?\\d*$", ""); }
    private static String name(Song s) { String t = Names.plain(s.title).replaceAll("^(track|audio|트랙)?\\d*$", ""); return t.isEmpty() ? "" : t + "|" + Names.plain(s.artist); }

    /** 알람이나 벨소리로 쓰는 파일은 원래 곡이 이미 있으면 빼고, 그것뿐이면 곡으로 넣는다 */
    static void bells(List<Left> rows) {
        Set<String> names = new HashSet<String>(); Map<Long, Double> sizes = new HashMap<Long, Double>();
        for (Left x : rows) if (x.why == null) { names.add(base(x.path)); names.add(name(x.song)); sizes.put(x.size, x.sec); }
        for (Left x : rows) {
            if (x.why != BELL) continue;
            names.remove("");                                          // 이름만으로는 가릴 수 없는 것
            Double s = sizes.get(x.size);
            if (names.contains(base(x.path)) || names.contains(name(x.song)) || (s != null && x.size > 0 && Math.abs(s - x.sec) < 1)) { x.why = TWIN; continue; }
            x.why = length(x.sec);
            if (x.why == null) { x.bell = true; names.add(base(x.path)); names.add(name(x.song)); sizes.put(x.size, x.sec); }
        }
    }

    static String length(double sec) {
        return sec <= 0 ? BLANK : sec < 45 ? SHORT : sec > 720 ? LONG : null;
    }

    private static String[] parts(String p) { return Normalizer.normalize(p, Normalizer.Form.NFC).split("/"); }

    private static final class Pair { int web, score; Left row; }

    /** web = 크롬 라디오가 아는 파일(한 줄에 경로, 크기). 있으면 그 가운데 앱에 없는 것만, 없으면 폰의 소리 파일 가운데 뺀 것 모두 */
    static List<Left> out(List<Left> all, List<String> web) {
        List<Left> out = new ArrayList<Left>();
        if (web.isEmpty()) { for (Left x : all) if (x.why != null) out.add(x); return out; }
        Map<String, List<Left>> by = new HashMap<String, List<Left>>();
        for (Left x : all) { String[] p = parts(x.path); String f = p[p.length - 1]; if (!by.containsKey(f)) by.put(f, new ArrayList<Left>()); by.get(f).add(x); }
        List<Pair> pairs = new ArrayList<Pair>();
        List<String[]> files = new ArrayList<String[]>();
        Set<String> seen = new HashSet<String>();
        for (String l : web) { String[] a = l.split("\t", -1); if (a.length >= 2 && !a[0].isEmpty() && seen.add(Normalizer.normalize(a[0], Normalizer.Form.NFC))) files.add(a); }
        boolean[] near = new boolean[files.size()];
        for (int i = 0; i < files.size(); i++) {
            String[] a = files.get(i), p = parts(a[0]);
            List<Left> c = by.get(p[p.length - 1]);
            if (c == null) continue;
            for (Left x : c) {
                String[] q = parts(x.path);
                int k = 0;
                while (k < p.length && k < q.length && p[p.length - 1 - k].equals(q[q.length - 1 - k])) k++;
                boolean size = a[1].equals("" + x.size);
                if (!size && k < 2 && c.size() > 1) continue;
                Pair z = new Pair(); z.web = i; z.row = x; z.score = k * 2 + (size ? 1 : 0); pairs.add(z); near[i] = true;
            }
        }
        Collections.sort(pairs, new Comparator<Pair>() { @Override public int compare(Pair a, Pair b) { return b.score - a.score; } });
        Left[] got = new Left[files.size()];
        Set<Left> used = new HashSet<Left>();
        for (Pair z : pairs) if (got[z.web] == null && !used.contains(z.row)) { got[z.web] = z.row; used.add(z.row); }
        for (int i = 0; i < got.length; i++) {
            if (got[i] != null) { if (got[i].why != null) out.add(got[i]); continue; }
            long n = 0; try { n = Long.parseLong(files.get(i)[1]); } catch (NumberFormatException ignored) { }
            out.add(new Left(files.get(i)[0], 0, n, near[i] ? SAME : UNSEEN));
        }
        return out;
    }

    static List<Left> of(List<Left> a, String why) { List<Left> o = new ArrayList<Left>(); for (Left x : a) if (why.equals(x.why)) o.add(x); return o; }

    static String sum(List<Left> a) {
        StringBuilder s = new StringBuilder();
        for (String w : ORDER) { int n = of(a, w).size(); if (n > 0) s.append(s.length() > 0 ? ", " : "").append(w).append(' ').append(n); }
        return s.toString();
    }
}
