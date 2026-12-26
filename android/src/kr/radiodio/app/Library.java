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
    private static Map<String, Long> played;
    private static long scanned;

    static boolean allowed(Context c) { return c.checkSelfPermission(ALLOW) == PackageManager.PERMISSION_GRANTED; }

    static Uri uri(Song s) { return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, s.id); }

    static synchronized List<Song> songs(Context c) {
        if (!allowed(c)) return new ArrayList<Song>();
        if (songs.isEmpty() || System.currentTimeMillis() - scanned > 10 * 60000L) scan(c);
        return new ArrayList<Song>(songs);
    }

    /** 화면에서 자주 부르므로 기다리지 않는다 */
    static int[] count() { List<Song> a = songs; int n = 0; for (Song s : a) if (s.bpm != 0) n++; return new int[]{n, a.size()}; }

    private static void scan(Context c) {
        long t0 = System.currentTimeMillis();
        Map<String, String[]> known = new HashMap<String, String[]>();
        for (String l : lines(new File(c.getFilesDir(), "tracks.tsv"))) { String[] a = l.split("\t"); if (a.length == 5) known.put(a[0], a); }
        List<Song> out = new ArrayList<Song>();
        Cursor q = null;
        try {
            q = c.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, new String[]{"_id", "_data", "title", "artist", "duration", "_size"}, "is_music != 0", null, null);
            while (q != null && q.moveToNext()) {
                Song s = new Song();
                s.id = q.getLong(0); s.path = q.getString(1); s.sec = q.getLong(4) / 1000.0; s.size = q.getLong(5);
                if (s.path == null || s.sec < 45 || s.sec > 720 || s.path.contains("/Recordings/") || s.path.contains("/Ringtones/")) continue;
                String[] n = Names.of(s.path, q.getString(2), q.getString(3));
                s.title = n[0]; s.artist = n[1];
                String[] k = known.get(s.path);
                if (k != null && k[1].equals("" + s.size)) try {
                    s.bpm = Integer.parseInt(k[2]); s.rms = Double.parseDouble(k[3]); s.density = Double.parseDouble(k[4]);
                } catch (NumberFormatException ignored) { s.bpm = 0; }
                out.add(s);
            }
        } catch (RuntimeException e) { Rec.add("곡 목록을 못 읽음: " + e); }
        finally { if (q != null) q.close(); }
        songs = out; scanned = System.currentTimeMillis();
        int[] n = count();
        Rec.add("곡 " + n[1] + "개(잰 곡 " + n[0] + ") 목록 " + (scanned - t0) + "ms");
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

    static synchronized Map<String, Long> played(Context c) {
        if (played == null) {
            played = new HashMap<String, Long>();
            for (String l : lines(new File(c.getFilesDir(), "played.tsv"))) try { String[] a = l.split("\t"); played.put(a[0], Long.parseLong(a[1])); } catch (RuntimeException ignored) { }
        }
        return new HashMap<String, Long>(played);
    }

    static synchronized void markPlayed(Context c, Song s) {
        played(c);
        played.put(s.path, System.currentTimeMillis());
        append(c, "played.tsv", s.path.replace('\t', ' ') + "\t" + System.currentTimeMillis());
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
        append(c, "tracks.tsv", s.path.replace('\t', ' ') + "\t" + s.size + "\t" + s.bpm + "\t" + s.rms + "\t" + s.density);
    }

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
