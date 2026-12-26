package kr.radiodio.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** 정한 시각에 방송을 저절로 시작한다. Drive 9시, Night 21시 */
final class Alarms {
    static final String FIRE = "kr.radiodio.app.FIRE";

    static int hour(String ch) { return ch.equals("drive") ? 9 : 21; }
    static boolean on(Context c, String ch) { return Station.prefs(c).getBoolean("auto_" + ch, false); }
    static long testAt(Context c) { return Station.prefs(c).getLong("test_at", 0); }

    static long next(String ch, long now) {
        Calendar k = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul"));
        k.setTimeInMillis(now);
        k.set(Calendar.HOUR_OF_DAY, hour(ch)); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= now + 1000) k.add(Calendar.DAY_OF_MONTH, 1);
        return k.getTimeInMillis();
    }

    private static PendingIntent pi(Context c, String key, String ch, long at) {
        Intent i = new Intent(c, Wake.class).setAction(FIRE + "." + key).putExtra("ch", ch).putExtra("at", at).putExtra("key", key);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
    }

    private static void set(Context c, String key, String ch, long at) {
        AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, key, ch, at));
            Rec.add("예약 " + key + " " + new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(at)));
        } catch (RuntimeException e) { Rec.add("예약하지 못함: " + e); }
    }

    static void all(Context c) {
        AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long now = System.currentTimeMillis();
        for (String ch : new String[]{"drive", "night"}) {
            if (on(c, ch)) set(c, ch, ch, next(ch, now)); else a.cancel(pi(c, ch, ch, 0));
        }
        long t = testAt(c);
        if (t > now) set(c, "test", Station.prefs(c).getString("test_ch", "night"), t); else a.cancel(pi(c, "test", "night", 0));
    }
}
