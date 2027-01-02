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

    /** 새 글이 올라와도 시험이 어긋나지 않게 12월 27일까지의 목록만 */
    static List<Space.Entry> till(List<Space.Entry> l) { List<Space.Entry> o = new ArrayList<Space.Entry>(); for (Space.Entry e : l) if (e.date.compareTo("2026-12-28") < 0) o.add(e); return o; }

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
        String newest = ""; java.util.regex.Matcher dm = java.util.regex.Pattern.compile("\"date\":\\s*\"([0-9-]+)\"").matcher(dx); while (dm.find()) if (dm.group(1).compareTo(newest) > 0) newest = dm.group(1);
        ok(newest.compareTo("2026-12-27") >= 0 && Show.pick(dx, "drive", "2026-12-26", null).equals(newest), "Drive는 가장 새 회");
        ok(Show.pick(dx, "drive", "2026-12-26", "2026-12-26").equals("2026-12-26"), "알람은 그날 회");
        ok(Arrays.equals(Show.newest(ix, "night", "2026-12-30"), new String[]{"Meet Cute", "The wrong door"}) && Show.newest(ix, "night", "2026-12-26")[0].equals("Most Wanted"), "위젯에 보일 새 회");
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

        // 분위기: 그날 이야기에 맞는 곡이 앞에
        Show plainShow = night; ok(!Mood.want(night).isEmpty(), "바라는 분위기 " + Mood.want(night));
        List<Song> tagged = new ArrayList<Song>(); for (int i = 0; i < 400; i++) { Song s = new Song(); s.path = "q" + i; s.artist = "g" + i; s.bpm = 85 + i % 20; s.sec = 200; s.mood = Arrays.asList(Mood.KEYS.get(i % 11)); tagged.add(s); }
        int fit = 0, all1 = 0; for (Plan.Item x : Plan.of(night, tagged, 1, 60, none, now).items) if (x.kind == Plan.SONG && !x.slow) { all1++; if (Mood.fit(x.song.mood, Mood.want(night)) == 1) fit++; ok(!x.song.mood.contains("intense"), "Night에 격렬함 없음"); }
        ok(fit >= all1 - 1, "분위기 맞는 곡 " + fit + "/" + all1);
        ok(Mood.names(Arrays.asList("calm", "wistful")).equals("차분함, 그리움"), "이름");
        String qq = Mood.ask(tagged.subList(0, 3)); ok(qq.contains("responseSchema") && qq.contains("wistful") && !qq.contains("\"q0\""), "물음");
        Map<Integer, String[]> an = Mood.answer("{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"x\"},{\"text\":\"[{\\\"n\\\":1,\\\"m\\\":[\\\"warm\\\",\\\"없는말\\\"],\\\"v\\\":\\\"no\\\"},{\\\"n\\\":2,\\\"m\\\":[],\\\"v\\\":\\\"unknown\\\"}]\"}]}}]}", 2);
        ok(an.get(1)[0].equals("warm") && an.get(1)[1].equals("0") && an.get(2)[0].isEmpty(), "답 읽기");
        // 웹 라디오 값 받기
        List<Song> lib = new ArrayList<Song>(); String[] ps = {"/storage/emulated/0/Music/A/같은.mp3", "/storage/emulated/0/Music/B/같은.mp3", "/storage/emulated/0/Music/C/홀로.mp3", "/storage/emulated/0/Music/없음.mp3"};
        for (int i = 0; i < 4; i++) { Song s = new Song(); s.path = ps[i]; s.size = 100 + i; lib.add(s); }
        String decomposed = java.text.Normalizer.normalize("C/홀로.mp3", java.text.Normalizer.Form.NFD);
        List<Song> gg = Merge.into(lib, Merge.HEAD + "\nB/같은.mp3\t101\t90\t-12.5\t3.1\twarm,calm\t0\nMusic/A/같은.mp3\t100\t70\t-15\t2\t-\t\n" + decomposed + "\t102\t\t\t\t\t1\n다른.mp3\t1\t90\t-1\t1\tcalm\t0");
        ok(gg.size() == 3 && lib.get(1).bpm == 90 && lib.get(0).bpm == 70 && lib.get(0).mood == null && lib.get(1).mood.size() == 2 && lib.get(2).mood.isEmpty() && lib.get(2).inst == '1' && lib.get(3).bpm == 0, "값 붙이기 " + gg.size());
        ok(Merge.into(lib, "아무 글") == null, "다른 파일");
        // 뺀 곡과 까닭
        ok(Left.reason("/a/x.mp3", 44, true, false) == Left.SHORT && Left.reason("/a/x.mp3", 45, true, false) == null && Left.reason("/a/x.mp3", 720, true, false) == null && Left.reason("/a/x.mp3", 721, true, false) == Left.LONG && Left.reason("/a/x.mp3", 0, true, false) == Left.BLANK && Left.reason("/a/x.mp3", 200, false, false) == Left.OTHER && Left.reason("/a/Recordings/x.m4a", 200, true, false) == Left.PLACE, "까닭");
        List<Left> rows = new ArrayList<Left>(); String[] rp = {"/s/Music/A/같은.mp3", "/s/Music/B/같은.mp3", "/s/Music/C/홀로.mp3", "/s/Music/C/긴.mp3", "/s/Rec/전화.m4a"}; double[] rs = {200, 200, 200, 900, 60};
        for (int i = 0; i < 5; i++) rows.add(new Left(rp[i], rs[i], 100 + i, Left.reason(rp[i], rs[i], i != 4, false)));
        ok(Left.out(rows, new ArrayList<String>()).size() == 2, "견주기 전");
        List<Left> lo = Left.out(rows, Arrays.asList("B/같은.mp3\t101", "A/같은.mp3\t100", decomposed + "\t102", "C/홀로.mp3\t102", "옛/홀로.mp3\t102", "C/긴.mp3\t103", "C/없는.mp3\t9"));
        ok(lo.size() == 3 && Left.sum(lo).equals("폰의 음악 목록에 없음 1, 12분보다 긺 1, 이름이 같은 곡이 이미 있음 1"), "견준 뒤 " + Left.sum(lo));
        // 알람·벨소리로 쓰는 파일
        ok(Left.reason("/s/Alarms/x.mp3", 200, false, false) == Left.BELL && Left.reason("/s/Music/x.mp3", 200, false, true) == Left.BELL, "벨소리");
        String[][] bf = {{"/s/Alarms/곡 (1).mp3", "곡", "", "200", "9"}, {"/s/Music/곡.mp3", "곡", "가수", "200", "5"}, {"/s/Ringtones/홀로.mp3", "홀로", "", "180", "6"}, {"/s/Alarms/홀로.mp3", "홀로", "", "180", "6"}, {"/s/Ringtones/ring7.mp3", "ring7", "", "200", "5"}, {"/s/Alarms/띵.ogg", "띵", "", "3", "1"}};
        List<Left> bl = new ArrayList<Left>(); for (String[] f : bf) { double sc = Double.parseDouble(f[3]); Left x = new Left(f[0], sc, Long.parseLong(f[4]), Left.reason(f[0], sc, f[0].contains("/Music/"), false)); x.song = new Song(); x.song.title = f[1]; x.song.artist = f[2]; bl.add(x); }
        Left.bells(bl);
        ok(bl.get(0).why == Left.TWIN && bl.get(1).why == null && bl.get(2).why == null && bl.get(2).bell && bl.get(3).why == Left.TWIN && bl.get(4).why == Left.TWIN && bl.get(5).why == Left.SHORT, "원래 곡이 있으면 빼고 없으면 넣음 " + bl.get(0).why + bl.get(3).why + bl.get(4).why);
        // 말끝의 빈 소리
        Quiet qu = new Quiet(24000); for (int i = 0; i < 24000; i++) qu.add(0.2 * Math.sin(i * 0.1)); for (int i = 0; i < 24000 * 13 / 10; i++) qu.add(0.001); ok(Math.abs(qu.ms() - 1300) <= 10, "빈 소리 " + qu.ms());
        ok(new Quiet(24000).ms() == 0, "소리 없음");
        // 지난 회: 코너로 나누지 않고 최신부터 날짜순
        for (String c : new String[]{"night", "drive"}) {
            List<String[]> pq = Show.past(c.equals("night") ? ix : dx, c, "2099-01-01", "2000-01-01"); boolean down = !pq.isEmpty();
            for (int i = 1; i < pq.size(); i++) if (pq.get(i - 1)[0].compareTo(pq.get(i)[0]) <= 0) down = false;
            ok(down, c + " 지난 회 날짜순 " + pq.size());
        }
        // 듣던 자리
        Plan sp0 = Plan.of(night, all, 1, 60, none, now); int cut = 0; for (int i = 0; i < sp0.items.size(); i++) if (sp0.items.get(i).kind == Plan.SONG) { cut = i; break; }
        String wr = Spot.write(night, sp0, cut, 61000, 5000L);
        ok(Spot.read(wr, 5000L + Spot.KEEP) != null && Spot.read(wr, 5001L + Spot.KEEP) == null && Spot.read(null, 1) == null && Spot.read("엉뚱한 글", 1) == null, "열두 시간");
        int[] at0 = {-1, -1}; Plan sp1 = Spot.read(wr, 6000L).plan(night, all, at0);
        ok(at0[0] == cut && at0[1] == 61000 && line(sp1).equals(line(sp0)) && sp1.songs == sp0.songs, "그대로 되살림");
        List<Song> fewer = new ArrayList<Song>(all); fewer.remove(sp0.items.get(cut).song);
        Plan sp2 = Spot.read(wr, 6000L).plan(night, fewer, at0); ok(sp2.items.size() == sp0.items.size() - 1 && at0[0] == cut && at0[1] == 0, "듣던 곡을 지웠으면 다음부터");
        ok(Spot.read(wr, 6000L).plan(night, new ArrayList<Song>(), at0) == null, "곡을 못 읽으면 되살리지 않음");
        int nth = 0; while (sp0.items.get(nth).kind != Plan.TALK) nth++;                 // 듣던 글의 목소리를 다시 만들었으면 그 글의 처음부터
        String wt2 = Spot.write(night, sp0, nth, 61000, 5000L); Show.Talk read0 = sp0.items.get(nth).talk; String was = read0.url;
        Spot.read(wt2, 6000L).plan(night, all, at0); ok(at0[0] == nth && at0[1] == 61000, "같은 목소리면 듣던 자리");
        read0.url = was + "x"; Spot.read(wt2, 6000L).plan(night, all, at0); ok(at0[0] == nth && at0[1] == 0, "다시 만든 목소리면 처음부터");
        Spot.read(wt2.replaceAll("(?m)^(t\t[^\t]+)\t.*$", "$1"), 6000L).plan(night, all, at0); ok(at0[1] == 61000, "1.16이 남긴 자리도 읽음"); read0.url = was;
        // Space
        String LM = "../literarymorning/literarymorning.github.io/";
        List<Space.Entry> ix2 = till(Space.index(read(LM + "essays.json"))); Map<String, Long> hd = new HashMap<String, Long>();
        List<Space.Entry> od = Space.order(ix2, hd, null);
        ok(od.size() == ix2.size() && od.get(0).date.equals("2026-12-26") && od.get(2).date.equals("2026-12-15") && od.get(4).date.equals("2026-12-19"), "최신부터, 연재는 첫 편부터");
        hd.put("2026-12-15", 5L); od = Space.order(ix2, hd, null); ok(od.get(0).date.equals("2026-12-17") && od.get(1).date.equals("2026-12-19") && od.get(od.size() - 1).date.equals("2026-12-15"), "듣던 연재의 다음 편");
        for (Space.Entry e : ix2) hd.put(e.date, 100L + e.date.hashCode() % 7); ok(Space.order(ix2, hd, "2026-12-08").get(0).date.equals("2026-12-08"), "고른 글");
        Show sp = new Show(); sp.ch = "space"; sp.date = "2026-12-26";
        for (int i = 0; i < 3; i++) { Space.Entry e = Space.order(ix2, new HashMap<String, Long>(), null).get(i); Show.Talk k = Space.talk(e, read(LM + "essays/" + e.date + ".json")); ok(k.sec > 600 && k.paras.size() > 5 && k.url.endsWith(".mp3?v=" + k.url.substring(k.url.indexOf("v=") + 2)), "낭독"); sp.talks.add(k); }
        ok(sp.talks.get(2).stop.equals("「천 마리 학」 1/3"), sp.talks.get(2).stop);
        for (int L = 60; L <= 75; L += 15) for (int t = 0; t < 3; t++) { Plan p = Plan.of(sp, all, t, L, none, now); String l = line(p).replaceAll("2026-12-\\d\\d", "E"); ok(l.matches(L == 60 ? "E s( s)? E s.*" : "E s( s)? E s( s)? E s.*") && Math.abs(p.sec() / 60 - L) < 6, L + " " + l + " " + p.sec() / 60); }
        ok(line(Plan.of(sp, new ArrayList<Song>(), 1, 60, none, now)).equals("2026-12-26 2026-12-22"), "곡 없는 낭독");
        ok(Show.past(read(E + "night/index.json"), "night", "2026-12-26", "2026-12-06").size() == 4, "지난 회 " + Show.past(read(E + "night/index.json"), "night", "2026-12-26", "2026-12-06").size());
        // Lit: 공간 글과 작가론이 한 차례에
        List<Space.Entry> lit = till(Space.index(read(LM + "essays.json"), read(LM + "authors.json"))); int whos = 0; for (Space.Entry e : lit) if (e.who) whos++;
        ok(whos >= 2 && lit.size() == ix2.size() + whos, "두 목록을 합침");
        List<Space.Entry> lt0 = Space.order(lit, new HashMap<String, Long>(), "author-2026-12-20"); ok(lt0.get(0).who && lt0.get(0).id.equals("author-2026-12-20") && lt0.get(0).stop.equals("도로시 파커") && lt0.get(0).path().equals("authors/2026-12-20.json"), "고른 작가부터");
        Map<String, Long> h1 = new HashMap<String, Long>(); for (Space.Entry e : lit) if (e.who) h1.put(e.id, 9L); ok(!Space.order(lit, h1, null).get(0).who, "들은 작가론은 뒤로");
        ok(Space.talk(lt0.get(0), "{\"readAloud\":\"가. 나.\"}") == null, "음성이 없으면 건너뜀");
        Show.Talk wt = Space.talk(lt0.get(0), read(LM + "authors/2026-12-20.json").replaceFirst("\\{", "{\"audio\":{\"url\":\"audio/author-2026-12-20.mp3\",\"seconds\":900,\"hash\":\"x\"},").replaceFirst("(?s)\"audio\": \\{.*?\\}", "\"was\":0")); ok(wt.key.equals("author-2026-12-20") && wt.paras.size() > 15 && wt.url.contains("audio/author-"), "작가론 낭독");
        // 시대·언어·계절·시간대
        Map<Integer, Facts> fa = Facts.answer("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"[{\\\"n\\\":1,\\\"y\\\":1974,\\\"l\\\":\\\"en\\\",\\\"s\\\":\\\"none\\\",\\\"h\\\":\\\"night\\\"},{\\\"n\\\":2,\\\"y\\\":0,\\\"l\\\":\\\"unknown\\\",\\\"s\\\":\\\"winter\\\",\\\"h\\\":\\\"none\\\"}]\"}]}}]}", 2);
        ok(fa.get(1).decade == 1970 && fa.get(1).lang.equals("en") && fa.get(1).season == -1 && fa.get(1).hour == 3 && fa.get(2).decade == 0 && fa.get(2).lang.isEmpty() && fa.get(2).season == 3, "답 읽기");
        ok(Facts.read(("p\t" + fa.get(1).line()).split("\t", -1)).line().equals(fa.get(1).line()) && Facts.read(("p\t" + fa.get(2).line()).split("\t", -1)).season == 3, "남기고 읽기");
        ok(Facts.ask(tagged.subList(0, 3)).contains("winter") && !Facts.ask(tagged.subList(0, 3)).contains("\"q0\""), "시대 물음");
        long dec = java.time.ZonedDateTime.parse("2026-12-28T10:00+09:00").toInstant().toEpochMilli(), jul = java.time.ZonedDateTime.parse("2026-07-10T22:00+09:00").toInstant().toEpochMilli();
        ok(new Facts.Want("drive", "Flower Power", dec).season == 3 && new Facts.Want("drive", "", dec).hour == 0 && new Facts.Want("night", "", dec).hour == 3 && new Facts.Want("now", "", jul).season == 1 && new Facts.Want("now", "", jul).hour == 3 && new Facts.Want("night", "Flower Power", dec).lo == 0, "철과 때");
        List<Song> fs = new ArrayList<Song>(); for (int i = 0; i < 400; i++) { Song s = new Song(); s.path = "f" + i; s.title = "t" + i; s.artist = "g" + i; s.bpm = 85 + i % 20; s.sec = 200; s.mood = Arrays.asList(Mood.KEYS.get(i % 11)); s.facts = Facts.of(1950 + i % 7 * 10, i % 3 == 0 ? "ko" : "en", i % 10 == 0 ? "winter" : i % 10 == 1 ? "summer" : "none", "none"); fs.add(s); }
        Show fp = Show.parse("drive", read(E + "drive/2026-12-28.json"), null); int era = 0, all2 = 0, sum = 0; for (Plan.Item x : Plan.of(fp, fs, 1, 75, none, dec).items) if (x.kind == Plan.SONG) { all2++; int y = x.song.facts.decade; if (y == 1960 || y == 1970) era++; if (x.song.facts.season == 1) sum++; }
        ok(fp.corner.equals("Flower Power") && era == all2 && sum == 0, "60·70년대 곡 " + era + "/" + all2 + ", 여름 노래 " + sum);
        for (String k : new String[]{"sleep", "walk"}) { Plan p = new Plan(); p.scene = k; p.foreign = true; for (int i = 0; i < 6; i++) Now.add(p, fs, none, Plan.MID, null, 10, dec, new Random(2), 10); int s2 = 0; for (Plan.Item x : p.items) { ok(!Facts.korean(x.song), "한국어 뺌"); if (x.song.facts.season == 1) s2++; } ok(p.items.size() == 60 && (k.equals("sleep") || s2 <= 6), "여름 노래 " + s2); }
        { Song a1 = new Song(); a1.title = "비처럼 음악처럼"; ok(Facts.korean(a1), "모르면 한글로"); a1.facts = Facts.of(0, "en", "none", "none"); ok(!Facts.korean(a1), "아는 언어가 먼저"); }
        // 되풀이: 같은 노래의 다른 파일, 채널 사이의 기록, 분위기를 모르는 곡
        { Song x = new Song(), y = new Song(), u = new Song(), v = new Song(); x.path = "a"; y.path = "b"; u.path = "c"; v.path = "d"; x.artist = "김광석"; y.artist = "김광석 (Kim)"; x.title = "거리에서"; y.title = "거리에서 (Live)"; u.artist = "김광석"; u.title = "거리에서 - 2013 Remastered"; v.artist = "김광석"; v.title = "그날들";
          ok(Names.same(x).equals(Names.same(y)) && Names.same(x).equals(Names.same(u)) && !Names.same(x).equals(Names.same(v)), "같은 노래");
          Song n1 = new Song(), n2 = new Song(); n1.path = "e"; n2.path = "f"; n1.title = n2.title = "사랑"; ok(!Names.same(n1).equals(Names.same(n2)), "가수를 모르면 따로");
          Map<String, Long> pl = new HashMap<String, Long>(); pl.put("a", now - 1000); Plan.Past pst = new Plan.Past(Arrays.asList(x, y, v), pl); ok(!pst.rested(y, now) && pst.rested(v, now) && pst.tired(Names.who(v), now) > 2.9, "라이브판도 쉼");
          List<Song> ms = new ArrayList<Song>(); for (int i = 0; i < 900; i++) { Song s = new Song(); s.path = "m" + i; s.title = "t" + (i % 800); s.artist = "g" + i % 200; s.bpm = 55 + i % 60; s.sec = 200; s.mood = i % 3 == 0 ? new ArrayList<String>() : Arrays.asList(Mood.KEYS.get(i % 11)); ms.add(s); }
          Map<String, Long> hp = new HashMap<String, Long>(); Set<String> seen = new HashSet<String>(); int blank = 0, tot = 0;
          for (int d = 0; d < 4; d++) for (String c : new String[]{"now", "night"}) { long tt = now + d * 86400000L + (c.equals("now") ? 0 : 3600000L); Plan p;
              if (c.equals("now")) { p = new Plan(); p.scene = "sleep"; Now.add(p, ms, hp, 1, null, 10, tt, new Random(d), 14); Now.add(p, ms, hp, 1, null, 10, tt, new Random(d + 9), 10); ok(p.items.size() == 24, "곡 수"); }
              else p = Plan.of(night, ms, 1, 60, hp, tt);
              for (Plan.Item i : p.items) if (i.kind == Plan.SONG) { tot++; ok(seen.add(Names.same(i.song)), c + " 되풀이 " + i.song.path); if (i.song.mood.isEmpty()) blank++; hp.put(i.song.path, tt); } }
          ok(blank * 100 / tot >= 15, "분위기 모르는 곡 " + blank + "/" + tot);
          Plan rpl = new Plan(); rpl.scene = "walk"; Now.add(rpl, ms, none, 1, null, 10, now, new Random(1), 14); String out3 = rpl.items.get(3).song.path; Map<String, Long> o3 = new HashMap<String, Long>(); o3.put(out3, now); o3.put(rpl.items.get(0).song.path, now); rpl.skip(1, ms, o3, now - 5); ok(rpl.items.size() == 13 && rpl.songs == 13 && rpl.items.get(12).no == 13 && !rpl.items.get(3).song.path.equals(out3), "이어 들을 때 그 사이 나온 곡 뺌"); }
        { // 이어 듣는 방송: 그 사이 나온 곡을 바꾼다
          List<Song> bs = new ArrayList<Song>(); for (int i = 0; i < 600; i++) { Song s = new Song(); s.path = "z" + i; s.title = "노래" + i; s.artist = "가수" + i % 150; s.bpm = 55 + i % 90; s.sec = 180 + i % 97; s.mood = Arrays.asList(Mood.KEYS.get(i % 11)); bs.add(s); }
          for (Show sh : new Show[]{night, drive, sp}) { Plan p = Plan.of(sh, bs, 1, 60, none, now); Map<String, Long> h7 = new HashMap<String, Long>(); List<Integer> at7 = new ArrayList<Integer>(); for (int i = 0; i < p.items.size(); i++) if (p.items.get(i).kind == Plan.SONG) { at7.add(i); h7.put(p.items.get(i).song.path, now - 1000); }
            String a0 = p.items.get(at7.get(0)).song.path, a1 = p.items.get(at7.get(1)).song.path, a2 = p.items.get(at7.get(2)).song.path; int feel2 = Plan.feel(p.items.get(at7.get(2)).song);
            int k7 = p.renew(sh, at7.get(0), true, at7.get(1), bs, h7, now); ok(k7 == at7.size() - 2 && p.items.get(at7.get(0)).song.path.equals(a0) && p.items.get(at7.get(1)).song.path.equals(a1) && !p.items.get(at7.get(2)).song.path.equals(a2) && Plan.feel(p.items.get(at7.get(2)).song) == feel2, sh.ch + " 바꾼 곡 " + k7 + "/" + at7.size());
            Set<String> one = new HashSet<String>(); for (int i : at7) ok(one.add(Names.same(p.items.get(i).song)), "겹침"); ok(p.renew(sh, at7.get(0), true, at7.get(1), bs, h7, now) == 0, "두 번째는 그대로"); }
          Song e1 = new Song(), e2 = new Song(), e3 = new Song(); e1.path = "1"; e2.path = "2"; e3.path = "3"; e1.title = e2.title = e3.title = "Goodbye"; e1.artist = "에어서플라이"; e2.artist = "Air Supply"; e3.artist = "다른 가수"; e1.sec = 241.2; e2.sec = 241.6; e3.sec = 199;
          Map<String, Long> he = new HashMap<String, Long>(); he.put("1", now); Plan.Past pe = new Plan.Past(Arrays.asList(e1, e2, e3), he); ok(pe.last(e2) == now && pe.last(e3) == 0, "가수 이름이 달라도 같은 녹음");
          Merge.into(Arrays.asList(e1), Merge.HEAD + "\n1\t0\t90\t-1\t1\tcalm\t0\t12345"); ok(e1.heard == 12345, "크롬에서 튼 때"); }
        // Now
        for (int i = 0; i < all.size(); i++) { Song s = all.get(i); s.mood = Arrays.asList(Mood.KEYS.get(i % 11)); s.inst = i % 9 == 0 ? '1' : i % 9 == 1 ? 'y' : '0'; }
        for (String k : Now.KEYS) {
            Plan p = new Plan(); p.scene = k; Random rr = new Random(5);
            for (int i = 0; i < 20; i++) Now.add(p, all, none, Plan.MID, "rain", 22, now, rr, i == 0 ? 14 : 10);
            ok(p.items.size() == 204 && p.items.get(203).no == 204, k + " 이어짐"); int hit = 0;
            for (int i = 0; i < 204; i++) { Plan.Item x = p.items.get(i); Now.Spec q = Now.spec(k, Plan.MID, "rain", 22, i);
                ok(x.song.bpm >= q.lo && x.song.bpm <= q.hi, k + " 빠르기 " + x.song.bpm); if (k.equals("desk")) ok(x.song.inst == '1', "연주곡만"); if (k.equals("weather")) ok(Mood.fit(x.song.mood, q.moods) > 0, "비 오는 날 분위기");
                if (i < 14 && Mood.fit(x.song.mood, q.moods) >= 0.5) hit++; if (i > 0) ok(!x.song.path.equals(p.items.get(i - 1).song.path), "잇달아 같은 곡");
                if (i > 0 && i < 14) ok(!Names.who(x.song).equals(Names.who(p.items.get(i - 1).song)) , k + " 잇달아 같은 가수"); }
            ok(hit >= 11, k + " 분위기 " + hit);
        }
        Plan nd = new Plan(); nd.scene = "desk"; Now.add(nd, raw, none, 1, null, 9, now, new Random(1), 10); ok(nd.items.isEmpty() && nd.note.contains("연주곡"), "연주곡 없음");
        Plan few = new Plan(); few.scene = "walk"; Now.add(few, all.subList(0, 2), none, 1, null, 9, now, new Random(1), 10); ok(few.items.size() == 10, "곡이 둘뿐");
        ok(Now.sky(73, true, 0).equals("snow") && Now.sky(61, true, 50).equals("rain") && Now.sky(0, false, 0).equals("clearnight") && Now.sky(3, true, 40).equals("windy") && Now.sky(45, true, 0).equals("fog"), "날씨");
        // 몸통 색: 글자와 화면 속 글자가 모두 읽히는지
        for (int i = 0; i < Skin.COUNT; i++) { Skin k = new Skin(i); ok(Skin.contrast(k.body, k.ink) > 4.5, "몸통 글자 " + i + " " + Skin.contrast(k.body, k.ink)); ok(Skin.contrast(k.screen, k.glow) > 4.5 && Skin.contrast(k.screen, 0xffa7adc3) > 4.5 && Skin.contrast(k.glow, 0xff14202a) > 4.5 && Skin.contrast(k.glow, 0xff2a1416) > 4.5, "화면 글자 " + i); }
        ok(Lines.sentence("하나. 둘이에요? 셋", 6, false) == 4 && Lines.sentence("하나. 둘이에요? 셋", 6, true) == 9 && Lines.sentence("3.5도예요. 넷", 0, true) == 7, "문장 나누기");
        // 양쪽 정렬
        for (Show sh : new Show[]{night, drive}) for (Show.Talk tk : sh.talks) for (String s : tk.paras) for (int wd = 200; wd < 420; wd += 37) {
            float[] cw = new float[s.length()]; for (int i = 0; i < cw.length; i++) { char ch = s.charAt(i); cw[i] = ch == ' ' ? 4 : ch < 256 ? 8 : 15; }
            StringBuilder joined2 = new StringBuilder();
            for (Lines.Line l : Lines.of(s, cw, wd, 17)) { joined2.append(s, l.start, l.end); ok(l.width <= wd + 0.01f, "넘침"); if (l.start > 0) ok(",.?!”’」…".indexOf(s.charAt(l.start)) < 0, "줄 첫머리 " + s.charAt(l.start)); if (!l.last && l.width > 0 && l.x.length > 5) ok(Math.abs(l.width - wd) < 0.1f || l.width < wd, "정렬"); }
            ok(joined2.toString().replace(" ", "").equals(s.replace(" ", "")), "글자가 빠지지 않음");
        }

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
