package kr.radiodio.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 정한 시각, 폰을 다시 켰을 때, 새 판을 깔았을 때 */
public final class Wake extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Rec.init(c);
        String a = i.getAction();
        if (a != null && a.startsWith(Alarms.FIRE)) {
            long at = i.getLongExtra("at", 0);
            String key = i.getStringExtra("key");
            Rec.add("알람 " + key + " (" + (System.currentTimeMillis() - at) / 1000 + "초 늦음) · 화면 " + (((android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive() ? "켜짐" : "꺼짐") + " · 앱 " + (Radio.me == null ? "쉬는 중" : "방송이 남아 있음"));
            if ("test".equals(key)) Station.prefs(c).edit().remove("test_at").apply();
            Intent s = new Intent(c, Radio.class).setAction(Radio.AIR).putExtra("ch", i.getStringExtra("ch")).putExtra("test", "test".equals(key));
            try { Compat.startService(c, s); } catch (RuntimeException e) {
                Rec.add("뒤에서 시작하지 못함: " + e);
                Notes.invite(c, i.getStringExtra("ch"), "누르면 방송을 시작해요");
            }
        } else Rec.add("다시 예약: " + a);
        Alarms.all(c);
    }
}
