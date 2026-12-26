package kr.radiodio.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** 큰 다이얼. 돌리면 방송 순서가 한 칸씩 넘어가고, 둘레의 점을 눌러도 옮겨진다 */
final class Dial extends View {
    interface Pick { void aim(int i); void pick(int i); }

    Skin skin = new Skin(0);
    Pick pick;
    private Plan plan;
    private int at = -1, aim = -1, from;
    private float hand = -Art.SWEEP / 2, turned, last, downX, downY;
    private boolean turning;
    private ValueAnimator move;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Dial(Context c) { super(c); }

    float size() { return Math.min(getWidth(), getHeight()); }

    void show(Plan q, int i) {
        boolean same = q == plan && i == at;
        plan = q; at = i;
        if (!same && !turning) { glide(q == null || i < 0 ? -Art.SWEEP / 2 : Art.angle(i, q.items.size())); invalidate(); }
    }

    private void glide(final float to) {
        if (move != null) move.cancel();
        if (Math.abs(to - hand) < 0.5f) { hand = to; invalidate(); return; }
        move = ValueAnimator.ofFloat(hand, to);
        move.setDuration(320);
        move.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { hand = (Float) a.getAnimatedValue(); invalidate(); } });
        move.start();
    }

    @Override protected void onDraw(Canvas c) { Art.dial(c, p, getWidth() / 2f, getHeight() / 2f, size(), skin, plan, aim >= 0 ? aim : at, hand); }

    private float deg(MotionEvent e) { return (float) Math.toDegrees(Math.atan2(e.getX() - getWidth() / 2f, getHeight() / 2f - e.getY())); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (plan == null || plan.items.isEmpty()) return false;
        int n = plan.items.size();
        float r = (float) Math.hypot(e.getX() - getWidth() / 2f, e.getY() - getHeight() / 2f), slop = 10 * getResources().getDisplayMetrics().density;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (r > size() / 2 * 1.08f) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                if (move != null) move.cancel();
                downX = e.getX(); downY = e.getY(); last = deg(e); turned = 0; from = Math.max(0, at); turning = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!turning && Math.hypot(e.getX() - downX, e.getY() - downY) < slop) return true;
                turning = true;
                float d = deg(e) - last;
                if (d > 180) d -= 360; else if (d < -180) d += 360;
                last = deg(e);
                float a = Art.angle(from, n);
                turned = Math.max(-Art.SWEEP / 2 - a, Math.min(Art.SWEEP / 2 - a, turned + d));
                hand = a + turned;
                int i = n < 2 ? 0 : Math.max(0, Math.min(n - 1, Math.round((hand + Art.SWEEP / 2) / Art.SWEEP * (n - 1))));
                if (i != (aim >= 0 ? aim : from)) { performHapticFeedback(4); if (pick != null) pick.aim(i); }      // 4 = 한 칸 넘어가는 톡
                aim = i;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                int go = -1;
                if (turning) go = aim;
                else if (r > size() / 2 * 0.8f) {
                    float k = (deg(e) + Art.SWEEP / 2) / Art.SWEEP * (n - 1);
                    if (k > -0.6f && k < n - 0.4f) go = Math.max(0, Math.min(n - 1, Math.round(k)));
                }
                turning = false; aim = -1;
                if (go >= 0 && go != at) { performClick(); at = go; if (pick != null) pick.pick(go); } else if (pick != null) pick.aim(-1);
                glide(Art.angle(Math.max(0, at), n)); invalidate();
                return true;
            default:
                turning = false; aim = -1; if (pick != null) pick.aim(-1); glide(Art.angle(Math.max(0, at), n)); invalidate();
                return true;
        }
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}
