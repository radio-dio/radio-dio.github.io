package kr.radiodio.app;

import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;

import org.json.JSONObject;

import java.util.Locale;

/** Open-Meteo의 지금 날씨. 위치는 10킬로미터쯤으로 뭉뚱그려 보내고, 허용하지 않으면 서울 */
final class Weather {
    static final String ALLOW = "android.permission.ACCESS_COARSE_LOCATION";
    static volatile String sky;
    static volatile int temp;
    static volatile boolean seoul;
    private static volatile long at;

    static String text() { return sky == null ? "" : Now.skyName(sky) + " " + temp + "°" + (seoul ? " (Seoul)" : ""); }

    static void forget() { at = 0; }

    /** 앱이 앞에 있을 때 위치를 봐 둔다. 뒤에서는 마지막 자리를 쓴다 */
    static void place(Context c) {
        if (c.checkSelfPermission(ALLOW) != PackageManager.PERMISSION_GRANTED) { Station.prefs(c).edit().remove("pos").apply(); return; }
        try {
            LocationManager m = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            for (String p : m.getAllProviders()) try { Location l = m.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) best = l; } catch (RuntimeException ignored) { }
            if (best != null) Station.prefs(c).edit().putString("pos", String.format(Locale.US, "%.1f,%.1f", best.getLatitude(), best.getLongitude())).apply();
        } catch (RuntimeException e) { Rec.add("위치: " + e.getClass().getSimpleName()); }
    }

    /** 인터넷을 쓴다. 20분 안에 본 날씨는 그대로 */
    static synchronized void refresh(Context c) {
        if (at > 0 && System.currentTimeMillis() - at < 20 * 60000L) return;
        String pos = Station.prefs(c).getString("pos", "");
        boolean none = pos.isEmpty();
        String[] p = (none ? "37.6,127.0" : pos).split(",");
        try {
            JSONObject o = new JSONObject(Net.get("https://api.open-meteo.com/v1/forecast?latitude=" + p[0] + "&longitude=" + p[1] + "&current=temperature_2m,weather_code,is_day,wind_speed_10m")).getJSONObject("current");
            sky = Now.sky(o.getInt("weather_code"), o.optInt("is_day") == 1, o.optDouble("wind_speed_10m", 0));
            temp = (int) Math.round(o.getDouble("temperature_2m")); seoul = none; at = System.currentTimeMillis();
        } catch (Exception e) { Rec.add("날씨를 못 봄: " + e.getMessage()); }
    }
}
