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
    static final class Ready { Show show; Plan plan; long at; List<String[]> past = new ArrayList<String[]>(); }

    /** List에서 고른 지난 회. 앱을 새로 켜면 오늘 회로 돌아온다 */
    static final Map<String, String> want = new HashMap<String, String>();
    private static final Map<String, Show.Talk> essays = new HashMap<String, Show.Talk>();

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

    static String scene(Context c) { return prefs(c).getString("scene", "walk"); }

    static Map<String, Long> heard(Context c) {
        Map<String, Long> m = new HashMap<String, Long>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) if (e.getKey().startsWith("heard_") && e.getValue() instanceof Long) m.put(e.getKey().substring(6), (Long) e.getValue());
        return m;
    }

    static void markHeard(Context c, String date) { prefs(c).edit().putLong("heard_" + date, System.currentTimeMillis()).apply(); if (date.equals(want.get("space"))) want.remove("space"); }

    /** 인터넷을 쓴다(뒤에서 부를 것) */
    static Ready load(Context c, String ch) throws Exception {
        if (ch.equals("now")) return now(c, false);
        Ready r = ch.equals("space") ? space(c) : talkShow(ch);
        r.plan = plan(c, r.show);
        synchronized (Station.class) { ready.put(ch, r); }
        return r;
    }

    private static Ready talkShow(String ch) throws Exception {
        long now = System.currentTimeMillis();
        String index = Net.text(Show.indexUrl(ch));
        if (index == null) throw new Exception("목록 없음");
        String today = day(now - 5 * 3600000L), date = Show.pick(index, ch, today, want.get(ch));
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

    private static Ready space(Context c) throws Exception {
        String json = Net.text(Space.SITE + "essays.json");
        if (json == null) throw new Exception("낭독 목록 없음");
        List<Space.Entry> all = Space.index(json);
        Ready q = new Ready();
        q.at = System.currentTimeMillis();
        q.show = new Show(); q.show.ch = "space";
        for (Space.Entry e : Space.order(all, heard(c), want.get("space"))) {
            Show.Talk t;
            synchronized (essays) { t = essays.get(e.date); }
            if (t == null) { String x = Net.text(Space.SITE + "essays/" + e.date + ".json"); t = x == null ? null : Space.talk(e, x); if (t != null) synchronized (essays) { essays.put(e.date, t); } }
            if (t == null) continue;
            if (q.show.talks.isEmpty()) { q.show.date = e.date; q.show.corner = e.stop; q.show.title = e.title; }
            q.show.talks.add(t);
            if (q.show.talks.size() == 3) break;
        }
        if (q.show.talks.isEmpty()) throw new Exception("낭독 없음");
        for (Space.Entry e : all) q.past.add(new String[]{e.date, e.stop, ""});
        return q;
    }

    /** 곡만 이어지는 채널. fresh: 하는 일이나 템포를 바꿔 새로 고를 때 */
    private static Ready now(Context c, boolean fresh) {
        Ready r = peek("now");
        String scene = scene(c);
        if (scene.equals("weather")) Weather.refresh(c);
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
        Now.add(p, Library.songs(c), Library.played(c, "now"), tempo(c, "now"), p.scene.equals("weather") ? Weather.sky : null, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), System.currentTimeMillis(), new java.util.Random(), n);
    }

    static Plan plan(Context c, Show s) {
        return Plan.of(s, Library.songs(c), tempo(c, s.ch), minutes(c), Library.played(c, s.ch), System.currentTimeMillis());
    }

    /** 뒤에서 부를 것 */
    static void again(Context c, String ch) {
        if (ch.equals("now")) { now(c, true); return; }
        Ready r = peek(ch);
        if (r == null) return;
        Ready q = new Ready(); q.show = r.show; q.at = r.at; q.past = r.past; q.plan = plan(c, r.show);
        synchronized (Station.class) { ready.put(ch, q); }
    }
}
