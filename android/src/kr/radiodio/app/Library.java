package kr.radiodio.app;

import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 폰의 음악. 목록은 폰이 이미 갖고 있는 것을 받아 오고, 빠르기는 한 번씩만 잰다 */
final class Library {
    static final String ALLOW = "android.permission.READ_MEDIA_AUDIO";
    static final int SR = 11025;
    private static volatile List<Song> songs = new ArrayList<Song>();
    private static long scanned;

    static boolean allowed(Context c) { return c.checkSelfPermission(ALLOW) == PackageManager.PERMISSION_GRANTED; }

    static Uri uri(Song s) { return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, s.id); }

    static synchronized List<Song> songs(Context c) {
        if (!allowed(c)) return new ArrayList<Song>();
        if (songs.isEmpty() || System.currentTimeMillis() - scanned > 10 * 60000L) scan(c);
        return new ArrayList<Song>(songs);
    }

    /** 바로 다시 훑는다. {늘어난 곡, 사라진 곡, 모두}. 못 읽었으면 null */
    static synchronized int[] again(Context c) {
        if (!allowed(c)) return null;
        java.util.Set<String> was = new java.util.HashSet<String>(), now = new java.util.HashSet<String>();
        for (Song s : songs.isEmpty() ? songs(c) : songs) was.add(s.path);      // songs(c)는 오래되면 스스로 다시 훑어서, 늘어난 수를 놓친다
        scan(c);
        for (Song s : songs) now.add(s.path);
        if (now.isEmpty() && !was.isEmpty()) return null;
        int all = now.size(), gone = 0;
        for (String p : was) if (!now.remove(p)) gone++;
        return new int[]{now.size(), gone, all};
    }

    /** 화면에서 자주 부르므로 기다리지 않는다 */
    static int[] count() { List<Song> a = songs; int n = 0; for (Song s : a) if (s.bpm != 0) n++; return new int[]{n, a.size()}; }
    /** 기록에 남길 시대와 언어의 분포 */
    private static String eras() {
        int n = 0, year = 0, lang = 0, ko = 0, season = 0, hour = 0;
        for (Song s : songs) if (s.facts != null) { n++; if (s.facts.decade > 0) year++; if (!s.facts.lang.isEmpty()) lang++; if (s.facts.lang.equals("ko")) ko++; if (s.facts.season >= 0) season++; if (s.facts.hour >= 0) hour++; }
        return "시대·언어 물어본 곡 " + n + "(시대 앎 " + year + ", 언어 앎 " + lang + ", 한국어 " + ko + ", 계절 " + season + ", 시간대 " + hour + ")";
    }

    /** 물어보았으나 제미나이도 모르는 곡 */
    private static int blank() { int n = 0; for (Song s : songs) if (s.mood != null && s.mood.isEmpty()) n++; return n; }
    static int facts() { int n = 0; for (Song s : songs) if (s.facts != null) n++; return n; }
    static int moods() { int n = 0; for (Song s : songs) if (s.mood != null) n++; return n; }

    private static void scan(Context c) {
        long t0 = System.currentTimeMillis();
        Map<String, String[]> known = new HashMap<String, String[]>();
        for (String l : lines(new File(c.getFilesDir(), "tracks.tsv"))) { String[] a = l.split("\t"); if (a.length == 5) known.put(a[0], a); }
        Map<String, String[]> moods = new HashMap<String, String[]>();
        for (String l : lines(new File(c.getFilesDir(), "moods.tsv"))) { String[] a = l.split("\t", -1); if (a.length == 3) moods.put(a[0], a); }
        Map<String, Facts> facts = new HashMap<String, Facts>();
        for (String l : lines(new File(c.getFilesDir(), "facts.tsv"))) { String[] a = l.split("\t", -1); Facts f = Facts.read(a); if (f != null) facts.put(a[0], f); }
        List<Song> out = new ArrayList<Song>();
        List<Left> rows = new ArrayList<Left>();
        Map<String, Double> lens = new HashMap<String, Double>();
        for (String l : lines(new File(c.getFilesDir(), "lens.tsv"))) { String[] a = l.split("\t"); if (a.length == 3) try { lens.put(a[0] + "\t" + a[1], Double.parseDouble(a[2])); } catch (NumberFormatException ignored) { } }
        Cursor q = null;
        try {
            q = c.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, new String[]{"_id", "_data", "title", "artist", "duration", "_size", "is_music", "is_ringtone", "is_alarm", "is_notification"}, null, null, null);
            while (q != null && q.moveToNext()) {
                Song s = new Song();
                s.id = q.getLong(0); s.path = q.getString(1); s.sec = q.getLong(4) / 1000.0; s.size = q.getLong(5);
                if (s.path == null) continue;
                boolean music = q.getInt(6) != 0, bell = !music && (q.getInt(7) != 0 || q.getInt(8) != 0 || q.getInt(9) != 0), blank = s.sec <= 0;
                if (blank && (music || bell)) s.sec = length(c, s, lens);
                Left row = new Left(s.path, s.sec, s.size, Left.reason(s.path, s.sec, music, bell));
                row.song = s; row.timed = blank && s.sec > 0;
                rows.add(row);
                if (row.why != null && row.why != Left.BELL) continue;
                String[] n = Names.of(s.path, q.getString(2), q.getString(3));
                s.title = n[0]; s.artist = n[1];
                String[] k = known.get(s.path);
                if (k != null && k[1].equals("" + s.size)) try {
                    s.bpm = Integer.parseInt(k[2]); s.rms = Double.parseDouble(k[3]); s.density = Double.parseDouble(k[4]);
                } catch (NumberFormatException ignored) { s.bpm = 0; }
                String[] m = moods.get(s.path.replace('\t', ' '));
                s.facts = facts.get(s.path.replace('\t', ' '));
                if (m != null) { s.mood = Mood.list(m[1]); s.inst = m[2].isEmpty() ? '?' : m[2].charAt(0); }
            }
            Left.bells(rows);
            for (Left x : rows) if (x.why == null) out.add(x.song);
        } catch (RuntimeException e) { Rec.add("곡 목록을 못 읽음: " + e); }
        finally { if (q != null) q.close(); }
        songs = out; scanned = System.currentTimeMillis();
        int[] n = count();
        Rec.add("곡 " + n[1] + "개(잰 곡 " + n[0] + ") 목록 " + (scanned - t0) + "ms · 분위기 " + moods() + ", 그 가운데 모르는 곡 " + blank() + " · " + eras());
        all = rows; compare(c);
    }

    /** 폰의 목록에 길이가 없는 곡은 파일을 열어 한 번만 알아낸다. 못 열면 0 */
    private static double length(Context c, Song s, Map<String, Double> known) {
        String k = s.path.replace('\t', ' ') + "\t" + s.size;
        Double had = known.get(k);
        if (had != null) return had;
        double sec = 0;
        android.media.MediaMetadataRetriever r = new android.media.MediaMetadataRetriever();
        try { r.setDataSource(c, uri(s)); String d = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION); if (d != null) sec = Long.parseLong(d) / 1000.0; } catch (Exception ignored) { }
        try { r.release(); } catch (Exception ignored) { }
        if (sec <= 0) {
            android.media.MediaPlayer m = new android.media.MediaPlayer();
            try { m.setDataSource(c, uri(s)); m.prepare(); sec = Math.max(0, m.getDuration() / 1000.0); } catch (Exception ignored) { }
            m.release();
        }
        append(c, "lens.tsv", k + "\t" + sec);
        return sec;
    }

    /** 전에는 빠졌으나 이제 넣은 곡 */
    static volatile List<Left> added = new ArrayList<Left>();

    private static List<Left> all = new ArrayList<Left>();
    /** 앱에 들지 않은 폰의 소리 파일 */
    static volatile List<Left> left = new ArrayList<Left>();

    private static void compare(Context c) {
        List<Left> more = new ArrayList<Left>();
        int b = 0;
        for (Left x : all) if (x.why == null && (x.bell || x.timed)) { more.add(x); if (x.bell) b++; }
        added = more;
        Rec.add("새로 넣은 곡 " + more.size() + ": 알람·벨소리로만 있던 곡 " + b + ", 길이를 다시 읽은 곡 " + (more.size() - b));
        left = Left.out(all, new ArrayList<String>());
        Rec.add("뺀 곡 " + left.size() + ": " + Left.sum(left));
    }

    private static List<String> lines(File f) {
        List<String> out = new ArrayList<String>();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            try { for (String l; (l = r.readLine()) != null; ) out.add(l); } finally { r.close(); }
        } catch (Exception ignored) { }
        return out;
    }

    private static synchronized void append(Context c, String name, String line) {
        try {
            FileOutputStream o = new FileOutputStream(new File(c.getFilesDir(), name), true);
            try { o.write((line + "\n").getBytes("UTF-8")); } finally { o.close(); }
        } catch (Exception e) { Rec.add("저장하지 못함: " + e); }
    }

    private static Map<String, Long> book;
    /** 튼 기록이 마지막으로 바뀐 때 */
    static volatile long last;

    /** 튼 기록. 모든 채널이 함께 쓴다(played-now.tsv는 1.10까지 Now만 따로 적던 것) */
    static synchronized Map<String, Long> played(Context c) {
        if (book == null) {
            Map<String, Long> m = new HashMap<String, Long>();
            for (String f : new String[]{"played.tsv", "played-now.tsv"})
                for (String l : lines(new File(c.getFilesDir(), f))) try { String[] a = l.split("\t"); long t = Long.parseLong(a[1]); Long b = m.get(a[0]); if (b == null || t > b) m.put(a[0], t); } catch (RuntimeException ignored) { }
            book = m;
        }
        return new HashMap<String, Long>(book);
    }

    static synchronized void markPlayed(Context c, Song s, String ch) {
        long now = System.currentTimeMillis(), was = new Plan.Past(songs(c), played(c)).last(s), h = (now - was) / 3600000L;
        Rec.add("곡 「" + s.title + "」 · " + (was == 0 ? "기록에 처음" : h < 48 ? h + "시간 만" : h / 24 + "일 만"));
        last = now;
        String p = s.path.replace('\t', ' ');
        book.put(p, System.currentTimeMillis());
        append(c, "played.tsv", p + "\t" + System.currentTimeMillis());
    }

    /** 아직 안 잰 곡을 섞어서 */
    static List<Song> todo(Context c) {
        List<Song> out = new ArrayList<Song>();
        for (Song s : songs(c)) if (s.bpm == 0) out.add(s);
        Collections.shuffle(out);
        return out;
    }

    static void measure(Context c, Song s) {
        if (s.bpm != 0) return;
        Tempo t = null;
        try { t = decode(c, s); } catch (Exception ignored) { } catch (OutOfMemoryError ignored) { }
        if (t == null) s.bpm = -1; else { s.rms = t.rms; s.density = t.density; s.bpm = t.bpm; }
        keep(c, s);
    }

    private static void keep(Context c, Song s) {
        append(c, "tracks.tsv", s.path.replace('\t', ' ') + "\t" + s.size + "\t" + s.bpm + "\t" + s.rms + "\t" + s.density);
    }

    private static void keepMood(Context c, Song s) { append(c, "moods.tsv", s.path.replace('\t', ' ') + "\t" + Mood.csv(s.mood) + "\t" + s.inst); }

    /** 웹 라디오가 재 둔 값을 받는다. {맞는 곡, 빠르기, 분위기}. 우리 파일이 아니면 null */
    static int[] take(Context c, String text) {
        List<Song> got = Merge.into(songs(c), text);
        if (got == null) return null;
        int b = 0, m = 0, h = 0;
        synchronized (Library.class) {
            Map<String, Long> old = played(c);
            StringBuilder y = new StringBuilder();
            for (Song s : got) { String p = s.path.replace('\t', ' '); Long w = old.get(p); if (s.heard > (w == null ? 0 : w)) { h++; book.put(p, s.heard); y.append(y.length() > 0 ? "\n" : "").append(p).append('\t').append(s.heard); } }
            if (h > 0) { append(c, "played.tsv", y.toString()); last = System.currentTimeMillis(); }
        }
        StringBuilder t = new StringBuilder(), o = new StringBuilder();
        for (Song s : got) {
            String p = s.path.replace('\t', ' ');
            if (s.bpm > 0) { b++; t.append(t.length() > 0 ? "\n" : "").append(p).append('\t').append(s.size).append('\t').append(s.bpm).append('\t').append(s.rms).append('\t').append(s.density); }
            if (s.mood != null) { m++; o.append(o.length() > 0 ? "\n" : "").append(p).append('\t').append(Mood.csv(s.mood)).append('\t').append(s.inst); }
        }
        if (b > 0) append(c, "tracks.tsv", t.toString());
        if (m > 0) append(c, "moods.tsv", o.toString());
        Rec.add("지금 라디오에서 받음: 맞는 곡 " + got.size() + ", 빠르기 " + b + ", 분위기 " + m + ", 튼 기록 " + h);
        return new int[]{got.size(), b, m, h};
    }

    private static volatile boolean tagging;
    /** 분위기 묻기가 멈춘 까닭 */
    static volatile String tagTrouble = "";

    /** 분위기를 모르는 곡의 제목과 가수를 100곡씩 제미나이에 묻는다. 뒤에서 부를 것 */
    static void tag(Context c, String key) {
        synchronized (Library.class) { if (tagging || key.isEmpty()) return; tagging = true; }
        tagTrouble = "";
        int model = 0, fails = 0, done = 0;
        try {
            List<Song> left = new ArrayList<Song>();
            boolean more = false;                          // 분위기를 다 물은 뒤 시대·언어·계절·시간대
            for (Song s : songs(c)) if (s.mood == null) left.add(s);
            while (true) {
                if (left.isEmpty()) { if (more) break; more = true; for (Song s : songs(c)) if (s.facts == null) left.add(s); continue; }
                List<Song> some = new ArrayList<Song>(left.subList(0, Math.min(100, left.size())));
                try {
                    if (more) {
                        Map<Integer, Facts> f = Facts.answer(Net.gemini(Mood.MODELS[model], key, Facts.ask(some)), some.size());
                        for (int i = 0; i < some.size(); i++) { Song s = some.get(i); Facts x = f.get(i + 1); if (x != null) { s.facts = x; append(c, "facts.tsv", s.path.replace('\t', ' ') + "\t" + x.line()); done++; } }
                    } else {
                    Map<Integer, String[]> a = Mood.answer(Net.gemini(Mood.MODELS[model], key, Mood.ask(some)), some.size());
                    for (int i = 0; i < some.size(); i++) {
                        String[] r = a.get(i + 1);
                        if (r != null) { some.get(i).mood = Mood.list(r[0]); some.get(i).inst = r[1].equals("1") ? 'y' : r[1].charAt(0); keepMood(c, some.get(i)); done++; }
                    }
                    }
                    left.subList(0, some.size()).clear(); fails = 0;
                } catch (Net.Status e) {
                    if ((e.code == 404 || e.code == 400) && !e.badKey && model < Mood.MODELS.length - 1) { model++; continue; }
                    if (e.code >= 500 && ++fails < 4) { Thread.sleep(8000); continue; }
                    tagTrouble = e.badKey || e.code == 401 || e.code == 403 ? "제미나이 키가 맞지 않아요" : e.code == 429 ? "오늘 제미나이 한도를 다 써서 다음에 이어서 해요" : "분위기 묻기가 멈췄어요(" + e.code + ")";
                    break;
                } catch (Exception e) { if (++fails > 2) { tagTrouble = "분위기 묻기가 멈췄어요. 앱을 다시 열면 이어서 해요"; Rec.add("분위기: " + e); break; } }
                Thread.sleep(6000);
            }
        } catch (InterruptedException ignored) { }
        finally { tagging = false; }
        if (done > 0 || !tagTrouble.isEmpty()) Rec.add("제미나이에 " + done + "번 새로 앎 · 분위기 " + moods() + ", " + eras() + " " + tagTrouble);
    }

    static boolean tagging() { return tagging; }

    /** 곡 앞쪽 한 대목(60초)만 풀어서 잰다 */
    private static Tempo decode(Context c, Song s) throws Exception {
        MediaExtractor x = new MediaExtractor();
        MediaCodec m = null;
        try {
            x.setDataSource(c, uri(s), null);
            MediaFormat f = null;
            for (int i = 0; i < x.getTrackCount() && f == null; i++) if (x.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/")) { x.selectTrack(i); f = x.getTrackFormat(i); }
            if (f == null) return null;
            x.seekTo((long) (Math.min(s.sec * 0.15, 30) * 1e6), MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            m = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            m.configure(f, null, null, 0);
            m.start();
            float[] out = new float[60 * SR];
            int n = 0, ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT), sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), enc = 2;
            double pos = 0, sum = 0;
            int in = 0;
            boolean fed = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long until = System.currentTimeMillis() + 20000;
            while (n < out.length && System.currentTimeMillis() < until) {
                if (!fed) {
                    int i = m.dequeueInputBuffer(5000);
                    if (i >= 0) {
                        int k = x.readSampleData(m.getInputBuffer(i), 0);
                        if (k < 0) { m.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true; }
                        else { m.queueInputBuffer(i, 0, k, x.getSampleTime(), 0); x.advance(); }
                    }
                }
                int o = m.dequeueOutputBuffer(info, 5000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat g = m.getOutputFormat();
                    ch = g.getInteger(MediaFormat.KEY_CHANNEL_COUNT); sr = g.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (g.containsKey("pcm-encoding")) enc = g.getInteger("pcm-encoding");
                } else if (o >= 0) {
                    ByteBuffer b = m.getOutputBuffer(o).order(ByteOrder.LITTLE_ENDIAN);
                    b.position(info.offset); b.limit(info.offset + info.size);
                    int size = enc == 4 ? 4 : 2;
                    double step = (double) SR / sr;
                    while (b.remaining() >= size * ch && n < out.length) {
                        double v = 0;
                        for (int i = 0; i < ch; i++) v += enc == 4 ? b.getFloat() : b.getShort() / 32768.0;
                        sum += v / ch; in++; pos += step;                 // 묶어서 평균 내며 11kHz로 줄인다
                        if (pos >= 1) { out[n++] = (float) (sum / in); sum = 0; in = 0; pos -= 1; }
                    }
                    m.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
            return n < 10 * SR ? null : Tempo.of(out, n, SR);
        } finally {
            if (m != null) m.release();
            x.release();
        }
    }
}
