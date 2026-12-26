package kr.radiodio.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 채널 고르기. 홈 안의 알약이 미끄러지고, 누르거나 옆으로 밀어서 고른다 */
final class Slide extends FrameLayout {
    interface Pick { void pick(int i); }

    private final TextView[] names;
    private final View pill;
    private final int on, off, pad;
    private final Pick pick;
    private int at, from, aim;

    /** from: 바로 앞에 있던 자리. 거기서부터 미끄러져 온다 */
    Slide(Context c, TextView[] names, int from, int at, int track, int glow, int on, int off, final Pick pick) {
        super(c);
        this.names = names; this.at = at; this.from = from; this.aim = at; this.on = on; this.off = off; this.pick = pick;
        float d = getResources().getDisplayMetrics().density;
        pad = Math.round(3 * d);
        setPadding(pad, pad, pad, pad);
        setBackground(round(track, 26 * d));
        pill = new View(c); pill.setBackground(round(glow, 23 * d));
        addView(pill, new LayoutParams(0, -1));
        LinearLayout row = new LinearLayout(c);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            names[i].setGravity(Gravity.CENTER);
            names[i].setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { if (k != Slide.this.at) pick.pick(k); } });
            row.addView(names[i], new LinearLayout.LayoutParams(0, -1, 1));
        }
        addView(row, new LayoutParams(-1, -1));
        paint(at);
    }

    private static GradientDrawable round(int color, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(r); return g; }

    private void paint(int k) { for (int i = 0; i < names.length; i++) { names[i].setTextColor(i == k ? on : off); names[i].setSelected(i == at); } }

    private float cell() { return (getWidth() - 2f * pad) / names.length; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        final int c = Math.round(cell());
        post(new Runnable() { @Override public void run() { pill.setLayoutParams(new LayoutParams(c, -1)); } });
        pill.setTranslationX((start >= 0 ? start : from) * cell());
        if (start >= 0 || from != at) pill.animate().translationX(at * cell()).setDuration(260);
        from = at; start = -1;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float c = cell(), x = e.getX() - pad;
        int k = Math.max(0, Math.min(names.length - 1, (int) (x / c)));
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                aim = at; pill.animate().cancel();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getEventTime() - e.getDownTime() < 90) return true;           // 짧게 누른 것은 떼는 자리로 미끄러진다
                pill.setTranslationX(Math.max(0, Math.min(c * (names.length - 1), x - c / 2)));
                if (k != aim) { aim = k; paint(k); Buzz.tick(getContext()); }
                return true;
            case MotionEvent.ACTION_UP:
                if (k != at) { if (k != aim) Buzz.tick(getContext()); start = pill.getTranslationX() / c; pick.pick(k); return true; }
            default:
                paint(at); pill.animate().translationX(at * c).setDuration(200);
                return true;
        }
    }

    /** 손을 뗀 자리(칸 단위). 새로 그린 화면이 여기서부터 잇는다 */
    static float start = -1;
}
