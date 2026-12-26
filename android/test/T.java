package kr.radiodio.app;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

public class T {
    static int n;
    static void ok(boolean b, String s) { if (!b) throw new RuntimeException("실패: " + s); n++; }
    static String read(String f) throws Exception { return new String(Files.readAllBytes(Paths.get(f)), "UTF-8"); }
    static String line(Plan p) {
        StringBuilder b = new StringBuilder();
        for (Plan.Item x : p.items) b.append(b.length() > 0 ? " " : "").append(x.kind == Plan.TALK ? x.talk.key.toUpperCase() : x.kind == Plan.SIG ? "~" : x.slow ? "z" : "s");
        return b.toString();
    }
    static void name(String path, String t, String a, String title, String artist) { String[] r = Names.of(path, t, a); ok(r[0].equals(title) && r[1].equals(artist), path + " → " + Arrays.toString(r)); }

    public static void main(String[] z) throws Exception {
        name("/m/Air Supply/All Out of Love.mp3", "다른 곡", "Air Supply", "All Out of Love", "Air Supply");
        name("/m/01. 김광석 - 거리에서.mp3", "", "", "거리에서", "김광석");
        name("/m/7 Years.mp3", "7 Years", "Lukas", "7 Years", "Lukas");
        name("/m/99 Luftballons.mp3", "99 Luftballons", "Nena", "99 Luftballons", "Nena");
        name("/m/Track 03.mp3", "진짜 제목", "누구", "진짜 제목", "누구");
        name("/m/Yesterday - The Beatles.mp3", "x", "The Beatles", "Yesterday", "The Beatles");
        name("/m/a_b_c.mp3", null, "<unknown>", "a b c", "");
        name("/m/05 노래.mp3", "", "", "노래", "");
        Song a = new Song(), b = new Song(); a.artist = "Air Supply"; b.artist = "Air Supply (에어 서플라이) feat. 누구"; ok(Names.who(a).equals(Names.who(b)), "가수 " + Names.who(b));

        String E = "../radio-dio.github.io/episodes/", O = "../out/";
        String ix = read(E + "night/index.json"), dx = read(E + "drive/index.json");
        ok(Show.pick(ix, "night", "2026-12-26", null).equals("2026-12-26"), "오늘 회");
        ok(Show.pick(ix, "night", "2026-12-25", null).equals("2026-12-25"), "새벽 5시 전에는 어제 회");
        ok(Show.pick(dx, "drive", "2026-12-26", null).equals("2026-12-27"), "Drive는 가장 새 회");
        ok(Show.pick(dx, "drive", "2026-12-26", "2026-12-26").equals("2026-12-26"), "알람은 그날 회");
        Show night = Show.parse("night", read(E + "night/2026-12-26.json"), read(O + "night/2026-12-26.json")), drive = Show.parse("drive", read(E + "drive/2026-12-27.json"), read(O + "drive/2026-12-27.json"));
        ok(night.hasHi() && night.voiced() == 6 && drive.voiced() == 6, "여섯 꼭지 목소리");
        Show joined = Show.parse("night", read(E + "night/2026-12-26.json"), read("../au/night/2026-12-26.json"));
        ok(!joined.hasHi() && joined.voiced() == 5 && joined.talks.get(0).paras.get(0).startsWith("라디오디오입니다"), "나누지 못한 목소리는 이어서");
        ok(Show.parse("night", read(E + "night/2026-12-26.json"), null).voiced() == 0, "목소리 없음");
        ok(Show.parse("night", read(E + "night/2026-12-25.json"), read(O + "night/2026-12-25.json")).voiced() == 5, "인사말이 붙은 지난 회");

        Random r = new Random(7);
        List<Song> all = new ArrayList<Song>();
        for (int i = 0; i < 800; i++) { Song s = new Song(); s.path = "/m/" + i; s.title = "t" + i; s.artist = i < 500 ? "큰 가수 " + i % 5 : "가수 " + i; s.bpm = 55 + r.nextInt(110); s.sec = 180 + r.nextInt(80); s.rms = -10 - r.nextInt(12); all.add(s); }
        Map<String, Long> none = new HashMap<String, Long>();
        long now = 1800000000000L;
        String[][] want = {{"60", "~ HI s OPEN s A s B s C s CLOSE ~ z z", "~ HI s S1 s S2 s S3 s S4 s S5 ~ s s"}, {"75", "~ HI s OPEN s s A s s B s s C s s CLOSE ~ z z", "~ HI s S1 s s S2 s s S3 s s S4 s s S5 ~ s s"}};
        for (String[] w : want) for (int t = 0; t < 3; t++) for (int c = 0; c < 2; c++) {
            Plan p = Plan.of(c == 0 ? night : drive, all, t, Integer.parseInt(w[0]), none, now);
            ok(line(p).equals(w[1 + c]) && !p.shortOfSongs, w[0] + " " + t + " " + line(p));
            int last = 999, k = 0; Set<String> who = new HashSet<String>();
            for (Plan.Item x : p.items) if (x.kind == Plan.SONG) {
                k++; ok(x.no == k, "번호"); who.add(Names.who(x.song));
                ok(Plan.feel(x.song) == (x.slow ? Plan.SLOW : t), "템포");
                if (c == 0) { ok(x.song.bpm <= last, "점점 느려짐"); last = x.song.bpm; }
            }
            ok(who.size() == k, "가수가 겹치지 않음 " + who.size() + "/" + k);
            ok(p.items.get(p.items.size() - 1).last == (c == 0), "끝 곡");
            ok(line(Plan.of(c == 0 ? night : drive, all, t, Integer.parseInt(w[0]), none, now)).equals(line(p)), "다시 짜도 같음");
        }
        ok(line(Plan.of(joined, all, 1, 60, none, now)).equals("~ OPEN s A s B s C s CLOSE ~ z z"), "인사말 없는 회");
        // 두 주 안에 튼 곡은 쉰다
        Map<String, Long> played = new HashMap<String, Long>(); Set<String> before = new HashSet<String>();
        Plan p1 = Plan.of(night, all, 1, 60, none, now);
        for (Plan.Item x : p1.items) if (x.kind == Plan.SONG) { played.put(x.song.path, now - 86400000L); before.add(Names.who(x.song)); }
        for (Plan.Item x : Plan.of(night, all, 1, 60, played, now).items) if (x.kind == Plan.SONG) ok(!played.containsKey(x.song.path) && !before.contains(Names.who(x.song)), "어제 나온 곡과 가수");
        // 곡이 없거나, 적거나, 아직 안 잰 경우
        ok(line(Plan.of(night, new ArrayList<Song>(), 1, 60, none, now)).equals("~ HI OPEN A B C CLOSE ~"), "곡 없음");
        for (int k = 1; k < 12; k++) { Plan p = Plan.of(drive, all.subList(500, 500 + k), 2, 75, none, now); ok(line(p).startsWith("~ HI") && p.shortOfSongs, "곡 " + k); }
        List<Song> raw = new ArrayList<Song>(); for (int i = 0; i < 40; i++) { Song s = new Song(); s.path = "r" + i; s.artist = "" + i; s.sec = 200; raw.add(s); }
        ok(line(Plan.of(night, raw, 1, 60, none, now)).equals(want[0][1]), "안 잰 곡으로 채움 " + line(Plan.of(night, raw, 1, 60, none, now)));

        // 빠르기: 웹 라디오(tempo.js)로 잰 값과 견줌
        for (String f : z) {
            String[] q = f.split(":");
            byte[] d = Files.readAllBytes(Paths.get(q[0])); FloatBuffer fb = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); float[] x = new float[fb.remaining()]; fb.get(x);
            Tempo t = Tempo.of(x, x.length, 11025);
            ok(t.bpm == Integer.parseInt(q[1]) && Math.abs(t.rms - Double.parseDouble(q[2])) < 0.01 && Math.abs(t.density - Double.parseDouble(q[3])) < 0.05, q[0] + " " + t.bpm + " " + t.rms + " " + t.density + " ≠ " + f);
        }
        System.out.println("시험 " + n + "항목 통과");
    }
}
