package kr.radiodio.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Process;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MainActivity extends Activity implements Radio.Ui {
    private static final int INK = 0xffefe8e1, MUTE = 0xffa7adc3, MOON = Skin.CREAM;
    private static final String NOTE = "android.permission.POST_NOTIFICATIONS";
    private static final String[] KEYS = {"night", "drive", "space", "now"}, SHOWS = {"Night", "Drive", "Lit", "Now"};
    private static final String[] MENU = {"Time", "Music", "List", "Script"};
    private final Handler h = new Handler();
    private Typeface body, bold, flag;
    private TextView lamp, label, head, artist, mood, counts;
    private Prose text, state;
    private final Knob[] knobs = new Knob[4];
    private final TextView[] names = new TextView[4];
    private View bar, light;
    private ImageView play;
    private ScrollView scroll, panel;
    private LinearLayout progress, radio, inside;
    private EditText keyBox;
    private Dial dial;
    private Skin skin;
    private String ch, shown = "", trouble = "";
    private boolean front, loading;
    /** 다이얼로 고른 시작 자리. 고르지 않았으면 -1 */
    private int startAt = -1, opened = -1, aimed = -1, from, tabAt = -1;
    private Plan part, partOf;
    private long touched;
    private volatile int run;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Rec.init(this);
        ch = Station.channel(this);
        body = Typeface.createFromAsset(getAssets(), "body.otf");
        bold = Typeface.createFromAsset(getAssets(), "bold.otf");
        flag = Typeface.createFromAsset(getAssets(), "flag.ttf");
        build();
        if (b == null) intent(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); intent(i); }

    private void intent(Intent i) {
        if (Intent.ACTION_SEND.equals(i.getAction())) { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); i.setAction(null); if (u != null) receive(u); return; }
        String c = i.getStringExtra("ch");
        if (c == null) return;
        if (!c.equals(ch)) { ch = c; startAt = -1; Station.prefs(this).edit().putString("ch", c).apply(); build(); }
        i.removeExtra("ch");
    }

    @Override protected void onResume() {
        super.onResume();
        front = true; Radio.ui = this;
        follow();
        boolean m = Library.allowed(this), n = checkSelfPermission(NOTE) == PackageManager.PERMISSION_GRANTED;
        boolean asked = Station.prefs(this).getBoolean("asked", false);
        Rec.add("앱 엶 · 음악 허용 " + (m ? "됨" : "안 됨") + " · 알림 허용 " + (n ? "됨" : "안 됨") + " · " + Buzz.about(this));
        if ((!m || !n) && !asked) { Station.prefs(this).edit().putBoolean("asked", true).apply(); requestPermissions(new String[]{Library.ALLOW, NOTE}, 1); }
        load(); changed(); measure(); tag();
    }

    /** 앱 밖(위젯)에서 바뀐 채널을 따라간다. 바뀌었으면 true */
    private boolean follow() {
        String c = Radio.me != null && Radio.me.plan != null ? Radio.me.ch : Station.channel(this);
        if (c.equals(ch)) return false;
        ch = c; startAt = -1; aimed = -1;
        build();
        return true;
    }

    @Override protected void onPause() { super.onPause(); front = false; saveKey(); run++; if (Radio.ui == this) Radio.ui = null; }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 2) { Weather.place(this); Weather.forget(); if (ch.equals("now")) rescene(); return; }
        for (int i = 0; i < p.length; i++) Rec.add(p[i].substring(p[i].lastIndexOf('.') + 1) + (r[i] == 0 ? " 허용" : " 거절")); load(); measure(); tag(); }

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
        startAt = -1;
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
                        if (p != null && (p.plan.shortOfSongs || n == todo.size()) && Radio.me == null && untouched()) replan(); else changed();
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
                int[] n = !Library.allowed(MainActivity.this) ? new int[]{0, 0, 0, 0} : Library.take(MainActivity.this, new String(b, "UTF-8"));
                w = n == null ? "라디오에서 보낸 파일이 아니에요" : !Library.allowed(MainActivity.this) ? "먼저 음악을 허용해 주세요" : n[0] == 0 ? "맞는 곡을 찾지 못했어요" : "받았어요. 빠르기 " + nn(n[1]) + "곡, 분위기 " + nn(n[2]) + "곡, 튼 기록 " + nn(n[3]) + "곡";
                if (untouched()) Station.again(MainActivity.this, ch);
            } catch (Exception e) { w = "받지 못했어요"; Rec.add("곡 값을 받지 못함: " + e); }
            final String t = w;
            h.post(new Runnable() { @Override public void run() { tell(t); measure(); } });
        } }.start();
    }

    private void tag() {
        final String key = Station.prefs(this).getString("key", "");
        if (key.isEmpty() || !Library.allowed(this)) return;
        new Thread() { @Override public void run() {
            Library.tag(getApplicationContext(), key);
            h.post(new Runnable() { @Override public void run() { if (Radio.me == null && untouched()) replan(); else changed(); } });
        } }.start();
        h.postDelayed(new Runnable() { @Override public void run() { changed(); if (front && Library.tagging()) h.postDelayed(this, 3000); } }, 1500);
    }

    private static String nn(int n) { return String.format(Locale.US, "%,d", n); }

    private Toast toast;

    private void tell(final String s) {
        if (toast != null) toast.cancel();                    // 앞 안내가 남아 있으면 새 안내가 늦게 뜬다
        toast = null;
        if (opened >= 0) { toast = Toast.makeText(this, s, Toast.LENGTH_LONG); toast.show(); }       // 메뉴가 열려 있으면 화면이 가려지므로
        trouble = s; changed();
        h.postDelayed(new Runnable() { @Override public void run() { if (s.equals(trouble)) { trouble = ""; changed(); } } }, 8000);
    }

    private String countText() {
        int[] n = Library.count();
        String t = Library.tagTrouble;
        return "곡 " + nn(n[1]) + "\n빠르기 " + nn(n[0]) + "\n분위기 " + nn(Library.moods()) + "\n시대와 언어 " + nn(Library.facts()) + (Library.tagging() ? " · 살피는 중" : "") + (t.isEmpty() ? "" : "\n" + t);
    }

    /* ---------- 단추 ---------- */
    private void play(int at) {
        startAt = -1;
        Compat.startService(this, new Intent(this, Radio.class).setAction(Radio.PLAY).putExtra("ch", ch).putExtra("at", at));
    }

    private boolean mine() { return Radio.me != null && Radio.me.ch.equals(ch); }

    private void channel(String c) {
        if (c.equals(ch)) return;
        if (Radio.me != null) Radio.me.end("채널 바꿈");
        ch = c; startAt = -1;
        Station.prefs(this).edit().putString("ch", c).apply();
        build(); load();
    }

    private void report() {
        StringBuilder s = new StringBuilder("RADIODIO " + BuildInfo.NAME + " · Android " + Build.VERSION.RELEASE + " · " + Build.MODEL + "\n");
        s.append(Rec.all());
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RADIODIO", s));
        trouble = "재생 기록을 복사했어요. 대화에 붙여 넣어 주세요.";
        changed();
        h.postDelayed(new Runnable() { @Override public void run() { trouble = ""; changed(); } }, 5000);
    }

    /* ---------- 화면 ---------- */
    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private TextView text(String s, float size, int color, Typeface f) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setTypeface(f); t.setIncludeFontPadding(false);
        return t;
    }

    private static LinearLayout.LayoutParams lp(int w, int h, float weight, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight); p.topMargin = top;
        return p;
    }

    private GradientDrawable box(int fill, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(r));
        return g;
    }

    private LinearLayout row() { LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); return r; }

    private TextView tab(String s, float size) { TextView t = text(s, size, 0, bold); t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setMinHeight(dp(44)); return t; }

    private int skinOf(String c) { return Station.prefs(this).getInt("skin_" + c, Skin.first(c)); }

    private void build() {
        saveKey();
        skin = new Skin(skinOf(ch));
        shown = ""; counts = null; part = null;
        getWindow().setStatusBarColor(skin.body); getWindow().setNavigationBarColor(skin.body);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL); all.setBackgroundColor(skin.body); all.setPadding(dp(16), dp(14), dp(16), dp(12));
        all.setSystemUiVisibility(skin.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);

        LinearLayout plate = row(); plate.setPadding(dp(8), 0, dp(8), 0);
        plate.addView(text("RADIODIO", 28, skin.ink, flag), lp(0, -2, 1, 0));
        light = new View(this);
        LinearLayout.LayoutParams lt = lp(dp(10), dp(10), 0, 0); lt.rightMargin = dp(8); plate.addView(light, lt);
        lamp = text("Standby", 13, skin.ink, bold); plate.addView(lamp);
        all.addView(plate, lp(-1, -2, 0, 0));

        TextView[] tabs = new TextView[4];
        int now = 0;
        for (int i = 0; i < 4; i++) { tabs[i] = tab(SHOWS[i], 15); if (KEYS[i].equals(ch)) now = i; }
        all.addView(new Slide(this, tabs, tabAt < 0 ? now : tabAt, now, skin.screen, skin.glow, 0xff14202a, MUTE, new Slide.Pick() { @Override public void pick(int i) { channel(KEYS[i]); } }), lp(-1, dp(52), 0, dp(12)));
        tabAt = now;

        FrameLayout stage = new FrameLayout(this);
        radio = new LinearLayout(this); radio.setOrientation(LinearLayout.VERTICAL);
        radio.setPadding(0, dp(4), 0, dp(10));
        radio.addView(window(), lp(-1, 0, 1, 0));
        radio.addView(wheel(), lp(-1, 0, 1.45f, dp(18)));
        stage.addView(radio, new FrameLayout.LayoutParams(-1, -1));
        panel = new ScrollView(this); panel.setBackground(box(skin.screen, 18)); panel.setVisibility(View.GONE); panel.setVerticalScrollBarEnabled(false);
        inside = new LinearLayout(this); inside.setOrientation(LinearLayout.VERTICAL); inside.setPadding(dp(20), dp(20), dp(20), dp(20));
        panel.addView(inside); panel.setClipToOutline(true);
        stage.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        all.addView(stage, lp(-1, 0, 1, dp(10)));

        LinearLayout menu = row();
        for (int i = 0; i < 4; i++) {
            final int k = i;
            LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER_HORIZONTAL);
            knobs[i] = new Knob(this, skin); knobs[i].open(i == opened, true);
            b.addView(knobs[i], lp(dp(62), dp(62), 0, 0));
            names[i] = text(MENU[i], 13, skin.ink, bold); b.addView(names[i], lp(-2, -2, 0, dp(2)));
            b.setContentDescription(MENU[i]);
            b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Buzz.tick(MainActivity.this); open(opened == k ? -1 : k); } });
            menu.addView(b, lp(0, -2, 1, 0));
        }
        all.addView(menu, lp(-1, -2, 0, dp(8)));
        setContentView(all);
        if (opened >= 0) fill(opened);
        radio.setVisibility(opened >= 0 ? View.INVISIBLE : View.VISIBLE); panel.setVisibility(opened >= 0 ? View.VISIBLE : View.GONE);
    }

    /** 이야기와 곡이 나오는 화면 */
    private View window() {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL); w.setBackground(box(skin.screen, 18)); w.setPadding(dp(20), dp(16), dp(20), dp(14));
        if (ch.equals("now")) w.addView(scenes(), lp(-1, dp(40), 0, -dp(10)));
        label = text("", 13, skin.glow, bold); label.setSingleLine(); w.addView(label);
        scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); scroll.setVerticalFadingEdgeEnabled(true); scroll.setFadingEdgeLength(dp(20)); scroll.setFillViewport(true);
        scroll.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent e) { touched = System.currentTimeMillis(); return false; } });
        LinearLayout in = new LinearLayout(this); in.setOrientation(LinearLayout.VERTICAL); in.setGravity(Gravity.BOTTOM);
        text = new Prose(this, 16, MOON, body, 1.65f, 0.5f); text.setPadding(0, dp(6), 0, dp(16)); in.addView(text, lp(-1, -2, 0, 0));
        head = text("", 26, MOON, bold); head.setLineSpacing(0, 1.12f); in.addView(head);
        artist = text("", 15, MUTE, body); artist.setPadding(0, dp(7), 0, 0); in.addView(artist);
        mood = text("", 14, skin.glow, body); mood.setPadding(0, dp(9), 0, dp(10)); in.addView(mood);
        scroll.addView(in, new FrameLayout.LayoutParams(-1, -2));
        w.addView(scroll, lp(-1, 0, 1, dp(4)));
        progress = new LinearLayout(this); progress.setBackground(box(Skin.mix(skin.screen, 0xffffffff, 0.14f), 2));
        bar = new View(this); bar.setBackground(box(skin.glow, 2)); progress.addView(bar, lp(0, dp(4), 0, 0));
        w.addView(progress, lp(-1, dp(4), 0, 0));
        state = new Prose(this, 14, MUTE, body, 1.45f, 0); w.addView(state, lp(-1, -2, 0, dp(8)));
        return w;
    }

    /** Now에서 고르는, 지금 하는 일. 한 줄 */
    private View scenes() {
        LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
        String now = Station.scene(this);
        for (int i = 0; i < Now.KEYS.length; i++) {
            final String k = Now.KEYS[i]; boolean on = k.equals(now);
            if (i > 0) r.addView(new View(this), lp(0, 1, 1, 0));
            TextView t = text(Now.NAMES[i], 0, on ? skin.glow : MUTE, bold);
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);                // 일곱 낱말이 언제나 한 줄에 들어오게
            t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setSelected(on); if (on) t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { scene(k); } });
            r.addView(t, lp(-2, -1, 0, 0));
        }
        return r;
    }

    private void scene(String k) {
        Buzz.tick(this);
        Station.prefs(this).edit().putString("scene", k).apply();
        startAt = -1; aimed = -1;
        if (k.equals("weather")) {
            Weather.place(this);
            if (checkSelfPermission(Weather.ALLOW) != PackageManager.PERMISSION_GRANTED && !Station.prefs(this).getBoolean("askedPlace", false)) {
                Station.prefs(this).edit().putBoolean("askedPlace", true).apply();
                requestPermissions(new String[]{Weather.ALLOW}, 2);
            }
        }
        rescene();
    }

    /** 고른 일로 새로 짜고, 듣고 있었으면 바로 이어서 튼다 */
    private void rescene() {
        final boolean on = mine() && Radio.me.playing;
        build(); changed();
        new Thread() { @Override public void run() {
            Station.again(MainActivity.this, "now");
            h.post(new Runnable() { @Override public void run() {
                if (!ch.equals("now")) return;
                if (on) play(0); else if (Radio.me != null) Radio.me.end("하는 일 바꿈");
                changed();
            } });
        } }.start();
    }

    /** 큰 다이얼과 가운데 재생. 이전·다음은 다이얼과 List, 알림에서 */
    private View wheel() {
        final FrameLayout f = new FrameLayout(this);
        dial = new Dial(this); dial.skin = skin; dial.setContentDescription("방송 순서 다이얼");
        dial.pick = new Dial.Pick() {
            @Override public void aim(int i) { aimed = i < 0 ? -1 : from + i; changed(); }
            @Override public void pick(int i) { aimed = -1; jump(from + i); }
        };
        f.addView(dial, new FrameLayout.LayoutParams(-1, -1));
        play = new ImageView(this); play.setScaleType(ImageView.ScaleType.CENTER);
        play.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            Buzz.tick(MainActivity.this);
            if (mine() && Radio.me.plan != null) { if (Radio.me.playing) Radio.me.pause("단추"); else Radio.me.resume(); }
            else if (!mine()) play(startAt);
        } });
        f.addView(play, new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER));
        return f;
    }

    /** Now는 끝이 없으므로 다이얼에는 지금 곡 앞 네 곡과 뒤 열 곡만 보인다 */
    private void turn(Plan p, int at) {
        if (p == null || p.scene == null) { from = 0; part = null; dial.show(p, at); return; }
        int a = Math.max(0, at - 4), b = Math.min(p.items.size(), at + 11);
        if (part == null || partOf != p || from != a || part.items.size() != b - a || (b > a && part.items.get(b - a - 1) != p.items.get(b - 1))) { part = new Plan(); part.items.addAll(p.items.subList(a, b)); partOf = p; from = a; }
        dial.show(part, at - a);
    }

    /** 지금 재생하면 시작할 순서 */
    private int first() { Station.Ready p = Station.peek(ch); return startAt >= 0 ? startAt : p != null && p.resume >= 0 ? p.resume : 0; }

    /** 고른 자리도 듣던 자리도 없음 */
    private boolean untouched() { Station.Ready p = Station.peek(ch); return startAt < 0 && (p == null || p.resume < 0); }

    private void jump(int i) {
        if (mine() && Radio.me.plan != null) Radio.me.go(i, false); else startAt = i;
        shown = ""; changed();
    }

    /* ---------- 메뉴 ---------- */
    private void open(int k) {
        saveKey();
        opened = k; counts = null; keyBox = null;
        for (int i = 0; i < 4; i++) { knobs[i].open(i == k, false); knobs[i].setSelected(i == k); }
        if (k >= 0) { fill(k); panel.scrollTo(0, 0); }
        panel.setVisibility(k >= 0 ? View.VISIBLE : View.GONE); radio.setVisibility(k >= 0 ? View.INVISIBLE : View.VISIBLE);
        if (k >= 0) { panel.setAlpha(0); panel.setTranslationY(dp(14)); panel.animate().alpha(1).translationY(0).setDuration(200); }
        changed();
    }

    @Override public void onBackPressed() { if (opened >= 0) open(-1); else super.onBackPressed(); }

    private void saveKey() {
        if (keyBox == null) return;
        String s = keyBox.getText().toString().replaceAll("\\s", "");
        if (s.equals(Station.prefs(this).getString("key", ""))) return;
        Station.prefs(this).edit().putString("key", s).apply();
        tag();
    }

    private void title(String s, int top) { inside.addView(text(s, 14, MUTE, bold), lp(-2, -2, 0, dp(top))); }

    private interface Choice { void pick(int i); }

    /** 하나만 고르는 단추 줄 */
    private void choose(final String[] names, final int on, final Choice c) {
        final LinearLayout r = row(); r.setBackground(box(Skin.mix(skin.screen, 0xff000000, 0.35f), 25)); r.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            final TextView t = tab(names[i], 14);
            t.setTextColor(i == on ? 0xff14202a : MUTE); t.setBackground(i == on ? box(skin.glow, 22) : null); t.setSelected(i == on);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                for (int j = 0; j < names.length; j++) { TextView o = (TextView) r.getChildAt(j); o.setTextColor(j == k ? 0xff14202a : MUTE); o.setBackground(j == k ? box(skin.glow, 22) : null); o.setSelected(j == k); }
                c.pick(k);
            } });
            r.addView(t, lp(0, -2, 1, 0));
        }
        inside.addView(r, lp(-1, -2, 0, dp(8)));
    }

    private void fill(int k) {
        inside.removeAllViews(); keyBox = null; counts = null;
        LinearLayout top = row();
        top.addView(text(MENU[k], 22, MOON, bold), lp(0, -2, 1, 0));
        inside.addView(top, lp(-1, -2, 0, 0));
        if (k == 0) {
            TextView rep = tab("Report", 13); rep.setTextColor(MUTE); rep.setPadding(dp(16), 0, 0, 0); rep.setMinHeight(dp(32));
            rep.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { report(); open(-1); } });
            top.addView(rep);
            if (!ch.equals("now")) title("Length", 18);
            if (!ch.equals("now")) choose(new String[]{"60 min", "75 min"}, Station.minutes(this) == 60 ? 0 : 1, new Choice() { @Override public void pick(int i) { Station.prefs(MainActivity.this).edit().putInt("len", i == 0 ? 60 : 75).apply(); replan(); } });
            title("Sleep timer", 22);
            final int[] m = {0, 15, 30, 45, 60};
            int on = 0;
            for (int i = 0; i < m.length; i++) if (m[i] == Radio.sleepMin) on = i;
            choose(new String[]{"Off", "15", "30", "45", "60"}, on, new Choice() { @Override public void pick(int i) { Radio.sleep(m[i]); } });
            title("Touch", 22);
            choose(new String[]{"Off", "Soft", "Strong"}, Buzz.level(this), new Choice() { @Override public void pick(int i) { Station.prefs(MainActivity.this).edit().putInt("buzz", i).apply(); Buzz.tick(MainActivity.this); } });
            title("Color", 22);
            colors();
        } else if (k == 1) music();
        else if (k == 2) list();
        else script();
    }

    /** 지금 채널의 몸통 색. 누르면 바로 바뀐다 */
    private void colors() {
        int now = skinOf(ch);
        for (int y = 0; y < 2; y++) {
            LinearLayout r = row();
            for (int x = 0; x < 4; x++) {
                final int i = y * 4 + x;
                FrameLayout f = new FrameLayout(this);
                View v = new View(this);
                GradientDrawable g = box(Skin.color(i), 30);
                g.setStroke(dp(i == now ? 4 : 1), i == now ? MOON : Skin.mix(Skin.color(i), 0xffffffff, 0.35f));
                v.setBackground(g);
                f.addView(v, new FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER));
                f.setContentDescription(Skin.NAMES[i]); f.setSelected(i == now);
                f.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View w) {
                    Buzz.tick(MainActivity.this);
                    Station.prefs(MainActivity.this).edit().putInt("skin_" + ch, i).apply();
                    final int at = panel.getScrollY();
                    build(); changed();
                    panel.post(new Runnable() { @Override public void run() { panel.scrollTo(0, at); } });
                } });
                r.addView(f, lp(0, dp(62), 1, 0));
            }
            inside.addView(r, lp(-1, -2, 0, dp(y == 0 ? 8 : 0)));
        }
    }

    private TextView fat(String s) { TextView t = tab(s, 15); t.setTextColor(0xff14202a); t.setMinHeight(dp(50)); t.setBackground(box(skin.glow, 25)); return t; }

    private void music() {
        if (!Library.allowed(this)) {
            TextView a = fat("음악 허용");
            a.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName()))); } });
            inside.addView(a, lp(-1, -2, 0, dp(18)));
        }
        boolean pace = !ch.equals("now") || Station.scene(this).equals("weather");
        if (pace) title("Tempo", 18);
        if (pace) choose(new String[]{"Fast", "Mid", "Slow"}, 2 - Station.tempo(this, ch), new Choice() { @Override public void pick(int i) { Station.prefs(MainActivity.this).edit().putInt("tempo_" + ch, 2 - i).apply(); if (ch.equals("now")) rescene(); else replan(); } });
        if (ch.equals("now") && !Station.scene(this).equals("desk")) {          // Desk는 연주곡이라 노랫말이 없다
            title("Lyrics", pace ? 22 : 18);
            choose(new String[]{"All", "No Korean"}, Station.foreign(this) ? 1 : 0, new Choice() { @Override public void pick(int i) { Station.prefs(MainActivity.this).edit().putBoolean("foreign", i == 1).apply(); rescene(); } });
        }
        counts = text(countText(), 16, INK, body); counts.setLineSpacing(0, 1.5f); inside.addView(counts, lp(-1, -2, 0, dp(22)));
        TextView bring = fat("음악 찾기");
        bring.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Buzz.tick(MainActivity.this); seek(); } });
        inside.addView(bring, lp(-1, -2, 0, dp(16)));
        title("Gemini key", 22);
        keyBox = new EditText(this);
        keyBox.setSingleLine();                               // 가리기를 풀어 버리므로 반드시 아래 두 줄보다 먼저
        keyBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyBox.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        keyBox.setTextSize(16); keyBox.setTextColor(INK); keyBox.setContentDescription("제미나이 키");
        keyBox.setText(Station.prefs(this).getString("key", ""));
        keyBox.setBackground(box(Skin.mix(skin.screen, 0xff000000, 0.35f), 12)); keyBox.setPadding(dp(14), 0, dp(14), 0); keyBox.setMinHeight(dp(50));
        inside.addView(keyBox, lp(-1, -2, 0, dp(8)));
    }

    private boolean seeking;

    /** 폰의 음악을 바로 다시 훑는다 */
    private void seek() {
        if (seeking) return;
        if (!Library.allowed(this)) { tell("먼저 음악을 허용해 주세요"); return; }
        seeking = true;
        tell("음악을 찾고 있어요");
        final long t0 = System.currentTimeMillis();
        new Thread() { @Override public void run() {
            final int[] n = Library.again(MainActivity.this);
            h.postDelayed(new Runnable() { @Override public void run() {
                seeking = false;
                tell(n == null ? "폰의 음악을 읽지 못했어요" : n[0] == 0 && n[1] == 0 ? "추가할 곡이 없어요. 모두 " + nn(n[2]) + "곡" : (n[0] > 0 ? nn(n[0]) + "곡을 추가했어요. " : "") + (n[1] > 0 ? "사라진 곡 " + nn(n[1]) + "곡을 뺐어요. " : "") + "모두 " + nn(n[2]) + "곡");
                if (n != null && n[0] > 0) { measure(); tag(); }
            } }, Math.max(0, 1500 - (System.currentTimeMillis() - t0)));      // 찾는다는 안내를 읽을 틈
        } }.start();
    }

    private Plan plan() { if (mine() && Radio.me.plan != null) return Radio.me.plan; Station.Ready p = Station.peek(ch); return p == null ? null : p.plan; }

    /** 지난 회가 위, 오늘 순서가 아래 */
    private void list() {
        boolean past = past();
        if (past && plan() != null) title("Track list", 28);
        tracks();
    }

    /** 오늘 순서. 누르면 그리로 */
    private void tracks() {
        Plan p = plan();
        int at = mine() && Radio.me.plan != null ? Radio.me.at : first();
        for (int i = p != null && p.scene != null ? Math.max(0, at - 4) : 0; p != null && i < p.items.size(); i++) {
            final int k = i;
            Plan.Item x = p.items.get(i);
            if (x.kind == Plan.SIG) continue;
            boolean song = x.kind == Plan.SONG;
            int s = (int) Math.round(x.sec());
            line(inside, x.label(), song ? x.song.artist : "", s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60, i == at, song, new Runnable() { @Override public void run() { open(-1); jump(k); } });
        }
    }

    /** 지난 회(Lit는 글 목록). 있으면 true */
    private boolean past() {
        Station.Ready r = Station.peek(ch);
        if (r == null || r.past.isEmpty()) return false;
        shows(r);
        return true;
    }

    /** 그 날짜의 회로 바꾼다 */
    private Runnable turn(final String date) {
        return new Runnable() { @Override public void run() {
            Station.want.put(ch, date);
            if (Radio.me != null) Radio.me.end("다른 회를 고름");
            Station.forget(MainActivity.this, ch); startAt = -1; open(-1); load();
        } };
    }

    /** 지난 회. Night·Drive는 날짜순으로 한 줄씩(최신부터), Lit은 묶음을 누르면 펼쳐지고 다시 누르면 접힌다 */
    private void shows(Station.Ready r) {
        boolean lit = ch.equals("space");
        title(lit ? "Essays" : "Shows", 8);
        if (!lit) {
            for (String[] e : r.past) line(inside, e[2], "", e[0].substring(5).replace('-', '.'), e[0].equals(r.show.date), true, turn(e[0]));
            return;
        }
        Map<String, Long> heard = Station.heard(this);
        for (final Map.Entry<String, List<String[]>> g : Space.stack(r.past).entrySet()) {
            final int n = g.getValue().size();
            boolean here = false;
            for (String[] e : g.getValue()) if (e[0].equals(r.show.date)) here = true;
            final LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(14), 0, 0, dp(10)); box.setVisibility(View.GONE);
            final TextView[] mark = new TextView[1];
            mark[0] = line(inside, g.getKey(), "", n == 0 ? "–" : n + "  ▾", n > 0 && here, false, new Runnable() { @Override public void run() {
                if (n == 0) return;
                boolean open = box.getVisibility() != View.VISIBLE;
                box.setVisibility(open ? View.VISIBLE : View.GONE); mark[0].setText(n + (open ? "  ▴" : "  ▾"));
                Buzz.tick(MainActivity.this);
            } });
            if (n == 0) ((View) mark[0].getParent()).setAlpha(0.45f);
            for (String[] e : g.getValue()) line(box, e[2], "", e[3].substring(5).replace('-', '.') + (heard.containsKey(e[0]) ? " ✓" : ""), e[0].equals(r.show.date), true, turn(e[0]));
            inside.addView(box, lp(-1, -2, 0, 0));
        }
    }

    private TextView line(LinearLayout into, String name, String under, String right, boolean on, boolean light, final Runnable go) {
        LinearLayout r = row(); r.setMinimumHeight(dp(52));
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(0, dp(9), dp(12), dp(9));
        t.addView(text(name, light ? 16 : 17, on ? skin.glow : light ? INK : MOON, light ? body : bold));
        if (!under.isEmpty()) t.addView(text(under, 13, MUTE, body), lp(-2, -2, 0, dp(4)));
        r.addView(t, lp(0, -2, 1, 0));
        TextView end = text(right, 13, MUTE, body); r.addView(end);
        r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { go.run(); } });
        into.addView(r, lp(-1, -2, 0, 0));
        return end;
    }

    private void script() {
        Station.Ready p = Station.peek(ch);
        Show s = mine() && Radio.me.show != null ? Radio.me.show : p == null ? null : p.show;
        if (s == null) return;
        if (ch.equals("now")) { inside.addView(text("Weather data by Open-Meteo.com", 15, INK, body), lp(-1, -2, 0, dp(16))); return; }
        inside.addView(text(s.title, 16, INK, body), lp(-1, -2, 0, dp(8)));
        for (Show.Talk t : s.talks) {
            inside.addView(text(t.stop, 15, skin.glow, bold), lp(-1, -2, 0, dp(24)));
            Prose q = new Prose(this, 17, INK, body, 1.7f, 0.6f); q.text(t.text());
            inside.addView(q, lp(-1, -2, 0, dp(6)));
        }
    }

    /** 낭독 파일은 앞뒤에 시그널이 붙어 있어 그만큼 빼고 셈한다 */
    private static float spoken(Radio r) {
        double d = r.dur() / 1000.0 - Space.IN - Space.OUT;
        return d <= 0 ? 0 : (float) Math.max(0, Math.min(1, (r.pos() / 1000.0 - Space.IN) / d));
    }

    @Override public void changed() {
        Widget.draw(this, false);
        if (!front || dial == null) return;
        if (follow()) { load(); return; }                     // 팝업이나 화면 나누기로 앱과 위젯이 함께 보일 때
        if (!Radio.trouble.isEmpty()) { String t = Radio.trouble; Radio.trouble = ""; tell(t); return; }
        if (counts != null) counts.setText(countText());
        Radio r = mine() ? Radio.me : null;
        Station.Ready p = Station.peek(ch);
        Show show = r != null && r.show != null ? r.show : p == null ? null : p.show;
        Plan plan = plan();
        boolean air = r != null && r.playing;
        int at = r != null && r.plan != null ? r.at : first();
        lamp.setText(air ? "On air" : r != null && r.loading ? "Loading" : r != null ? "Paused" : "Standby");
        light.setBackground(box(air ? (skin.dark ? 0xfff0545a : 0xffc22b30) : Skin.mix(skin.body, skin.ink, 0.35f), 5));
        turn(plan, plan == null ? -1 : at);
        play.setImageResource(air ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(air ? "멈춤" : "재생");
        Plan.Item x = plan == null || at < 0 || at >= plan.items.size() ? null : plan.items.get(at);
        // 여는 시그널 동안에는 이어질 인사말을 보인다
        if (x != null && x.kind == Plan.SIG && x.open && plan.items.size() > 1) x = plan.items.get(1);
        boolean song = x != null && x.kind == Plan.SONG, talk = x != null && x.kind == Plan.TALK;
        String key = ch + (show == null ? "" : show.date) + (x == null ? "-" : x.kind + x.label() + x.no);
        if (!key.equals(shown)) {
            shown = key; touched = 0;
            head.setVisibility(song ? View.VISIBLE : View.GONE); artist.setVisibility(song ? View.VISIBLE : View.GONE); mood.setVisibility(song ? View.VISIBLE : View.GONE);
            progress.setVisibility(song ? View.VISIBLE : View.GONE); text.setVisibility(song ? View.GONE : View.VISIBLE);
            head.setText(song ? x.song.title : ""); artist.setText(song ? x.song.artist : ""); mood.setText(song ? Mood.names(x.song.mood) + (x.song.facts != null && x.song.facts.decade > 0 ? (x.song.mood == null || x.song.mood.isEmpty() ? "" : " · ") + x.song.facts.decade + "s" : "") : "");
            text.text(talk ? x.talk.text() : "");
            scroll.scrollTo(0, 0);
        }
        float done = r != null && r.dur() > 0 && plan != null && r.at == at ? (float) r.pos() / r.dur() : 0;
        boolean again = r == null && p != null && p.resume >= 0 && at == p.resume;
        if (again && song && x.sec() > 0) done = (float) Math.min(1, p.ms / 1000.0 / x.sec());
        if (song) bar.setLayoutParams(lp(Math.round(done * progress.getWidth()), dp(4), 0, 0));
        if (talk) {
            int y = text.read(r != null && plan.items.get(at).kind == Plan.TALK ? (x.talk.read ? spoken(r) : done) : -1);
            if (y >= 0 && System.currentTimeMillis() - touched > 8000) scroll.smoothScrollTo(0, Math.max(0, y - scroll.getHeight() / 4));
        }
        Plan.Item to = aimed >= 0 && plan != null && aimed < plan.items.size() ? plan.items.get(aimed) : null;
        label.setText(to != null ? to.label() : x == null ? (loading ? "방송을 불러오고 있어요" : "") : plan.scene != null ? "Track " + x.no + (plan.scene.equals("weather") && Weather.sky != null ? " · " + Weather.text() : "")
            : r == null && untouched() && show != null ? show.corner + " · " + Math.round(plan.sec() / 60) + " min" : song ? "Track " + x.no + " / " + plan.songs + (x.slow ? " · Slow" : "") : x.label());
        int[] n = Library.count();
        String s = !trouble.isEmpty() ? trouble : r != null && !r.state.isEmpty() ? r.state : !Library.allowed(this) ? "Music에서 음악을 허용하면 폰의 곡이 나와요" : show != null && show.voiced() < show.talks.size() ? "목소리가 아직 다 만들어지지 않았어요" : again ? "듣던 곳" + (p.ms >= 1000 ? " " + p.ms / 60000 + ":" + (p.ms / 1000 % 60 < 10 ? "0" : "") + p.ms / 1000 % 60 : "") + "부터 이어서 들어요" : plan != null ? plan.note : "";
        state.text(s); state.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
