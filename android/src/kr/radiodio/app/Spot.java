package kr.radiodio.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 듣던 자리. 앱을 완전히 닫아도 같은 순서의 같은 곳에서 이어 듣도록 글로 남긴다 */
final class Spot {
    static final long KEEP = 12 * 3600000L;

    String date = "", scene = "", sky = "";
    /** 회의 꼭지. 낭독 채널은 이것으로 같은 글을 다시 부른다 */
    final List<String> talks = new ArrayList<String>();
    int ms;
    /** 적어 둔 때 */
    long when;
    private int at;
    private final List<String[]> rows = new ArrayList<String[]>();

    private static String flat(String s) { return s == null ? "" : s.replaceAll("[\t\r\n]", " "); }

    /** 목소리 파일의 이름. 다시 만든 목소리는 이름이 다르다 */
    private static String mark(Show.Talk t) { return t.url == null ? "" : flat(t.url.substring(t.url.lastIndexOf('/') + 1)); }

    static String write(Show show, Plan p, int at, int ms, long now) {
        int from = p.scene == null ? 0 : Math.max(0, at - 4);           // Now는 끝없이 늘어나므로 지난 네 곡까지만
        StringBuilder b = new StringBuilder("1\t").append(now).append('\t').append(show.date).append('\t').append(at - from).append('\t').append(ms).append('\t').append(flat(p.scene)).append('\t').append(flat(p.sky));
        for (Show.Talk t : show.talks) b.append('\t').append(t.key);
        for (int i = from; i < p.items.size(); i++) {
            Plan.Item x = p.items.get(i);
            if (x.kind == Plan.TALK) b.append("\nt\t").append(x.talk.key).append('\t').append(mark(x.talk));
            else if (x.kind == Plan.SIG) b.append("\ng\t").append(x.open ? 1 : 0);
            else b.append("\ns\t").append(flat(x.song.path)).append('\t').append(x.no).append('\t').append(x.step).append('\t').append(x.slow ? 1 : 0).append('\t').append(x.last ? 1 : 0);
        }
        return b.toString();
    }

    /** 열두 시간이 지났거나 읽을 수 없으면 null */
    static Spot read(String text, long now) {
        if (text == null) return null;
        try {
            String[] l = text.split("\n"), a = l[0].split("\t", -1);
            long w = Long.parseLong(a[1]);
            if (!a[0].equals("1") || now - w > KEEP || now < w - 60000) return null;
            Spot s = new Spot(); s.when = w;
            s.date = a[2]; s.at = Integer.parseInt(a[3]); s.ms = Integer.parseInt(a[4]); s.scene = a[5]; s.sky = a[6];
            for (int i = 7; i < a.length; i++) s.talks.add(a[i]);
            for (int i = 1; i < l.length; i++) s.rows.add(l[i].split("\t", -1));
            return s.at < 0 || s.at >= s.rows.size() ? null : s;
        } catch (RuntimeException e) { return null; }
    }

    /** 듣던 순서를 되살린다. 그 사이 지운 곡은 빼고, 이을 자리가 없으면 null */
    Plan plan(Show show, List<Song> songs, int[] start) {
        Map<String, Song> by = new HashMap<String, Song>();
        for (Song s : songs) by.put(flat(s.path), s);
        Plan p = new Plan();
        int first = -1, song = 0, lost = 0;
        try {
            for (int i = 0; i < rows.size(); i++) {
                String[] a = rows.get(i);
                boolean same = true;                                    // 그 사이 목소리가 바뀐 글은 그 글의 처음부터
                Plan.Item x = new Plan.Item();
                if (a[0].equals("t")) { x.kind = Plan.TALK; for (Show.Talk t : show.talks) if (t.key.equals(a[1]) && t.url != null) x.talk = t; if (x.talk == null) continue; same = a.length < 3 || a[2].equals(mark(x.talk)); }
                else if (a[0].equals("g")) { x.kind = Plan.SIG; x.open = a[1].equals("1"); }
                else {
                    song++;
                    x.kind = Plan.SONG; x.song = by.get(a[1]);
                    if (x.song == null) { lost++; continue; }
                    x.no = Integer.parseInt(a[2]); x.step = Integer.parseInt(a[3]); x.slow = a[4].equals("1"); x.last = a[5].equals("1");
                    p.songs = Math.max(p.songs, x.no); p.used.add(x.song.path);
                }
                if (i >= at && first < 0) { first = p.items.size(); start[1] = i == at && same ? ms : 0; }
                p.items.add(x);
            }
        } catch (RuntimeException e) { return null; }
        if (first < 0 || lost * 2 > song) return null;
        if (!scene.isEmpty()) { p.scene = scene; p.sky = sky.isEmpty() ? null : sky; }
        start[0] = first;
        return p;
    }
}
