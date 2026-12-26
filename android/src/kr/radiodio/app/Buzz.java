package kr.radiodio.app;

import android.content.Context;
import android.os.Vibrator;
import android.provider.Settings;

import java.lang.reflect.Method;

/** 손에 오는 진동. 폰의 터치 진동 설정에 기대지 않고 모터를 직접 울린다 */
final class Buzz {
    static final int OFF = 0, SOFT = 1, STRONG = 2;
    private static Object soft, strong, usage;
    private static Method go;
    private static boolean ready, told;

    static int level(Context c) { return Station.prefs(c).getInt("buzz", STRONG); }

    private static void prepare() throws ReflectiveOperationException {
        if (ready) return;
        ready = true;
        Class<?> e = Class.forName("android.os.VibrationEffect"), a = Class.forName("android.os.VibrationAttributes");
        Method one = e.getMethod("createOneShot", long.class, int.class);
        soft = one.invoke(null, 16L, 130);
        strong = one.invoke(null, 30L, 255);
        usage = a.getMethod("createForUsage", int.class).invoke(null, 19);          // 19 = 매체. 터치 진동을 꺼 둔 폰에서도 울린다
        go = Vibrator.class.getMethod("vibrate", e, a);
    }

    static void tick(Context c) {
        int n = level(c);
        if (n == OFF) return;
        Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        try { prepare(); if (go != null) { go.invoke(v, n == SOFT ? soft : strong, usage); return; } }
        catch (Exception e) { if (!told) { told = true; Rec.add("진동: " + (e.getCause() == null ? e : e.getCause())); } }
        try { v.vibrate(n == SOFT ? 16 : 30); } catch (RuntimeException ignored) { }
    }

    /** 기록에 남길 한 줄 */
    static String about(Context c) {
        Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        String amp = "모름";
        try { amp = String.valueOf(Vibrator.class.getMethod("hasAmplitudeControl").invoke(v)); } catch (ReflectiveOperationException ignored) { }
        return "진동 장치 " + v.hasVibrator() + ", 세기 조절 " + amp + ", 폰의 터치 진동 " + Settings.System.getInt(c.getContentResolver(), "haptic_feedback_enabled", -1);
    }
}
