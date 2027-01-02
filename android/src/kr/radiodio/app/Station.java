package kr.radiodio.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** 채널마다 오늘 회와 순서 */
final class Station {
    static final class Ready {
        /** 순서를 짠 때 */
        long made = System.currentTimeMillis(); Show show; Plan plan; long at; List<String[]> past = new ArrayList<String[]>(); /** 듣던 순서와 그 안의 자리(밀리초). 없으면 -1 */ int resume = -1, ms; }

    /** List에서 고른 지난 회. 앱을 새로 켜면 오늘 회로 돌아온다 */
    static final Map<String, String> want = new HashMap<String, String>();
    private static final Map<String, Show.Talk> essays = new HashMap<String, Show.Talk>();
    /** 글을 받은 때. 사이트에서 글을 다시 읽혀 올릴 수 있어서, 오래된 것은 다시 받아 본다 */
    private static final Map<String, Long> got = new HashMap<String, Long>();
    static final long KEEP = 5 * 60000L;

    private static final Map<String, Ready> ready = new HashMap<String, Ready>();

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("radio", Context.MODE_PRIVATE); }
    static String channel(Context c) { return prefs(c).getString("ch", "night"); }
    static int tempo(Context c, String ch) { return prefs(c).getInt("tempo_" + ch, ch.equals("drive") ? Plan.FAST : ch.equals("space") ? Plan.SLOW : Plan.MID); }
    static int minutes(Context c) { return prefs(c).getInt("len", 60); }

    static String day(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Seoul"));
        return f.format(new Date(t));
    }

    static synchronized Ready peek(String ch) { return ready.get(ch); }

    /** 짜 둔 지 30분이 안 된 순서가 있나. 그보다 오래됐으면 그 사이 새 회가 올라왔거나 이어 들을 때가 지났을 수 있다 */
    static boolean recent(String ch) { Ready r = peek(ch); return r != null && r.plan != null && !r.plan.items.isEmpty() && System.currentTimeMillis() - r.at < 30 * 60000L; }

    static boolean foreign(Context c) { return prefs(c).getBoolean("foreign", false); }
    static String scene(Context c) { return prefs(c).getString("scene", "walk"); }

    static Map<String, Long> heard(Context c) {
        Map<String, Long> m = new HashMap<String, Long>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) if (e.getKey().startsWith("heard_") && e.getValue() instanceof Long) m.put(e.getKey().substring(6), (Long) e.getValue());
        return m;
    }

    static void markHeard(Context c, String date) { prefs(c).edit().putLong("heard_" + date, System.currentTimeMillis()).apply(); if (date.equals(want.get("space"))) want.remove("space"); }

    /* ---------- 듣던 자리 ---------- */
    private static SharedPreferences spots(Context c) { return c.getSharedPreferences("spot", Context.MODE_PRIVATE); }
    private static Spot spot(Context c, String ch) { return Spot.read(spots(c).getString(ch, null), System.currentTimeMillis()); }

    static void save(Context c, String ch, Show s, Plan p, int at, int ms) { spots(c).edit().putString(ch, Spot.write(s, p, at, ms, System.currentTimeMillis())).apply(); }

    static void forget(Context c, String ch) {
        spots(c).edit().remove(ch).apply();
        Ready r = peek(ch);
        if (r != null) { r.resume = -1; r.ms = 0; }
    }

    /** 방송이 닫힐 때. 다시 누르면 바로 거기서 잇도록 순서를 그대로 둔다 */
    static synchronized void hold(Context c, String ch, Show s, Plan p, int at, int ms) {
        if (!spots(c).contains(ch)) return;                            // 그 사이 길이나 템포를 바꿔 새로 짰으면 새 순서로
        save(c, ch, s, p, at, ms);
        Ready o = ready.get(ch), q = new Ready();
        q.show = s; q.plan = p; q.at = System.currentTimeMillis(); q.resume = at; q.ms = ms;
        if (o != null) q.past = o.past;
        ready.put(ch, q);
    }

    private static boolean restore(Context c, String ch, Ready r, Spot s) {
        if (s == null || !s.date.equals(r.show.date)) return false;
        int[] a = {0, 0};
        Plan p = s.plan(r.show, Library.songs(c), a);
        if (p == null) return false;
        r.plan = p; r.resume = a[0]; r.ms = a[1];
        return true;
    }

    private static void renew(Context c, Ready r, int pick) {
        int n = r.plan.renew(r.show, Math.max(0, r.resume), r.resume >= 0 && r.ms > 0, pick, Library.songs(c), Library.played(c), System.currentTimeMillis());
        if (n > 0) Rec.add("그 사이 나온 곡 " + n + "개를 바꿈");
    }

    /** 짜 둔 뒤에 다른 채널에서 나온 노래가 있으면 바꾼다. pick은 작가가 고른 자리(없으면 -1). 뒤에서 부를 것 */
    static void fresh(Context c, String ch, Ready r, int pick) {
        if (Library.last <= r.made) return;
        if (!ch.equals("now")) renew(c, r, pick);
        else if (pick < 0) { r.plan.skip(r.resume, Library.songs(c), Library.played(c), r.made); if (r.plan.items.size() < 6) more(c, r.plan, 10); }
        r.made = System.currentTimeMillis();
    }

    /** 인터넷을 쓴다(뒤에서 부를 것) */
    static Ready load(Context c, String ch) throws Exception {
        if (ch.equals("now")) return now(c, false);
        Spot s = spot(c, ch);
        if (s != null && want.get(ch) != null && !want.get(ch).equals(s.date)) s = null;
        Ready r = ch.equals("space") ? space(c, s) : talkShow(ch, s);
        if (!restore(c, ch, r, s)) r.plan = plan(c, r.show);
        else renew(c, r, -1);
        synchronized (Station.class) { ready.put(ch, r); }
        note(c, ch, r.show.corner, r.show.title);
        return r;
    }

    private static Ready talkShow(String ch, Spot spot) throws Exception {
        long now = System.currentTimeMillis();
        String index = Net.text(Show.indexUrl(ch));
        if (index == null) throw new Exception("목록 없음");
        String today = day(now - 5 * 3600000L), date = Show.pick(index, ch, today, want.get(ch) == null && spot != null ? spot.date : want.get(ch));
        Ready r = peek(ch), q = new Ready();
        if (r == null || !r.show.date.equals(date) || r.show.voiced() < r.show.talks.size() || now - r.at > 30 * 60000L) {
            String ep = Net.text(Show.showUrl(ch, date));
            if (ep == null) throw new Exception("대본 없음 " + date);
            q.show = Show.parse(ch, ep, Net.text(Show.voiceUrl(ch, date)));
            q.at = now;
        } else { q.show = r.show; q.at = r.at; }
        q.past = Show.past(index, ch, today, day(now - 20 * 86400000L));
        return q;
    }

    private static List<Space.Entry> essays() throws Exception {
        String json = Net.text(Space.SITE + "essays.json");
        if (json == null) throw new Exception("낭독 목록 없음");
        String who = null;
        try { who = Net.text(Space.SITE + "authors.json"); } catch (Exception e) { Rec.add("작가론 목록 없음: " + e.getMessage()); }
        return Space.index(json, who);
    }

    /** 아직 낭독이 없는 글은 null */
    private static Show.Talk talk(Space.Entry e) throws Exception {
        Show.Talk t; Long at;
        synchronized (essays) { t = essays.get(e.id); at = got.get(e.id); }
        if (t != null && System.currentTimeMillis() - at < KEEP) return t;
        Show.Talk n;
        try { String x = Net.text(Space.SITE + e.path()); n = x == null ? null : Space.talk(e, x); }
        catch (Exception x) { if (t == null) throw x; return t; }        // 인터넷이 끊겼으면 받아 둔 것으로
        if (n == null) return t;
        if (t != null && !n.url.equals(t.url)) Rec.add("낭독이 바뀜 " + e.id);
        synchronized (essays) { essays.put(e.id, n); got.put(e.id, System.currentTimeMillis()); }
        return n;
    }

    /* ---------- 홈 화면 위젯 ---------- */
    /** 위젯에서 채널을 고름. 앱 안의 채널 단추처럼, 다른 채널이 나오고 있었으면 듣던 자리를 남기고 닫는다. 그대로면 false */
    static boolean choose(Context c, String ch) {
        Radio r = Radio.me;
        if (ch == null || ch.equals(channel(c)) && (r == null || ch.equals(r.ch))) return false;
        prefs(c).edit().putString("ch", ch).apply();
        Radio.trouble = "";
        Rec.add("위젯에서 채널 " + ch);
        if (r != null) r.end("채널 바꿈");
        return true;
    }

    private static void note(Context c, String ch, String corner, String title) { prefs(c).edit().putString("card_" + ch, corner + "\n" + title).apply(); }

    /** 앱을 열지 않은 동안 위젯에 보일 새 회. 인터넷을 쓴다(뒤에서 부를 것). 듣던 것이 있으면 그것을 그대로 둔다 */
    static void glance(Context c) throws Exception {
        String ch = channel(c);
        if (Radio.me != null || ch.equals("now") || spot(c, ch) != null || want.get(ch) != null) return;
        if (ch.equals("space")) {
            int n = 0;
            for (Space.Entry e : Space.order(essays(), heard(c), null)) { if (talk(e) != null) { note(c, ch, e.stop, e.title); return; } if (++n == 6) return; }
            return;
        }
        String index = Net.text(Show.indexUrl(ch));
        if (index == null) return;
        String[] e = Show.newest(index, ch, day(System.currentTimeMillis() - 5 * 3600000L));
        if (e != null) note(c, ch, e[0], e[1]);
    }

    /** 위젯에 보일 지금 상태 */
    static Face.Card card(Context c) {
        Face.Card k = new Face.Card();
        Radio r = Radio.me;
        k.ch = r != null ? r.ch : channel(c);
        k.skin = prefs(c).getInt("skin_" + k.ch, Skin.first(k.ch));
        Ready p = peek(k.ch);
        k.plan = r != null && r.plan != null ? r.plan : p == null ? null : p.plan;
        if (r != null) {
            k.air = r.playing; k.at = r.plan != null ? r.at : p == null ? -1 : Math.max(0, p.resume);
            Plan.Item x = r.plan == null || r.at < 0 || r.at >= r.plan.items.size() ? null : r.plan.items.get(r.at);
            if (x != null && x.kind == Plan.SIG && x.open && r.plan.items.size() > 1) x = r.plan.items.get(1);
            if (x == null) { k.title = r.state.isEmpty() ? "RADIODIO" : r.state; return k; }
            k.title = x.label();
            k.sub = x.kind == Plan.SONG ? x.song.artist : r.show == null ? "" : !k.ch.equals("space") ? r.show.corner : x.talk != null && x.talk.key.equals(r.show.date) ? r.show.title : "";
            if (k.sub.equals(k.title)) k.sub = "";
            return k;
        }
        k.at = p == null ? -1 : Math.max(0, p.resume);
        if (k.ch.equals("now")) k.title = Now.name(scene(c));
        else {
            String[] s = prefs(c).getString("card_" + k.ch, "").split("\n", 2);
            k.title = s.length > 1 && !s[1].isEmpty() ? s[1] : "RADIODIO"; k.sub = s.length > 1 ? s[0] : "";
        }
        if (!Radio.trouble.isEmpty()) k.sub = Radio.trouble;
        return k;
    }

    private static Ready space(Context c, Spot spot) throws Exception {
        List<Space.Entry> all = essays();
        Ready q = new Ready();
        q.at = System.currentTimeMillis();
        q.show = new Show(); q.show.ch = "space";
        List<Space.Entry> line = Space.order(all, heard(c), want.get("space"));
        if (spot != null) {                                            // 듣던 글을 그 차례 그대로
            List<Space.Entry> o = new ArrayList<Space.Entry>();
            for (String k : spot.talks) for (Space.Entry e : all) if (e.id.equals(k)) o.add(e);
            if (!o.isEmpty()) line = o;
        }
        for (Space.Entry e : line) {
            Show.Talk t = talk(e);
            if (t == null) continue;
            if (q.show.talks.isEmpty()) { q.show.date = e.id; q.show.corner = e.stop; q.show.title = e.title; }
            q.show.talks.add(t);
            if (q.show.talks.size() == 3) break;
        }
        if (q.show.talks.isEmpty()) throw new Exception("낭독 없음");
        for (Space.Entry e : all) q.past.add(new String[]{e.id, e.who ? "Authors" : "Spaces", e.stop, e.date});
        return q;
    }

    /** 곡만 이어지는 채널. fresh: 하는 일이나 템포를 바꿔 새로 고를 때 */
    private static Ready now(Context c, boolean fresh) {
        Ready r = peek("now");
        String scene = scene(c);
        if (scene.equals("weather")) Weather.refresh(c);
        Spot s = fresh ? null : spot(c, "now");
        // 잠깐 껐다 켠 것이 아니면 듣던 곡 대신 새 곡부터
        if (s != null && s.scene.equals(scene) && System.currentTimeMillis() - s.when < 30 * 60000L) {
            Ready q = new Ready(); q.at = System.currentTimeMillis();
            q.show = new Show(); q.show.ch = "now"; q.show.date = s.date; q.show.corner = Now.name(scene); q.show.title = "Now";
            if (restore(c, "now", q, s)) { q.plan.skip(q.resume, Library.songs(c), Library.played(c), s.when); synchronized (Station.class) { ready.put("now", q); } return q; }
        }
        if (!fresh && r != null && scene.equals(r.plan.scene) && !r.plan.items.isEmpty() && System.currentTimeMillis() - r.at < 30 * 60000L) return r;
        Ready q = new Ready();
        q.at = System.currentTimeMillis();
        q.show = new Show(); q.show.ch = "now"; q.show.date = day(q.at); q.show.corner = Now.name(scene); q.show.title = "Now";
        q.plan = new Plan(); q.plan.scene = scene;
        more(c, q.plan, 14);
        synchronized (Station.class) { ready.put("now", q); }
        return q;
    }

    static void more(Context c, Plan p, int n) {
        p.foreign = foreign(c);
        Now.add(p, Library.songs(c), Library.played(c), tempo(c, "now"), p.scene.equals("weather") ? Weather.sky : null, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), System.currentTimeMillis(), new java.util.Random(), n);
    }

    static Plan plan(Context c, Show s) {
        return Plan.of(s, Library.songs(c), tempo(c, s.ch), minutes(c), Library.played(c), System.currentTimeMillis());
    }

    /** 뒤에서 부를 것 */
    static void again(Context c, String ch) {
        forget(c, ch);
        if (ch.equals("now")) { now(c, true); return; }
        Ready r = peek(ch);
        if (r == null) return;
        Ready q = new Ready(); q.show = r.show; q.at = r.at; q.past = r.past; q.plan = plan(c, r.show);
        synchronized (Station.class) { ready.put(ch, q); }
    }
}
