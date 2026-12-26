package kr.radiodio.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.session.MediaSession;

final class Notes {
    static final int AIR = 1;

    private static PendingIntent open(Context c, String ch) {
        Intent i = new Intent(c, MainActivity.class).setAction("open").putExtra("ch", ch).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
    }

    private static Notification.Action act(Context c, int icon, String name, String action) {
        PendingIntent p = PendingIntent.getService(c, 0, new Intent(c, Radio.class).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000);
        return new Notification.Action.Builder(Icon.createWithResource(c, icon), name, p).build();
    }

    static Notification air(Context c, String ch, String title, String sub, boolean playing, MediaSession s) {
        Compat.channel(c, "air", "방송 중", 2);
        Notification.MediaStyle style = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        if (s != null) style.setMediaSession(s.getSessionToken());
        return Compat.note(c, "air").setSmallIcon(R.drawable.ic_radio).setContentTitle(title).setContentText(sub).setContentIntent(open(c, ch))
            .setOngoing(playing).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC).setStyle(style)
            .addAction(act(c, R.drawable.ic_prev, "이전", Radio.PREV))
            .addAction(act(c, playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? "멈춤" : "재생", Radio.TOGGLE))
            .addAction(act(c, R.drawable.ic_next, "다음", Radio.NEXT)).build();
    }
}
