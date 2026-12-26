package kr.radiodio.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 메뉴 손잡이. 열면 돌아간다 */
final class Knob extends View {
    Skin skin;
    private boolean open;
    private float turn;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Knob(Context c, Skin s) { super(c); skin = s; }

    void open(boolean on, boolean now) {
        if (on == open && !now) return;
        open = on;
        float to = on ? 135 : 0;
        if (now) { turn = to; invalidate(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(turn, to);
        a.setDuration(380);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { turn = (Float) v.getAnimatedValue(); invalidate(); } });
        a.start();
    }

    @Override protected void onDraw(Canvas c) { Art.knob(c, p, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * 0.42f, skin, turn, open); }
}
