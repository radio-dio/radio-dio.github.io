package kr.radiodio.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;

/** 홈 화면 위젯(4×1). 채널을 누르면 위젯에서 채널만 바뀌고, 다이얼은 고른 채널을 듣던 자리부터 재생·멈춤. 앱은 제목을 눌러야만 열린다 */
public final class Widget extends AppWidgetProvider {
    private static final String PICK = "kr.radiodio.app.PICK";
    private static final int[] TABS = {R.id.night, R.id.drive, R.id.space, R.id.now};
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static String last;
    private static Typeface bold, body;

    /** 채널을 누름. 앱은 열지 않는다 */
    @Override public void onReceive(Context c, Intent i) {
        if (!PICK.equals(i.getAction())) { super.onReceive(c, i); return; }
        Context a = c.getApplicationContext();
        Rec.init(a);
        if (!Station.choose(a, i.getStringExtra("ch"))) return;
        draw(a, false);
        look(a);
    }

    /** 한 시간마다, 그리고 홈 화면에 놓을 때 */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Context a = c.getApplicationContext();
        Rec.init(a);
        draw(a, true);
        look(a);
    }

    /** 지금 채널에 새 회가 있으면 그 제목으로 */
    private void look(final Context a) {
        final PendingResult done = goAsync();
        final Thread look = new Thread() { @Override public void run() {
            try { Station.glance(a); } catch (Exception e) { Rec.add("위젯이 새 회를 못 봄: " + e.getMessage()); }
            draw(a, false);
        } };
        look.start();
        new Thread() { @Override public void run() { try { look.join(8000); } catch (InterruptedException ignored) { } done.finish(); } }.start();     // 이 안에 답하지 않으면 폰이 앱을 닫는다
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        Rec.init(c);
        float[] s = size(o);
        Rec.add("위젯 크기 " + Math.round(s[0]) + "×" + Math.round(s[1]));
        draw(c, true);
    }

    @Override public void onEnabled(Context c) { Rec.init(c); Rec.add("위젯을 놓음"); }

    /** 세로 화면에서의 크기(dp) */
    private static float[] size(Bundle o) {
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return new float[]{w < 100 ? 340 : Math.min(w, 700), h < 40 ? 84 : Math.min(h, 200)};
    }

    /** 지금 상태로 다시 그린다. 달라진 것이 없으면 그대로 둔다. 어느 스레드에서 불러도 된다 */
    static void draw(Context c, final boolean force) {
        final Context a = c.getApplicationContext();
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post(new Runnable() { @Override public void run() { draw(a, force); } }); return; }
        Face.Card k = Station.card(a);
        String key = k.key();
        if (!force && key.equals(last)) return;
        last = key;
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(a);
            if (m == null) return;
            for (int id : m.getAppWidgetIds(new ComponentName(a, Widget.class))) m.updateAppWidget(id, view(a, k, size(m.getAppWidgetOptions(id))));
        } catch (RuntimeException e) { Rec.add("위젯을 그리지 못함: " + e); }
    }

    private static RemoteViews view(Context c, Face.Card k, float[] s) {
        if (bold == null) { bold = Typeface.createFromAsset(c.getAssets(), "bold.otf"); body = Typeface.createFromAsset(c.getAssets(), "body.otf"); }
        float d = Math.min(3, c.getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(Math.round(s[0] * d), Math.round(s[1] * d), Bitmap.Config.ARGB_8888);
        Face.draw(new Canvas(b), s[0], s[1], d, c.getResources().getConfiguration().fontScale, k, bold, body);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setInt(R.id.body, "setColorFilter", Skin.color(k.skin));
        v.setImageViewBitmap(R.id.face, b);
        for (int i = 0; i < 4; i++) {
            v.setOnClickPendingIntent(TABS[i], pick(c, 20 + i, Face.KEYS[i]));
            v.setContentDescription(TABS[i], Face.NAMES[i] + (Face.KEYS[i].equals(k.ch) ? ", 지금 채널" : " 고르기"));
        }
        v.setOnClickPendingIntent(R.id.open, open(c, 24));
        v.setContentDescription(R.id.open, k.title + (k.sub.isEmpty() ? "" : ", " + k.sub) + ". 앱 열기");
        v.setOnClickPendingIntent(R.id.play, Compat.service(c, 25, new Intent(c, Radio.class).setAction(Radio.TAP)));
        v.setContentDescription(R.id.play, k.air ? "멈춤" : "재생");
        return v;
    }

    private static PendingIntent pick(Context c, int code, String ch) {
        Intent i = new Intent(c, Widget.class).setAction(PICK).putExtra("ch", ch).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
    }

    /** 앱은 위젯에서 고른 채널로 열린다(MainActivity.follow) */
    private static PendingIntent open(Context c, int code) {
        Intent i = new Intent(c, MainActivity.class).setAction("widget").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
    }
}
