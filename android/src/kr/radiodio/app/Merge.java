package kr.radiodio.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 웹 라디오가 재 둔 값(빠르기, 분위기)을 폰의 곡에 붙인다. 한 줄: 경로, 크기, bpm, rms, 밀도, 분위기, 연주곡, 마지막으로 튼 때(없을 수도) */
final class Merge {
    static final String HEAD = "RADIODIO-SONGS-1";

    private static String[] parts(String p) { return Normalizer.normalize(p, Normalizer.Form.NFC).split("/"); }

    /** 바뀐 곡. 폴더를 어디서부터 골랐는지 몰라서 경로를 뒤에서부터 견준다 */
    static List<Song> into(List<Song> songs, String text) {
        List<Song> out = new ArrayList<Song>();
        if (!text.startsWith(HEAD)) return null;
        Map<String, List<Song>> by = new HashMap<String, List<Song>>();
        for (Song s : songs) { String[] p = parts(s.path); String f = p[p.length - 1]; if (!by.containsKey(f)) by.put(f, new ArrayList<Song>()); by.get(f).add(s); }
        for (String l : text.split("\r?\n")) {
            String[] a = l.split("\t", -1);
            if (a.length < 7) continue;
            String[] p = parts(a[0]);
            List<Song> c = by.get(p[p.length - 1]);
            if (c == null) continue;
            Song best = null; int most = -1;
            for (Song s : c) {
                String[] q = parts(s.path);
                int k = 0;
                while (k < p.length && k < q.length && p[p.length - 1 - k].equals(q[q.length - 1 - k])) k++;
                boolean size = a[1].equals("" + s.size);
                if (!size && k < 2 && c.size() > 1) continue;
                int v = k * 2 + (size ? 1 : 0);
                if (v > most) { most = v; best = s; }
            }
            if (best == null) continue;
            try {
                if (best.bpm <= 0 && !a[2].isEmpty()) { int b = Integer.parseInt(a[2]); double r = Double.parseDouble(a[3]), d = Double.parseDouble(a[4]); if (b > 0) { best.bpm = b; best.rms = r; best.density = d; } }
            } catch (NumberFormatException ignored) { }
            if (!a[5].equals("-")) { best.mood = Mood.list(a[5]); best.inst = a[6].isEmpty() ? '?' : a[6].charAt(0); }
            if (a.length > 7) try { best.heard = Long.parseLong(a[7]); } catch (NumberFormatException ignored) { }
            out.add(best);
        }
        return out;
    }
}
