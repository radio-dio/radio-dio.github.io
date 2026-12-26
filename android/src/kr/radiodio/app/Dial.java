package kr.radiodio.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** 방송 순서를 점으로. 큰 점은 이야기, 작은 점은 곡. 누르거나 끌면 그 자리로 */
final class Dial extends View {
    interface Pick { void pick(int i); }

    Plan plan;
    int at = -1, aim = -1, color;
    Pick pick;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    Dial(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }

    private float x(int i) { int n = plan.items.size(); return getWidth() * (0.05f + 0.9f * i / Math.max(1, n - 1)); }

    @Override protected void onDraw(Canvas c) {
        float my = getHeight() / 2f;
        p.setColor(0xff2c385c);
        c.drawRoundRect(0, my - 10 * d, getWidth(), my + 10 * d, 5 * d, 5 * d, p);
        p.setColor(0xff10172f);
        c.drawRoundRect(d, my - 9 * d, getWidth() - d, my + 9 * d, 4 * d, 4 * d, p);
        if (plan == null) return;
        for (int i = 0; i < plan.items.size(); i++) {
            Plan.Item it = plan.items.get(i);
            p.setColor(it.kind == Plan.TALK ? 0xfff6ead2 : it.slow ? 0xff8fa3d6 : color);
            p.setAlpha(i < at ? 95 : 255);
            c.drawCircle(x(i), my, (it.kind == Plan.TALK ? 6f : 3.2f) * d, p);
        }
        int k = aim >= 0 ? aim : at;
        if (k >= 0) { p.setColor(color); p.setAlpha(255); c.drawRoundRect(x(k) - 1.5f * d, my - 20 * d, x(k) + 1.5f * d, my + 20 * d, 2 * d, 2 * d, p); }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (plan == null || plan.items.isEmpty()) return false;
        int n = plan.items.size(), i = Math.max(0, Math.min(n - 1, Math.round((e.getX() / getWidth() - 0.05f) / 0.9f * (n - 1))));
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); aim = i; break;
            case MotionEvent.ACTION_MOVE: aim = i; break;
            case MotionEvent.ACTION_UP: aim = -1; performClick(); if (pick != null) pick.pick(i); break;
            default: aim = -1;
        }
        invalidate();
        return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}
