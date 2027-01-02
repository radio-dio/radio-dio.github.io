package kr.radiodio.app;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 방송을 트는 서비스. 화면이 꺼지거나 앱을 닫아도 이어진다 */
public final class Radio extends Service {
    static final String PLAY = "play", TOGGLE = "toggle", NEXT = "next", PREV = "prev", IDLE = "idle", TAP = "tap";

    interface Ui { void changed(); }

    static Radio me;
    static Ui ui;
    /** 시작하지 못한 까닭. 화면이 읽고 지운다 */
    static String trouble = "";
    /** 잠들기 타이머(분). 방송이 나오는 동안에만 간다 */
    static int sleepMin;
    static long sleepAt;

    static void sleep(int min) { sleepMin = min; sleepAt = 0; if (me != null) me.volume(); }

    /** 소리 하나. 둘을 번갈아 쓰며 겹쳐 넘긴다 */
    private static final class Deck { MediaPlayer mp; int i, quiet, fade; boolean done; long over; }

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor(), fetcher = Executors.newSingleThreadExecutor();
    private MediaSession session;
    private AudioManager am;
    private PowerManager.WakeLock lock;
    private Deck cur, nxt, tail;
    private volatile int token;
    private int fails, beat, kept, seekAt = -1, seekMs;
    /** 남은 순서를 하나도 열 수 없음 */
    private boolean dry, dryNow, studying, studyingNow;
    private String told;
    private boolean ducked, resumeAfter, counted;
    private volatile boolean gone;
    private long began, pausedAt;

    String ch = "night", state = "";
    Show show;
    Plan plan;
    int at = -1;
    volatile boolean playing;
    boolean loading;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        Rec.init(this);
        ch = Station.channel(this);                           // 위젯과 알림이 처음부터 고른 채널로 보이게
        me = this;
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        lock = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "radiodio:air");
        lock.setReferenceCounted(false);
        session = new MediaSession(this, "RADIODIO");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { pause("단추"); }
            @Override public void onStop() { pause("단추"); }
            @Override public void onSkipToNext() { skip(1); }
            @Override public void onSkipToPrevious() { back(); }
        }, h);
        IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(outside, f);
    }

    private final BroadcastReceiver outside = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Intent.ACTION_SCREEN_OFF.equals(a)) Rec.add("화면 꺼짐");
        else if (Intent.ACTION_SCREEN_ON.equals(a)) Rec.add("화면 켜짐" + (playing ? " · 재생 중 " + (at + 1) + "번 " + pos() / 1000 + "초" : ""));
        else if (playing) pause("이어폰 빠짐");
    } };

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        try { Compat.foreground(this, Notes.AIR, note()); } catch (RuntimeException e) { Rec.add("앞에 서지 못함: " + e.getMessage()); }
        if (IDLE.equals(a)) { idle(); return START_NOT_STICKY; }
        if (PLAY.equals(a)) begin(i.getStringExtra("ch"), i.getIntExtra("at", -1));
        else if (loading) { }
        else if (plan == null && TAP.equals(a)) { Rec.add("위젯에서 재생"); tap(); }
        else if (plan == null) end("남은 방송 없음");
        else if (TOGGLE.equals(a) || TAP.equals(a)) { if (playing) pause("단추"); else resume(); }
        else if (NEXT.equals(a)) skip(1);
        else if (PREV.equals(a)) back();
        return START_NOT_STICKY;
    }

    /** 위젯의 다이얼. 앱을 열지 않았으니 새 회와 듣던 자리를 여기서 본다 */
    private void tap() {
        String c = Station.channel(this);
        if (Station.recent(c)) { begin(c, -1); return; }
        reset(c);
        prepareShow(-1, 0);
    }

    private void begin(String c, final int start) {
        reset(c);
        final int t = token;
        final Station.Ready r = Station.peek(c);
        if (r != null && r.plan != null && !r.plan.items.isEmpty()) loader.execute(new Runnable() { @Override public void run() {
            try { Station.fresh(Radio.this, ch, r, start); } catch (RuntimeException e) { Rec.add("곡을 바꾸지 못함: " + e); }
            h.post(new Runnable() { @Override public void run() { if (t == token && !gone) take(r, start); } });
        } });
        else prepareShow(start, 0);
    }

    private void reset(String c) {
        token++;
        h.removeCallbacks(tick);
        free(cur); free(nxt); free(tail);
        cur = nxt = tail = null;
        plan = null; show = null; at = -1; playing = false; fails = 0;
        ch = c;                                               // say()가 화면과 위젯을 그리기 전에
        loading = true; trouble = "";
        lock.acquire(150 * 60000L);
        say("방송을 준비하고 있어요");
    }

    private void prepareShow(final int start, final int turn) {
        final int t = token;
        loader.execute(new Runnable() { @Override public void run() {
            Station.Ready r = null; String why = null;
            try { r = Station.load(Radio.this, ch); } catch (Exception e) { why = String.valueOf(e.getMessage()); }
            final Station.Ready got = r; final String no = why;
            h.post(new Runnable() { @Override public void run() {
                if (t != token || gone) return;
                boolean empty = got != null && !ch.equals("now") && got.show.voiced() == 0;
                if (got != null && !empty && !got.plan.items.isEmpty()) { take(got, start); return; }
                Station.Ready old = got == null ? Station.peek(ch) : null;            // 인터넷이 끊겼어도 전에 짠 순서가 있으면 그것으로
                if (old != null && old.plan != null && !old.plan.items.isEmpty()) { Rec.add("새로 부르지 못함(" + no + ") · 전에 짠 순서로"); take(old, start); return; }
                String w = got == null ? "불러오지 못함(" + no + ")"  : empty ? "목소리가 아직 없음" : "틀 것이 없음";
                Rec.add(w + " · " + (turn + 1) + "번째");
                if (turn < 2) {
                    h.postDelayed(new Runnable() { @Override public void run() { if (t == token && !gone) prepareShow(start, turn + 1); } }, 3000);
                    return;
                }
                trouble = got != null && !got.plan.note.isEmpty() ? got.plan.note : empty ? "목소리가 아직 만들어지지 않았어요. 조금 뒤에 다시 눌러 주세요." : "방송을 불러오지 못했어요. 인터넷 연결을 확인해 주세요.";
                end(w);
            } });
        } });
    }

    private void take(Station.Ready r, int start) {
        show = r.show; plan = r.plan;
        began = System.currentTimeMillis();
        int f = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        int n = 0;
        for (Plan.Item x : plan.items) if (x.kind == Plan.SONG) n++;
        Rec.add("방송 시작 " + ch + " " + show.date + " · 순서 " + plan.items.size() + ", 곡 " + n + (plan.shortOfSongs ? "(모자람)" : "") + ", 이야기 " + show.voiced() + "/" + show.talks.size()
            + " · 음악 허용 " + (Library.allowed(this) ? "됨" : "안 됨") + " · 소리 차례 " + (f == AudioManager.AUDIOFOCUS_REQUEST_GRANTED ? "받음" : "거절됨") + " · 음량 " + am.getStreamVolume(AudioManager.STREAM_MUSIC) + "/" + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        session.setActive(true);
        study();
        final Plan s = plan;
        fetcher.execute(new Runnable() { @Override public void run() {        // 목소리를 미리 받아 두어 도중에 인터넷이 끊겨도 이어지게
            for (Plan.Item k : s.items) if (k.kind == Plan.TALK && s == plan && !gone) try { Net.voice(Radio.this, k.talk.url); } catch (Exception e) { Rec.add("목소리 미리 받기 실패: " + e.getMessage()); }
        } });
        int to = start >= 0 ? start : Math.max(0, r.resume);
        if (r.resume >= 0 && to == r.resume && r.ms > 0) { seekAt = to; seekMs = r.ms; }
        if (r.resume >= 0) Rec.add("듣던 자리 " + (r.resume + 1) + "번 " + r.ms / 1000 + "초" + (to == r.resume ? "부터 이음" : "가 있었지만 고른 곳부터"));
        r.resume = -1; r.ms = 0;
        go(Math.max(0, Math.min(to, plan.items.size() - 1)), false);
    }

    /* ---------- 틀기 ---------- */
    private Deck open(int i) throws Exception {
        Plan.Item x = plan.items.get(i);
        MediaPlayer m = new MediaPlayer();
        try {
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(x.kind == Plan.TALK ? AudioAttributes.CONTENT_TYPE_SPEECH : AudioAttributes.CONTENT_TYPE_MUSIC).build());
            m.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            if (x.kind == Plan.TALK) m.setDataSource(Net.voice(this, x.talk.url).getPath());
            else if (x.kind == Plan.SONG) m.setDataSource(this, Library.uri(x.song));
            else {
                boolean night = ch.equals("night");
                AssetFileDescriptor a = getResources().openRawResourceFd(x.open ? (night ? R.raw.night_open : R.raw.drive_open) : (night ? R.raw.night_close : R.raw.drive_close));
                m.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
                a.close();
            }
            m.prepare();
        } catch (Exception e) { m.release(); throw e; }
        final Deck d = new Deck();
        d.mp = m; d.i = i;
        if (x.kind == Plan.TALK && i + 1 < plan.items.size() && Plan.rest(ch, x, plan.items.get(i + 1)) != null) d.quiet = Hush.ms(Net.voice(this, x.talk.url).getPath(), m.getDuration() / 1000.0);
        m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer p) { h.post(new Runnable() { @Override public void run() { finished(d); } }); } });
        m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer p, final int a, final int b) {
            h.post(new Runnable() { @Override public void run() { Rec.add("재생 오류 " + (d.i + 1) + "번 " + a + "/" + b); if (d == cur) { d.done = true; skip(1); } else if (d == nxt) { free(nxt); nxt = null; } } });
            return true;
        } });
        return d;
    }

    private void load(final int i, final boolean now) {
        if (plan == null) return;
        if (i >= plan.items.size()) { beyond(now); return; }
        final int t = token;
        loader.execute(new Runnable() { @Override public void run() {
            if (t != token) return;
            Deck d = null; String why = null;
            for (int k = 0; k < 3 && d == null && t == token; k++) try { d = open(i); } catch (Exception e) {
                why = e.getClass().getSimpleName() + " " + e.getMessage();
                if (plan == null || plan.items.get(i).kind != Plan.TALK) break;
                try { Thread.sleep(3000); } catch (InterruptedException x) { break; }
            }
            final Deck got = d; final String no = why;
            h.post(new Runnable() { @Override public void run() {
                if (t != token || gone) { free(got); return; }
                if (got == null) {
                    Rec.add((i + 1) + "번을 열지 못함: " + no);
                    if (++fails > 6) { end("여러 순서를 잇달아 열지 못함"); return; }
                    if (i + 1 >= plan.items.size()) { if (beyond(now)) return; if (now || cur == null || cur.done) end("끝"); else dry = true; return; }
                    load(i + 1, now);
                    return;
                }
                fails = 0;
                if (now || cur == null) start(got, false);
                else { free(nxt); nxt = got; if (cur.done && playing) follow(); }
            } });
        } });
    }

    /** Now에서 붙여 둔 곡의 끝을 넘었다(마지막 곡으로 바로 옮겼을 때). 더 붙인 뒤 이어서 불러온다 */
    private boolean beyond(boolean now) {
        if (plan.scene == null) return false;
        dry = true; dryNow = now;
        more();
        return true;
    }

    /** 앞 순서가 다 끝난 뒤 다음으로. 이야기 뒤의 곡이면 말이 끝난 때부터 세어 쉬었다가 */
    private void follow() {
        h.removeCallbacks(rested);
        if (nxt == null || cur == null) return;
        int[] r = rest();
        long wait = r == null ? 0 : cur.over - cur.quiet + r[0] - android.os.SystemClock.elapsedRealtime();
        if (wait > 0) h.postDelayed(rested, wait); else rested.run();
    }

    private final Runnable rested = new Runnable() { @Override public void run() {
        if (!playing || nxt == null) return;
        int[] r = rest();
        if (r != null) nxt.fade = r[1];
        go(nxt.i, r != null);
    } };

    private int[] rest() { return plan == null || cur == null || nxt == null ? null : Plan.rest(ch, plan.items.get(cur.i), plan.items.get(nxt.i)); }

    void go(int i, boolean cross) {
        if (plan == null) return;
        h.removeCallbacks(rested);
        if (i >= plan.items.size()) { end("끝"); return; }
        if (nxt != null && nxt.i == i) { Deck d = nxt; nxt = null; start(d, cross); return; }
        token++; dry = dryNow = false;
        h.removeCallbacks(tick);
        free(nxt); nxt = null; free(tail); tail = null; free(cur); cur = null;
        at = i; loading = true; playing = false;
        say("");
        load(i, true);
    }

    private void start(Deck d, boolean cross) {
        free(tail); tail = null;
        if (cross && cur != null && !cur.done) tail = cur; else free(cur);
        cur = d; at = d.i; loading = false; playing = true; counted = false; pausedAt = 0;
        dry = dryNow = false;
        if (seekAt == at) try { if (seekMs < d.mp.getDuration() - 3000) d.mp.seekTo(seekMs); } catch (IllegalStateException ignored) { }
        seekAt = -1;
        volume();
        try { d.mp.start(); } catch (IllegalStateException e) { Rec.add("시작하지 못함 " + (at + 1) + "번"); d.done = true; go(at + 1, false); return; }
        if (!lock.isHeld()) lock.acquire(150 * 60000L);
        Rec.add((at + 1) + "/" + plan.items.size() + " 재생" + (d.fade > 0 ? " · 쉬고 차오름" : cross ? " · 겹침" : ""));
        say(""); keep();
        h.removeCallbacks(tick); h.post(tick);
        load(at + 1, false);
        more();
    }

    private final Runnable tick = new Runnable() { @Override public void run() {
        if (!playing || cur == null || plan == null) return;
        int p = pos(), d = dur();
        long clock = android.os.SystemClock.elapsedRealtime();
        if (sleepMin > 0 && sleepAt == 0) sleepAt = clock + sleepMin * 60000L;
        if (sleepMin > 0 && clock >= sleepAt) { sleepMin = 0; sleepAt = 0; pause("잠들기 타이머"); return; }
        if (p > 3000 && !counted) { counted = true; Plan.Item x = plan.items.get(at); if (x.kind == Plan.SONG) mark(x.song); }
        Plan.Item y = plan.items.get(at);
        if (y.kind == Plan.TALK && y.talk.read && d > 0 && p > d * 0.8 && !y.talk.key.equals(told)) { told = y.talk.key; Station.markHeard(this2(), told); }
        volume();
        int[] r = rest();
        long left = r == null || cur.done || d <= 0 ? Long.MAX_VALUE : d - cur.quiet + r[0] - p;      // 파일 끝의 빈 소리가 쉬는 길이보다 길면 그 안에서 시작한다
        if (left <= 0) { rested.run(); return; }
        if (r == null && d > 0 && nxt != null && nxt.i > at && d - p <= Plan.lead(ch, plan.items.get(at), plan.items.get(nxt.i)) * 1000 && d - p > 0) { go(nxt.i, true); return; }
        boolean rising = cur.fade > 0 && p < cur.fade;
        if (!rising) { if (ui != null && ++beat % 5 == 0) ui.changed(); if (++kept >= 25) keep(); }
        h.postDelayed(this, rising ? 40 : Math.min(200, left));
    } };

    /** 듣던 자리를 남긴다. 틀 때, 멈출 때, 그리고 나오는 동안 5초마다 */
    private void keep() { kept = 0; if (plan != null && show != null && cur != null && at >= 0) Station.save(this2(), ch, show, plan, spot(), seekAt == at ? seekMs : cur.done ? 0 : pos()); }

    /** 이어 들을 순서. 다 끝나고 쉬는 동안이면 다음 것 */
    private int spot() { return cur != null && cur.done ? Math.min(at + 1, plan.items.size() - 1) : at; }

    private Radio this2() { return this; }

    /** Now: 끝나 가면 뒤에 더 붙이고, 날씨가 바뀌었으면 그 뒤를 새로 고른다 */
    private void more() {
        final Plan p = plan;
        if (p == null || p.scene == null || studyingNow) return;
        final boolean sky = p.scene.equals("weather");
        if (!sky && !dry && p.items.size() - 1 - at >= 6) return;
        studyingNow = true;
        fetcher.execute(new Runnable() { @Override public void run() {
            if (sky) Weather.refresh(Radio.this);
            Library.songs(Radio.this);
            h.post(new Runnable() { @Override public void run() {
                studyingNow = false;
                if (gone) return;
                if (p != plan) { more(); return; }                      // 그 사이 새로 짠 순서
                boolean turned = sky && Weather.sky != null && !Weather.sky.equals(p.sky);
                if (turned) while (p.items.size() > Math.max(at + 2, nxt == null ? 0 : nxt.i + 1)) p.items.remove(p.items.size() - 1);
                if (turned && !p.items.isEmpty()) p.songs = p.items.get(p.items.size() - 1).no;
                int n = p.items.size();
                if (dry || n - 1 - at < 6) Station.more(Radio.this, p, 10);
                if (dry) {
                    boolean first = dryNow;
                    if (p.items.size() > n) { dry = dryNow = false; load(n, first); }
                    else if (first || cur == null || cur.done && playing) { end("끝"); return; }
                }
                if (ui != null) ui.changed();
            } });
        } });
    }

    private void mark(final Song s) { final String c = ch; fetcher.execute(new Runnable() { @Override public void run() { Library.markPlayed(Radio.this, s, c); } }); }

    /** Now의 Easy(옛 이름 Sleep, 열쇠는 sleep)는 타이머를 켰을 때만, 남은 시간에 맞춰 40%까지 천천히 작아진다 */
    private float gain(Plan.Item x) {
        if (plan.scene == null || x.kind != Plan.SONG || !x.slow) return Plan.gain(x);
        float g = Plan.gain(x) / Plan.fall(x);
        return sleepMin > 0 && sleepAt > 0 ? g * (0.4f + 0.6f * Math.max(0, Math.min(1, (sleepAt - android.os.SystemClock.elapsedRealtime()) / (sleepMin * 60000f)))) : g;
    }

    private void volume() {
        if (cur == null || plan == null) return;
        Plan.Item x = plan.items.get(cur.i);
        float v = gain(x) * (ducked ? 0.3f : 1);
        if (x.kind == Plan.SONG && tail != null && cur.fade == 0 && plan.items.get(tail.i).kind == Plan.TALK) v *= 0.3f;
        if (cur.fade > 0) v *= Math.min(1, pos() / (float) cur.fade);
        if (sleepAt > 0) v *= Math.max(0, Math.min(1, (sleepAt - android.os.SystemClock.elapsedRealtime()) / 30000f));
        if (x.last) { double d = dur() / 1000.0, f = Math.min(25, d * 0.4), left = d - pos() / 1000.0; if (d > 0 && left < f) v *= Math.max(0, left / f); }
        try { cur.mp.setVolume(v, v); if (tail != null) { float w = gain(plan.items.get(tail.i)) * (ducked ? 0.3f : 1); tail.mp.setVolume(w, w); } } catch (IllegalStateException ignored) { }
    }

    private void finished(Deck d) {
        d.done = true; d.over = android.os.SystemClock.elapsedRealtime();
        if (d == tail) { free(tail); tail = null; volume(); return; }
        if (d != cur || !playing) return;
        if (nxt != null) follow();
        else if ((dry || at + 1 >= plan.items.size()) && !(plan.scene != null && studyingNow)) end("끝");
        else { loading = true; say("다음 순서를 불러오고 있어요"); Rec.add("다음 순서를 기다림"); }     // load()가 끝나면 이어 튼다
    }

    private static void free(Deck d) { if (d != null) try { d.mp.release(); } catch (RuntimeException ignored) { } }

    int pos() { try { return cur == null ? 0 : cur.mp.getCurrentPosition(); } catch (IllegalStateException e) { return 0; } }
    int dur() { try { return cur == null ? 0 : cur.mp.getDuration(); } catch (IllegalStateException e) { return 0; } }

    /* ---------- 단추 ---------- */
    void skip(int n) { if (plan != null) { fails = 0; go(at + n, false); } }

    void back() {
        if (plan == null) return;
        if (cur != null && !cur.done && (pos() > 5000 || at == 0)) { cur.mp.seekTo(0); if (!playing) resume(); } else go(cur != null && cur.done ? at : Math.max(0, at - 1), false);
    }

    void pause(String why) {
        if (!playing || cur == null) return;
        playing = false;
        h.removeCallbacks(tick); h.removeCallbacks(rested);
        try { if (!cur.done) cur.mp.pause(); } catch (IllegalStateException ignored) { }
        free(tail); tail = null;
        pausedAt = System.currentTimeMillis();
        keep();
        Rec.add("멈춤(" + why + ") " + (at + 1) + "번 " + pos() / 1000 + "초");
        rest(true);
        lock.release();
        say("");
    }

    /** 한 시간 멈춰 있으면 닫는다. 폰이 자는 동안에도 되도록 알람으로 */
    private void rest(boolean on) {
        android.app.AlarmManager a = (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
        android.app.PendingIntent p = android.app.PendingIntent.getService(this, 0, new Intent(this, Radio.class).setAction(IDLE), android.app.PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
        a.cancel(p);
        if (on) a.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 60 * 60000L, p);
    }

    private void idle() {
        if (plan == null && !loading) end("남은 방송 없음");
        else if (!playing && !loading && pausedAt > 0) end("오래 멈춰 있어 닫음");
    }

    /** 방송이 나가는 동안 새 곡을 한 곡씩 천천히 잰다 */
    private void study() {
        if (studying) return;
        studying = true;
        new Thread() { @Override public void run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            int n = 0;
            for (Song s : Library.todo(Radio.this)) {
                try { while (!gone && !playing) Thread.sleep(3000); if (gone) break; Thread.sleep(400); } catch (InterruptedException e) { break; }
                if (s.bpm == 0) { Library.measure(Radio.this, s); n++; }
            }
            int[] c = Library.count();
            Rec.add("방송 중에 잰 곡 " + n + "개 · 모두 " + c[0] + "/" + c[1]);
        } }.start();
    }

    void resume() {
        if (playing || cur == null) return;
        resumeAfter = false; pausedAt = 0; rest(false);
        am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        lock.acquire(150 * 60000L);
        playing = true;
        if (cur.done) { if (nxt != null) rested.run(); return; }           // 곡이 나오기 전 쉬는 동안에 멈췄던 것
        try { cur.mp.start(); } catch (IllegalStateException e) { go(at, false); return; }
        Rec.add("다시 재생");
        say("");
        h.removeCallbacks(tick); h.post(tick);
    }

    private final AudioManager.OnAudioFocusChangeListener focus = new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) {
        if (c == AudioManager.AUDIOFOCUS_GAIN) { ducked = false; volume(); if (resumeAfter && !playing) resume(); resumeAfter = false; }
        else if (c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) { ducked = true; volume(); }
        else if (playing) { boolean back = c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT; pause(back ? "통화나 알림 소리" : "다른 앱의 소리"); resumeAfter = back; }
        else if (c == AudioManager.AUDIOFOCUS_LOSS) resumeAfter = false;
    } };

    void end(String why) {
        if (gone) return;
        if (why.equals("끝") || why.equals("하는 일 바꿈") || why.equals("다른 회를 고름")) Station.forget(this, ch);
        else if (plan != null && show != null && at >= 0) Station.hold(this, ch, show, plan, spot(), cur == null && seekAt == at ? seekMs : cur != null && cur.i == at && !cur.done ? pos() : 0);     // 이어 틀기 전에 닫혀도 듣던 자리는 그대로
        gone = true;
        Rec.add("방송 끝(" + why + ")" + (began > 0 ? " · " + (System.currentTimeMillis() - began) / 60000 + "분" : ""));
        stopForeground(true);
        stopSelf();
        if (me == this) me = null;
        Widget.draw(this, false);
        if (ui != null) ui.changed();
    }

    /** 화면, 알림, 잠금 화면을 지금 상태로 */
    private void say(String s) {
        state = s;
        Plan.Item x = plan == null || at < 0 ? null : plan.items.get(at);
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, x == null ? "RADIODIO" : x.label())
            .putString(MediaMetadata.METADATA_KEY_ARTIST, x != null && x.kind == Plan.SONG && !x.song.artist.isEmpty() ? x.song.artist : "RADIODIO").build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(playing ? PlaybackState.STATE_PLAYING : loading ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, playing ? 1 : 0).build());
        ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(Notes.AIR, note());
        Widget.draw(this, false);
        if (ui != null) ui.changed();
    }

    private android.app.Notification note() {
        Plan.Item x = plan == null || at < 0 ? null : plan.items.get(at);
        String name = ch.equals("space") ? "Lit" : Character.toUpperCase(ch.charAt(0)) + ch.substring(1);
        return Notes.air(this, ch, x == null ? "RADIODIO " + name : x.label(), x == null ? "방송을 준비하고 있어요" : x.kind == Plan.SONG ? x.song.artist : name + " · " + show.corner, playing, session);
    }

    @Override public void onDestroy() {
        if (!gone && playing) keep();
        gone = true; token++;
        if (me == this) me = null;
        h.removeCallbacksAndMessages(null);
        try { unregisterReceiver(outside); } catch (RuntimeException ignored) { }
        am.abandonAudioFocus(focus);
        rest(false);
        free(cur); free(nxt); free(tail);
        session.release();
        if (lock.isHeld()) lock.release();
        loader.shutdownNow(); fetcher.shutdownNow();
        Widget.draw(this, false);
        if (ui != null) ui.changed();
    }
}
