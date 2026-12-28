package kr.radiodio.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 방송 순서 짜기와 선곡. 웹 라디오와 같은 규칙 */
final class Plan {
    static final int TALK = 0, SONG = 1, SIG = 2;
    static final int SLOW = 0, MID = 1, FAST = 2;
    static final int TAIL = 2;
    private static final List<String> LIT = java.util.Arrays.asList("calm", "wistful", "dreamy");
    private static final long DAY = 86400000L;
    /** 한 번 튼 노래가 쉬는 동안. 아직 안 튼 곡이 다 나온 뒤에야 오래된 것부터 다시 나온다 */
    static final long REST = 60 * DAY;

    static final class Item {
        int kind, no, step;
        Show.Talk talk;
        Song song;
        boolean open, slow, last;

        String label() { return kind == TALK ? talk.stop : kind == SONG ? song.title : open ? "Sign-on" : "Sign-off"; }
        double sec() { return kind == TALK ? talk.sec : kind == SONG ? song.sec : 15; }
    }

    final List<Item> items = new java.util.concurrent.CopyOnWriteArrayList<Item>();
    /** Now에서만: 하는 일, 날씨, 이미 고른 곡, 모자랄 때의 안내 */
    String scene, sky, note = "";
    /** Now에서 한국어 노랫말을 뺀다 */
    boolean foreign;
    final Set<String> used = new HashSet<String>();
    int songs;
    boolean shortOfSongs;

    double sec() { double s = 0; for (Item x : items) s += x.sec(); return s; }

    static double dice(String s) {
        int h = (int) 2166136261L;
        for (int i = 0; i < s.length(); i++) h = (h ^ s.charAt(i)) * 16777619;
        h ^= h >>> 15; h *= (int) 2246822507L; h ^= h >>> 13;
        return (h & 0xffffffffL) / 4294967296.0;
    }

    static int feel(Song s) { return s.bpm < 80 ? SLOW : s.bpm <= 110 ? MID : FAST; }

    private static final class Row { Song s; double f, base; long ago; boolean rested; int turn; }

    /** Now를 이어 들을 때, 그 사이 다른 채널에서 나온 노래는 남은 순서에서 뺀다 */
    void skip(int at, List<Song> all, Map<String, Long> played, long since) {
        Past past = new Past(all, played);
        for (int i = items.size() - 1; i > at; i--) if (items.get(i).kind == SONG && past.last(items.get(i).song) > since) items.remove(i);
        for (int i = at + 1; i < items.size(); i++) items.get(i).no = items.get(i - 1).no + 1;
        if (!items.isEmpty()) songs = items.get(items.size() - 1).no;
    }

    /** 전에 짜 둔 방송을 이어 들을 때, 그 뒤 다른 채널에서 나온 노래를 쉰 곡으로 바꾼다. at부터(half면 그다음부터), pick은 작가가 고른 자리라 그대로 */
    int renew(Show show, int at, boolean half, int pick, List<Song> all, Map<String, Long> played, long now) {
        Past past = new Past(all, played);
        Set<String> have = new HashSet<String>(), singers = new HashSet<String>();
        for (Item x : items) if (x.kind == SONG) { have.add(Names.same(x.song)); singers.add(Names.who(x.song)); }
        Map<Integer, List<Song>> lines = new HashMap<Integer, List<Song>>();
        int n = 0;
        for (int i = Math.max(0, half ? at + 1 : at); i < items.size(); i++) {
            Item x = items.get(i);
            if (x.kind != SONG || i == pick || past.rested(x.song, now)) continue;
            int f = x.song.bpm > 0 ? feel(x.song) : MID;
            if (!lines.containsKey(f)) lines.put(f, rank(all, f, played, show.date + "|" + show.ch + "|" + now + "|", show.ch.equals("night"),
                show.ch.equals("space") ? LIT : Mood.want(show), singers, now, new Facts.Want(show.ch, show.corner, now)));
            for (Song s : lines.get(f)) if (past.rested(s, now) && have.add(Names.same(s))) { x.song = s; n++; break; }
        }
        return n;
    }

    /** 어느 채널에서든 언제 나왔는지. 노래(같은 노래의 다른 파일까지)와 가수마다 */
    static final class Past {
        private final Map<String, Long> song = new HashMap<String, Long>(), who = new HashMap<String, Long>();
        /** 제목마다 {길이, 때}. 가수가 다르게 적혔거나 비어 있어도 제목과 길이가 같으면 같은 녹음으로 본다 */
        private final Map<String, List<double[]>> cut = new HashMap<String, List<double[]>>();

        Past(List<Song> all, Map<String, Long> played) {
            for (Song s : all) { Long at = played.get(s.path); if (at != null) { late(song, Names.same(s), at); late(who, Names.who(s), at);
                if (s.sec > 0) { String t = Names.title(s); if (!cut.containsKey(t)) cut.put(t, new ArrayList<double[]>()); cut.get(t).add(new double[]{s.sec, at}); } } }
        }

        private static void late(Map<String, Long> m, String k, long at) { Long b = m.get(k); if (b == null || at > b) m.put(k, at); }

        /** 나온 적이 없으면 0 */
        long last(Song s) {
            Long b = song.get(Names.same(s)); long at = b == null ? 0 : b;
            List<double[]> l = cut.get(Names.title(s));
            if (l != null) for (double[] c : l) if (Math.abs(c[0] - s.sec) <= 1.5) at = Math.max(at, (long) c[1]);
            return at;
        }
        boolean rested(Song s, long now) { return now - last(s) > REST; }
        /** 가수가 방금 나왔으면 3, 이레가 지나면 0 */
        double tired(String w, long now) { Long at = who.get(w); return at == null ? 0 : 3 * Math.max(0, 1 - (now - at) / (7.0 * DAY)); }
    }

    /** 두 달 안에 튼 곡은 쉬고, 가수마다 한 곡씩 내세워 가수끼리 견준다 */
    static List<Song> rank(List<Song> all, int feel, final Map<String, Long> played, String seed, boolean night, List<String> want, Set<String> avoid, long now, Facts.Want fit) {
        int center = feel == SLOW ? 68 : feel == MID ? 95 : 122;
        Past past = new Past(all, played);
        Map<String, List<Row>> by = new HashMap<String, List<Row>>();
        for (Song s : all) {
            if (s.bpm <= 0 || feel(s) != feel) continue;
            Row r = new Row();
            r.s = s; r.ago = now - past.last(s); r.rested = past.rested(s, now);
            r.base = -Math.abs(s.bpm - center) / 60.0 - (s.density > 6.5 ? 0.8 : 0) + 1.2 * dice(seed + s.path)
                + 2 * Mood.fit(s.mood, want, dice(seed + "mood|" + s.path)) - (night && s.mood != null && s.mood.contains("intense") ? 2 : 0) + fit.score(s);
            String w = Names.who(s);
            if (!by.containsKey(w)) by.put(w, new ArrayList<Row>());
            by.get(w).add(r);
        }
        List<Row> first = new ArrayList<Row>(), again = new ArrayList<Row>();
        for (Map.Entry<String, List<Row>> e : by.entrySet()) {
            for (Row r : e.getValue()) r.f = r.base;
            Collections.sort(e.getValue(), BEST);
            double late = past.tired(e.getKey(), now), g = 1.2 * dice(seed + "who|" + e.getKey());
            int i = 0;
            for (Row r : e.getValue()) {
                r.turn = i++; r.f = r.base + g - late;
                (r.turn > 0 || (avoid != null && avoid.contains(e.getKey())) ? again : first).add(r);
            }
        }
        Collections.sort(first, BEST);
        Collections.sort(again, new Comparator<Row>() { @Override public int compare(Row a, Row b) { return a.turn != b.turn ? a.turn - b.turn : BEST.compare(a, b); } });
        List<Song> out = new ArrayList<Song>();
        Set<String> once = new HashSet<String>();
        List<Song> twin = new ArrayList<Song>();               // 같은 노래의 다른 파일은 맨 뒤로
        for (Row r : first) (once.add(Names.same(r.s)) ? out : twin).add(r.s);
        for (Row r : again) (once.add(Names.same(r.s)) ? out : twin).add(r.s);
        out.addAll(twin);
        return out;
    }

    private static final Comparator<Row> BEST = new Comparator<Row>() { @Override public int compare(Row a, Row b) {
        if (a.rested != b.rested) return a.rested ? -1 : 1;
        int c = a.rested ? Double.compare(b.f, a.f) : Long.compare(b.ago, a.ago);
        return c != 0 ? c : a.s.path.compareTo(b.s.path);
    } };

    private static final Comparator<Song> FASTER = new Comparator<Song>() { @Override public int compare(Song a, Song b) { return b.bpm - a.bpm; } };

    /** all: 폰의 곡(안 잰 곡 포함). minutes: 60 또는 75 */
    static Plan of(Show show, List<Song> all, int tempo, int minutes, Map<String, Long> played, long now) {
        if (show.ch.equals("space")) return space(show, all, tempo, minutes, played, now);
        boolean night = show.ch.equals("night");
        List<Show.Talk> talks = new ArrayList<Show.Talk>();
        for (Show.Talk t : show.talks) if (t.url != null) talks.add(t);
        int per = minutes >= 75 ? 2 : 1, n = talks.size(), h = n > 1 && talks.get(0).key.equals("hi") ? 1 : 0;
        int gaps = n == 0 ? 6 : h + (n - 1 - h) * per, main = night ? gaps : gaps + TAIL, slow = night ? TAIL : 0;
        Facts.Want fit = new Facts.Want(show.ch, show.corner, now);
        String seed = show.date + "|" + show.ch + "|";
        List<Song> a = rank(all, tempo, played, seed, night, Mood.want(show), null, now, fit), m = new ArrayList<Song>(), s = new ArrayList<Song>();
        if (night && tempo == SLOW) {
            List<Song> pick = new ArrayList<Song>(a.subList(0, Math.min(a.size(), main + slow)));
            Collections.sort(pick, FASTER);
            int k = Math.max(0, pick.size() - slow);
            m.addAll(pick.subList(0, k)); s.addAll(pick.subList(k, pick.size()));
        } else {
            m.addAll(a.subList(0, Math.min(a.size(), main)));
            if (night) {
                Set<String> used = new HashSet<String>();
                for (Song x : m) used.add(Names.who(x));
                List<Song> b = rank(all, SLOW, played, seed, true, Mood.want(show), used, now, fit);
                s.addAll(b.subList(0, Math.min(b.size(), slow)));
                Collections.sort(m, FASTER); Collections.sort(s, FASTER);
            }
        }
        Plan p = new Plan();
        p.shortOfSongs = m.size() < main || s.size() < slow;
        // 잰 곡이 모자라면 아직 안 잰 곡으로 채운다(방송이 비지 않게)
        if (p.shortOfSongs) {
            Set<Song> used = new HashSet<Song>(m); used.addAll(s);
            List<Song> rest = new ArrayList<Song>();
            for (Song x : all) if (x.bpm == 0 && !used.contains(x)) rest.add(x);
            final String sd = seed;
            Collections.sort(rest, new Comparator<Song>() { @Override public int compare(Song x, Song y) { return Double.compare(dice(sd + x.path), dice(sd + y.path)); } });
            int i = 0;
            while (m.size() < main && i < rest.size()) m.add(rest.get(i++));
            while (s.size() < slow && i < rest.size()) s.add(rest.get(i++));
        }
        List<Song> songs = new ArrayList<Song>(m); songs.addAll(s);
        int end = Math.min(TAIL, Math.max(0, songs.size() - (n - 1))), mid = songs.size() - end, at = 0;
        if (n == 0) { end = songs.size(); mid = 0; }
        if (mid <= 0) h = 0;
        int others = n - 1 - h, rest = mid - h;
        for (int i = 0; i < n; i++) {
            Item t = new Item(); t.kind = TALK; t.talk = talks.get(i); p.items.add(t);
            int c = i == n - 1 ? end : h == 1 && i == 0 ? 1 : others <= 0 ? 0 : rest / others + (i - h < rest % others ? 1 : 0);
            for (; c > 0 && at < songs.size(); c--) p.song(songs.get(at), at >= m.size(), ++at);
        }
        if (n == 0) while (at < songs.size()) p.song(songs.get(at), at >= m.size(), ++at);
        p.songs = songs.size();
        int lastTalk = -1;
        for (int i = 0; i < p.items.size(); i++) if (p.items.get(i).kind == TALK) lastTalk = i;
        if (night) {
            int step = 0;
            for (int i = lastTalk + 1; i < p.items.size(); i++) if (p.items.get(i).slow) p.items.get(i).step = step++;
            Item e = p.items.isEmpty() ? null : p.items.get(p.items.size() - 1);
            if (e != null && e.kind == SONG) e.last = true;
        }
        if (n > 0) {
            Item c = new Item(); c.kind = SIG; p.items.add(lastTalk + 1, c);
            Item o = new Item(); o.kind = SIG; o.open = true; p.items.add(0, o);
        }
        return p;
    }

    /** 60분 글 두 편, 75분 세 편. 글 사이는 두 곡까지, 남는 시간은 마지막 글 뒤에 */
    private static Plan space(Show show, List<Song> all, int tempo, int minutes, Map<String, Long> played, long now) {
        List<Show.Talk> talks = show.talks.subList(0, Math.min(show.talks.size(), minutes >= 75 ? 3 : 2));
        double talk = 0; for (Show.Talk t : talks) talk += t.sec;
        List<Song> a = rank(all, tempo, played, show.date + "|space|", false, LIT, null, now, new Facts.Want("space", "", now));
        Plan p = new Plan();
        int k = talks.size(), n = 0; double best = 1e9, tot = talk;
        for (int i = 1; i <= Math.min(2 * k + 4, a.size()); i++) {
            tot += a.get(i - 1).sec;
            double e = Math.abs(tot - minutes * 60) + (tot > minutes * 60 + 180 ? 600 : 0);
            if (e < best) { best = e; n = i; }
        }
        n = Math.min(a.size(), Math.max(n, k));                // 글마다 뒤에 적어도 한 곡
        p.shortOfSongs = a.size() < k;
        int at = 0, extra = n - k;
        for (int i = 0; i < k; i++) {
            Item t = new Item(); t.kind = TALK; t.talk = talks.get(i); p.items.add(t);
            int c = i == k - 1 ? n - at : Math.min(n - at, extra > 0 ? 2 : 1);
            if (i < k - 1 && extra > 0) extra--;
            for (; c > 0; c--) p.song(a.get(at), false, ++at);
        }
        p.songs = at;
        return p;
    }

    private void song(Song s, boolean slow, int no) {
        Item x = new Item(); x.kind = SONG; x.song = s; x.slow = slow; x.no = no; items.add(x);
    }

    /** 앞 소리가 끝나기 몇 초 전에 다음 것을 겹쳐 트는지 */
    static double lead(String ch, Item a, Item b) {
        boolean night = ch.equals("night");
        if (a.kind == SIG && b.kind == TALK) return night ? 3.6 : 3;
        if (a.kind == TALK && b.kind == SIG) return night ? 3 : 2.4;
        return 1;
    }

    /** 이야기가 끝나고 곡이 나오기까지: {쉬는 밀리초, 소리가 차오르는 밀리초}. 다른 자리는 null(겹쳐 넘김) */
    static int[] rest(String ch, Item a, Item b) {
        if (a.kind != TALK || b.kind != SONG) return null;
        return ch.equals("night") ? new int[]{1500, 2000} : ch.equals("drive") ? new int[]{800, 1000} : null;
    }

    /** 곡 크기 맞추기: 줄이기만 한다 */
    static float gain(Item x) {
        if (x.kind != SONG) return 1;
        double g = Math.max(0.2, Math.min(1, Math.pow(10, (-21 - x.song.rms) / 20)));
        return (float) g * fall(x);
    }

    /** 느린 곡이 이어질수록 작아지는 정도 */
    static float fall(Item x) { return x.slow ? (float) Math.max(0.4, 1 - 0.12 * x.step) : 1; }
}
