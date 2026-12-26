package kr.radiodio.app;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Process;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity implements Radio.Ui {
    private static final int INK = 0xffefe8e1, MUTE = 0xffa7adc3, MOON = 0xfff6ead2, LINE = 0xff2c385c;
    private static final String NOTE = "android.permission.POST_NOTIFICATIONS";
    private final Handler h = new Handler();
    private Typeface body, bold, flag;
    private TextView lamp, sub, label, head, artist, allow, counts;
    private Prose text, state;
    private TextView[] chs, tempos, lens;
    private View bar;
    private ImageView play;
    private ScrollView scroll;
    private Dial dial;
    private LinearLayout progress;
    private String ch, shown = "", trouble = "";
    private boolean front, loading;
    private int startAt;
    private volatile int run;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Rec.init(this);
        ch = Station.channel(this);
        body = Typeface.createFromAsset(getAssets(), "body.otf");
        bold = Typeface.createFromAsset(getAssets(), "bold.otf");
        flag = Typeface.createFromAsset(getAssets(), "flag.ttf");
        getWindow().setStatusBarColor(0xff0d1222); getWindow().setNavigationBarColor(0xff0d1222);
        build();
        if (b == null) intent(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); intent(i); }

    private void intent(Intent i) {
        if (Intent.ACTION_SEND.equals(i.getAction())) { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); i.setAction(null); if (u != null) receive(u); return; }
        String c = i.getStringExtra("ch");
        if (c == null) return;
        if (!c.equals(ch)) { ch = c; startAt = 0; Station.prefs(this).edit().putString("ch", c).apply(); }
        i.removeExtra("ch");
    }

    @Override protected void onResume() {
        super.onResume();
        front = true; Radio.ui = this;
        if (Radio.me != null && Radio.me.plan != null) ch = Radio.me.ch;
        boolean m = Library.allowed(this), n = checkSelfPermission(NOTE) == PackageManager.PERMISSION_GRANTED;
        boolean asked = Station.prefs(this).getBoolean("asked", false);
        Rec.add("앱 엶 · 음악 허용 " + (m ? "됨" : "안 됨") + " · 알림 허용 " + (n ? "됨" : "안 됨"));
        if ((!m || !n) && !asked) { Station.prefs(this).edit().putBoolean("asked", true).apply(); requestPermissions(new String[]{Library.ALLOW, NOTE}, 1); }
        load(); changed(); measure(); tag();
    }

    @Override protected void onPause() { super.onPause(); front = false; run++; if (Radio.ui == this) Radio.ui = null; }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { for (int i = 0; i < p.length; i++) Rec.add(p[i].substring(p[i].lastIndexOf('.') + 1) + (r[i] == 0 ? " 허용" : " 거절")); load(); measure(); tag(); }

    /* ---------- 뒤에서 하는 일 ---------- */
    private void load() {
        final String c = ch;
        loading = true; trouble = "";
        new Thread() { @Override public void run() {
            String no = "";
            try { Station.load(MainActivity.this, c); } catch (Exception e) { no = "방송을 불러오지 못했어요. 인터넷 연결을 확인해 주세요."; Rec.add("불러오지 못함: " + e.getMessage()); }
            final String w = no;
            h.post(new Runnable() { @Override public void run() { if (c.equals(ch)) { loading = false; trouble = w; changed(); } } });
        } }.start();
        changed();
    }

    private void replan() {
        startAt = 0;
        final String c = ch;
        new Thread() { @Override public void run() { Station.again(MainActivity.this, c); h.post(new Runnable() { @Override public void run() { changed(); } }); } }.start();
        changed();
    }

    /** 앱이 앞에 있고 방송 중이 아닐 때만 새 곡의 빠르기를 잰다 */
    private void measure() {
        final int me = ++run;
        if (!Library.allowed(this)) return;
        new Thread() { @Override public void run() {
            final List<Song> todo = Library.todo(MainActivity.this);
            if (todo.isEmpty()) return;
            final int[] next = {0};
            for (int k = 0; k < 3; k++) new Thread() { @Override public void run() {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                while (me == run) {
                    Radio r = Radio.me;
                    if (r != null && (r.playing || r.loading)) { try { Thread.sleep(3000); } catch (InterruptedException e) { return; } continue; }
                    Song s; final int n;
                    synchronized (next) { if (next[0] >= todo.size()) return; n = ++next[0]; s = todo.get(n - 1); }
                    Library.measure(MainActivity.this, s);
                    if (n % 10 == 0 || n == todo.size()) h.post(new Runnable() { @Override public void run() {
                        if (me != run) return;
                        Station.Ready p = Station.peek(ch);
                        if (p != null && (p.plan.shortOfSongs || n == todo.size()) && Radio.me == null && startAt == 0) replan(); else changed();
                    } });
                }
            } }.start();
        } }.start();
    }

    /** 지금 라디오가 보낸 곡 값을 받는다 */
    private void receive(final Uri u) {
        tell("곡 값을 받고 있어요");
        new Thread() { @Override public void run() {
            String w;
            try {
                java.io.InputStream in = getContentResolver().openInputStream(u);
                byte[] b;
                try { b = Net.read(in); } finally { in.close(); }
                int[] n = !Library.allowed(MainActivity.this) ? new int[]{0, 0, 0} : Library.take(MainActivity.this, new String(b, "UTF-8"));
                w = n == null ? "라디오에서 보낸 파일이 아니에요" : !Library.allowed(MainActivity.this) ? "먼저 음악을 허용해 주세요" : n[0] == 0 ? "맞는 곡을 찾지 못했어요" : "받았어요. 빠르기 " + nn(n[1]) + "곡, 분위기 " + nn(n[2]) + "곡";
                Station.again(MainActivity.this, ch);
            } catch (Exception e) { w = "받지 못했어요"; Rec.add("곡 값을 받지 못함: " + e); }
            final String t = w;
            h.post(new Runnable() { @Override public void run() { startAt = 0; tell(t); measure(); } });
        } }.start();
    }

    private void tag() {
        final String key = Station.prefs(this).getString("key", "");
        if (key.isEmpty() || !Library.allowed(this)) return;
        new Thread() { @Override public void run() {
            Library.tag(getApplicationContext(), key);
            h.post(new Runnable() { @Override public void run() { if (Radio.me == null && startAt == 0) replan(); else changed(); } });
        } }.start();
        h.postDelayed(new Runnable() { @Override public void run() { changed(); if (front && Library.tagging()) h.postDelayed(this, 3000); } }, 1500);
    }

    private static String nn(int n) { return String.format(Locale.US, "%,d", n); }

    private void tell(final String s) {
        trouble = s; changed();
        h.postDelayed(new Runnable() { @Override public void run() { if (s.equals(trouble)) { trouble = ""; changed(); } } }, 8000);
    }

    private String countText() {
        int[] n = Library.count();
        String t = Library.tagTrouble;
        return "곡 " + nn(n[1]) + "\n빠르기 " + nn(n[0]) + "\n분위기 " + nn(Library.moods()) + (Library.tagging() ? " · 살피는 중" : "") + (t.isEmpty() ? "" : "\n" + t);
    }

    /** Music: 곡 읽은 정도, 지금 라디오에서 가져오기, 제미나이 키 */
    private void music() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL); b.setBackground(box(0xff18213d, 20, LINE)); b.setPadding(dp(20), dp(20), dp(20), dp(16));
        b.addView(text("Music", 21, INK, bold));
        counts = text(countText(), 15, INK, body); counts.setLineSpacing(0, 1.5f); counts.setPadding(0, dp(12), 0, dp(14)); b.addView(counts);
        TextView bring = text("지금 라디오에서 가져오기", 15, 0xff14202a, bold);
        bring.setGravity(Gravity.CENTER); bring.setMinHeight(dp(48)); bring.setBackground(box(rose(), 24, 0));
        bring.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            d.dismiss();
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Show.SITE + "send/"))); } catch (RuntimeException e) { tell("크롬을 열지 못했어요"); }
        } });
        b.addView(bring, new LinearLayout.LayoutParams(-1, -2));
        TextView kt = text("Gemini key", 13, MUTE, bold); kt.setPadding(0, dp(18), 0, dp(6)); b.addView(kt);
        final EditText k = new EditText(this);
        k.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        k.setTextSize(15); k.setTextColor(INK); k.setHintTextColor(MUTE); k.setHint("새 곡의 분위기를 물을 때만 써요"); k.setSingleLine();
        k.setText(Station.prefs(this).getString("key", ""));
        k.setBackground(box(0xff0f1630, 12, LINE)); k.setPadding(dp(12), 0, dp(12), 0); k.setMinHeight(dp(48)); k.setContentDescription("제미나이 키");
        b.addView(k, new LinearLayout.LayoutParams(-1, -2));
        TextView close = text("Close", 14, MOON, bold); close.setGravity(Gravity.CENTER); close.setMinHeight(dp(48));
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        b.addView(close, new LinearLayout.LayoutParams(-1, -2));
        d.setContentView(b);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface x) {
            counts = null;
            String s = k.getText().toString().replaceAll("\\s", "");
            boolean fresh = !s.equals(Station.prefs(MainActivity.this).getString("key", ""));
            Station.prefs(MainActivity.this).edit().putString("key", s).apply();
            if (fresh) tag();
        } });
        d.show();
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        d.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(36), -2);
    }

    /* ---------- 단추 ---------- */
    private void play(int at) {
        startAt = 0;
        Compat.startService(this, new Intent(this, Radio.class).setAction(Radio.PLAY).putExtra("ch", ch).putExtra("at", at));
    }

    private boolean mine() { return Radio.me != null && Radio.me.ch.equals(ch); }

    private void channel(String c) {
        if (c.equals(ch)) return;
        if (Radio.me != null) Radio.me.end("채널 바꿈");
        ch = c; startAt = 0;
        Station.prefs(this).edit().putString("ch", c).apply();
        load();
    }

    private void report() {
        StringBuilder s = new StringBuilder("RADIODIO Beta " + BuildInfo.NAME + " · Android " + Build.VERSION.RELEASE + " · " + Build.MODEL + "\n");
        s.append(Rec.all());
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RADIODIO", s));
        trouble = "재생 기록을 복사했어요. 대화에 붙여 넣어 주세요.";
        changed();
        h.postDelayed(new Runnable() { @Override public void run() { trouble = ""; changed(); } }, 5000);
    }

    /* ---------- 화면 ---------- */
    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }
    private int rose() { return ch.equals("drive") ? 0xff7fd1c2 : 0xfff3a6a0; }

    private TextView text(String s, float size, int color, Typeface f) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setTypeface(f); t.setIncludeFontPadding(false);
        return t;
    }

    private GradientDrawable box(int fill, float r, int line) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(r)); if (line != 0) g.setStroke(dp(1), line);
        return g;
    }

    private LinearLayout row(LinearLayout to, int top) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top);
        to.addView(r, p);
        return r;
    }

    private TextView[] seg(LinearLayout to, float weight, String... names) {
        LinearLayout r = new LinearLayout(this);
        r.setBackground(box(0xff0f1630, 22, LINE)); r.setPadding(dp(3), dp(3), dp(3), dp(3));
        TextView[] out = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            TextView t = text(names[i], 13, MUTE, bold);
            t.setGravity(Gravity.CENTER); t.setMinHeight(dp(40)); t.setSingleLine();
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            out[i] = t;
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, weight);
        if (to.getChildCount() > 0) p.leftMargin = dp(8);
        to.addView(r, p);
        return out;
    }

    private void on(TextView t, boolean on) {
        t.setBackground(on ? box(rose(), 20, 0) : null);
        t.setTextColor(on ? 0xff14202a : MUTE);
        t.setSelected(on);
    }

    private ImageView button(LinearLayout to, int icon, String name, int size, View.OnClickListener l) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon); v.setScaleType(ImageView.ScaleType.CENTER); v.setContentDescription(name); v.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size)); p.leftMargin = p.rightMargin = dp(14);
        to.addView(v, p);
        return v;
    }

    private void build() {
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setBackgroundColor(0xff0d1222);
        all.setPadding(dp(18), dp(14), dp(18), dp(12));

        LinearLayout plate = row(all, 0);
        plate.addView(text("RADIODIO", 27, MOON, flag), new LinearLayout.LayoutParams(-2, -2));
        TextView beta = text("Beta", 12, MUTE, bold);
        beta.setPadding(dp(8), dp(8), 0, 0);
        plate.addView(beta, new LinearLayout.LayoutParams(0, -2, 1));
        lamp = text("Standby", 12, MUTE, bold);
        plate.addView(lamp);

        chs = seg(row(all, 12), 1, "Night", "Drive");
        for (int i = 0; i < 2; i++) { final String c = i == 0 ? "night" : "drive"; chs[i].setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { channel(c); } }); }

        dial = new Dial(this);
        dial.setContentDescription("방송 위치");
        dial.pick = new Dial.Pick() { @Override public void pick(int i) {
            if (mine() && Radio.me.plan != null) { Radio.me.go(i, false); return; }
            startAt = i; shown = ""; changed();
        } };
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, dp(48)); dl.topMargin = dp(10);
        all.addView(dial, dl);

        LinearLayout now = new LinearLayout(this);
        now.setOrientation(LinearLayout.VERTICAL);
        now.setBackground(box(0xff0b1020, 14, LINE));
        now.setPadding(dp(16), dp(14), dp(16), 0);
        sub = text("", 12, MUTE, body); now.addView(sub);
        label = text("", 13, rose(), bold); label.setPadding(0, dp(6), 0, dp(8)); now.addView(label);
        progress = new LinearLayout(this);
        progress.setBackground(box(0xff26314f, 3, 0));
        bar = new View(this);
        progress.addView(bar, new LinearLayout.LayoutParams(0, dp(4)));
        now.addView(progress, new LinearLayout.LayoutParams(-1, dp(4)));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false); scroll.setVerticalFadingEdgeEnabled(true); scroll.setFadingEdgeLength(dp(18));
        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        head = text("", 24, MOON, bold); head.setPadding(0, dp(12), 0, 0); in.addView(head);
        artist = text("", 15, MUTE, body); artist.setPadding(0, dp(6), 0, 0); in.addView(artist);
        text = new Prose(this, 17, INK, body, 1.7f, 0.7f); text.setPadding(0, dp(12), 0, dp(18)); in.addView(text, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(in);
        now.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, 0, 1); nl.topMargin = dp(10);
        all.addView(now, nl);

        LinearLayout ctl = row(all, 12);
        ctl.setGravity(Gravity.CENTER);
        button(ctl, R.drawable.ic_prev, "이전 순서로", 52, new View.OnClickListener() { @Override public void onClick(View v) { if (mine()) Radio.me.back(); } });
        play = button(ctl, R.drawable.ic_play, "재생", 68, new View.OnClickListener() { @Override public void onClick(View v) {
            if (mine() && Radio.me.plan != null) { if (Radio.me.playing) Radio.me.pause("단추"); else Radio.me.resume(); }
            else if (!mine()) play(startAt);
        } });
        button(ctl, R.drawable.ic_next, "다음 순서로", 52, new View.OnClickListener() { @Override public void onClick(View v) { if (mine()) Radio.me.skip(1); } });

        LinearLayout set = row(all, 12);
        tempos = seg(set, 3, "Fast", "Mid", "Slow");
        lens = seg(set, 2, "60", "75");
        for (int i = 0; i < 3; i++) { final int t = 2 - i; tempos[i].setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Station.prefs(MainActivity.this).edit().putInt("tempo_" + ch, t).apply(); replan(); } }); }
        for (int i = 0; i < 2; i++) { final int m = i == 0 ? 60 : 75; lens[i].setContentDescription(m + "분"); lens[i].setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Station.prefs(MainActivity.this).edit().putInt("len", m).apply(); replan(); } }); }


        LinearLayout foot = row(all, 8);
        FrameLayout f = new FrameLayout(this);
        state = new Prose(this, 13, MUTE, body, 1.45f, 0);
        f.addView(state, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        f.setMinimumHeight(dp(44));
        foot.addView(f, new LinearLayout.LayoutParams(0, -2, 1));
        allow = text("Allow music", 13, MOON, bold); allow.setGravity(Gravity.CENTER); allow.setPadding(dp(10), 0, dp(6), 0); allow.setMinHeight(dp(44));
        allow.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
        } });
        foot.addView(allow);
        TextView mus = text("Music", 13, MOON, bold); mus.setGravity(Gravity.CENTER); mus.setPadding(dp(10), 0, dp(6), 0); mus.setMinHeight(dp(44));
        mus.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { music(); } });
        foot.addView(mus);
        TextView rep = text("Report", 13, MUTE, bold); rep.setGravity(Gravity.CENTER); rep.setPadding(dp(10), 0, dp(4), 0); rep.setMinHeight(dp(44));
        rep.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { report(); } });
        foot.addView(rep);
        setContentView(all);
    }

    @Override public void changed() {
        if (!front || dial == null) return;
        if (!Radio.trouble.isEmpty()) { tell(Radio.trouble); Radio.trouble = ""; return; }
        if (counts != null) counts.setText(countText());
        Radio r = mine() ? Radio.me : null;
        Station.Ready p = Station.peek(ch);
        Show show = r != null && r.show != null ? r.show : p == null ? null : p.show;
        Plan plan = r != null && r.plan != null ? r.plan : p == null ? null : p.plan;
        boolean air = r != null && r.playing;
        int at = r != null && r.plan != null ? r.at : startAt;
        lamp.setText(air ? "On air" : r != null && r.loading ? "Loading" : r != null ? "Paused" : "Standby");
        lamp.setTextColor(air ? rose() : MUTE);
        on(chs[0], ch.equals("night")); on(chs[1], ch.equals("drive"));
        for (int i = 0; i < 3; i++) on(tempos[i], Station.tempo(this, ch) == 2 - i);
        on(lens[0], Station.minutes(this) == 60); on(lens[1], Station.minutes(this) != 60);
        dial.plan = plan; dial.at = plan == null ? -1 : at; dial.color = rose(); dial.invalidate();
        play.setBackground(box(rose(), 34, 0));
        play.setImageResource(air ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(air ? "멈춤" : "재생");
        label.setTextColor(rose()); bar.setBackground(box(rose(), 3, 0));
        sub.setText(show == null ? "" : show.date + " · " + show.corner + (plan == null ? "" : " · " + Math.round(plan.sec() / 60) + " min"));
        float done = r != null && r.dur() > 0 ? (float) r.pos() / r.dur() : 0;
        bar.setLayoutParams(new LinearLayout.LayoutParams(Math.round(done * progress.getWidth()), dp(4)));
        Plan.Item x = plan == null || at < 0 || at >= plan.items.size() ? null : plan.items.get(at);
        // 여는 시그널 동안에는 이어질 인사말을 보인다
        if (x != null && x.kind == Plan.SIG && x.open && plan.items.size() > 1) x = plan.items.get(1);
        String key = ch + (show == null ? "" : show.date) + (x == null ? "-" : x.kind + x.label() + x.no);
        if (!key.equals(shown)) {
            shown = key;
            boolean song = x != null && x.kind == Plan.SONG;
            head.setVisibility(song ? View.VISIBLE : View.GONE); artist.setVisibility(song ? View.VISIBLE : View.GONE);
            head.setText(song ? x.song.title : ""); artist.setText(song ? x.song.artist : "");
            text.text(x != null && x.kind == Plan.TALK ? x.talk.text() : "");
            scroll.scrollTo(0, 0);
        }
        label.setText(x == null ? (loading ? "방송을 불러오고 있어요" : "") : x.kind == Plan.SONG ? "Track " + x.no + " / " + plan.songs + (x.slow ? " · Slow" : "") + (x.song.mood == null || x.song.mood.isEmpty() ? "" : " · " + Mood.names(x.song.mood)) : x.label());
        boolean m = Library.allowed(this);
        allow.setVisibility(m ? View.GONE : View.VISIBLE);
        int[] n = Library.count();
        String s = !trouble.isEmpty() ? trouble : r != null && !r.state.isEmpty() ? r.state : !m ? "음악을 허용하면 폰의 곡이 나와요" : show != null && show.voiced() < show.talks.size() ? "목소리가 아직 다 만들어지지 않았어요"
            : n[1] > 0 && n[0] < n[1] && !air ? "곡 빠르기 재는 중 " + n[0] + " / " + n[1] : "";
        state.text(s);
    }
}
