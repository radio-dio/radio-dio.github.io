package kr.radiodio.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.widget.TextView;

/** 빌드 틀(안드로이드 6)에 없는 것들을 이름으로 부른다. 앱은 안드로이드 13 이상에서만 깔린다 */
final class Compat {
    static void startService(Context c, Intent i) {
        try { Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); }
        catch (java.lang.reflect.InvocationTargetException e) { throw new RuntimeException(String.valueOf(e.getCause())); }
        catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    /** 위젯에서 앱을 열지 않고 방송을 틀 때 */
    static PendingIntent service(Context c, int code, Intent i) {
        try { return (PendingIntent) PendingIntent.class.getMethod("getForegroundService", Context.class, int.class, Intent.class, int.class).invoke(null, c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000); }
        catch (ReflectiveOperationException e) { return PendingIntent.getService(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000); }
    }

    static void foreground(Service s, int id, Notification n) {
        try { Service.class.getMethod("startForeground", int.class, Notification.class, int.class).invoke(s, id, n, 2); }   // 2 = 음악 재생
        catch (java.lang.reflect.InvocationTargetException e) { throw new RuntimeException(String.valueOf(e.getCause())); }
        catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    static void channel(Context c, String id, String name, int importance) {
        try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object o = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(id, name, importance);
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), o);
        } catch (ReflectiveOperationException e) { Rec.add("알림 갈래: " + e); }
    }

    static Notification.Builder note(Context c, String channel) {
        try { return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, channel); }
        catch (ReflectiveOperationException e) { return new Notification.Builder(c); }
    }

    /** 양쪽 정렬 */
    static void justify(TextView v) {
        try { TextView.class.getMethod("setJustificationMode", int.class).invoke(v, 1); } catch (ReflectiveOperationException ignored) { }
    }
}
