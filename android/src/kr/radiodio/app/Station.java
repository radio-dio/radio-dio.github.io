package kr.radiodio.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** 채널마다 오늘 회와 순서 */
final class Station {
    static final class Ready { Show show; Plan plan; long at; }

    private static final Map<String, Ready> ready = new HashMap<String, Ready>();

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("radio", Context.MODE_PRIVATE); }
    static String channel(Context c) { return prefs(c).getString("ch", "night"); }
    static int tempo(Context c, String ch) { return prefs(c).getInt("tempo_" + ch, ch.equals("drive") ? Plan.FAST : Plan.MID); }
    static int minutes(Context c) { return prefs(c).getInt("len", 60); }

    static String day(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Seoul"));
        return f.format(new Date(t));
    }

    static synchronized Ready peek(String ch) { return ready.get(ch); }

    /** 인터넷을 쓴다(뒤에서 부를 것). want: 이 날짜의 회(없으면 null) */
    static Ready load(Context c, String ch, String want) throws Exception {
        long now = System.currentTimeMillis();
        String index = Net.text(Show.indexUrl(ch));
        if (index == null) throw new Exception("목록 없음");
        String date = Show.pick(index, ch, day(now - 5 * 3600000L), want);
        Ready r = peek(ch);
        if (r == null || !r.show.date.equals(date) || r.show.voiced() < r.show.talks.size() || now - r.at > 30 * 60000L) {
            String ep = Net.text(Show.showUrl(ch, date));
            if (ep == null) throw new Exception("대본 없음 " + date);
            r = new Ready();
            r.show = Show.parse(ch, ep, Net.text(Show.voiceUrl(ch, date)));
            r.at = now;
        } else { Ready q = new Ready(); q.show = r.show; q.at = r.at; r = q; }
        r.plan = plan(c, r.show);
        synchronized (Station.class) { ready.put(ch, r); }
        return r;
    }

    static Plan plan(Context c, Show s) {
        return Plan.of(s, Library.songs(c), tempo(c, s.ch), minutes(c), Library.played(c), System.currentTimeMillis());
    }

    static void again(Context c, String ch) {
        Ready r = peek(ch);
        if (r == null) return;
        Ready q = new Ready(); q.show = r.show; q.at = r.at; q.plan = plan(c, r.show);
        synchronized (Station.class) { ready.put(ch, q); }
    }
}
