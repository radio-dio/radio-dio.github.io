package kr.radiodio.app;

import android.graphics.Canvas;
import android.graphics.Paint;

/** 큰 다이얼과 작은 손잡이 그림 */
final class Art {
    static final float SWEEP = 252;

    static float angle(int i, int n) { return n < 2 ? 0 : -SWEEP / 2 + SWEEP * i / (n - 1); }

    private static void disc(Canvas c, Paint p, float x, float y, float r, int color, int alpha) { p.setColor(color); p.setAlpha(alpha); c.drawCircle(x, y, r, p); }

    /** size: 정사각형 한 변. hand: 바늘 각도 */
    static void dial(Canvas c, Paint p, float x, float y, float size, Skin s, Plan plan, int at, float hand) {
        float r = size / 2, dot = r * 0.925f, big = r * 0.047f, small = r * 0.025f, rim = r * 0.765f;
        int n = plan == null ? 0 : plan.items.size();
        int faint = Skin.mix(s.body, s.ink, 0.55f), slow = s.dark ? 0xff9fb2f0 : 0xff3f4f8f;
        for (int i = 0; i < n; i++) {
            Plan.Item it = plan.items.get(i);
            c.save(); c.translate(x, y); c.rotate(angle(i, n));
            if (i == at) { disc(c, p, 0, -dot, big * 1.75f, Skin.CREAM, 255); disc(c, p, 0, -dot, big, 0xffb3262b, 255); }
            else if (it.kind == Plan.TALK) disc(c, p, 0, -dot, big, s.ink, 255);
            else disc(c, p, 0, -dot, small, it.slow ? slow : faint, 255);
            c.restore();
        }
        for (int i = 5; i >= 1; i--) disc(c, p, x, y + r * 0.05f, rim + r * 0.016f * i, Skin.mix(s.body, 0xff000000, 0.7f), 16);
        int base = s.dark ? Skin.mix(s.body, 0xffffffff, 0.16f) : 0xff1b2549;
        disc(c, p, x, y, rim, Skin.mix(base, 0xff000000, 0.42f), 255);
        p.setColor(Skin.mix(base, 0xffffffff, 0.07f)); p.setAlpha(255);
        for (int i = 0; i < 60; i++) { c.save(); c.translate(x, y); c.rotate(i * 6 + hand); c.drawRoundRect(-r * 0.018f, -rim + r * 0.008f, r * 0.018f, -rim + r * 0.085f, 0, 0, p); c.restore(); }
        for (int i = 0; i <= 10; i++) disc(c, p, x, y + r * 0.004f * i, rim * 0.89f - r * 0.004f * i, Skin.mix(Skin.mix(base, 0xffffffff, 0.2f), base, i / 10f), 255);
        c.save(); c.translate(x, y); c.rotate(hand);
        p.setColor(Skin.CREAM); p.setAlpha(255);
        c.drawRoundRect(-r * 0.019f, -rim * 0.82f, r * 0.019f, -rim * 0.57f, r * 0.019f, r * 0.019f, p);
        c.restore();
        disc(c, p, x, y, r * 0.355f, Skin.mix(base, 0xff000000, 0.42f), 255);
        disc(c, p, x, y, r * 0.3f, s.glow, 255);
    }

    /** 아래 메뉴 손잡이 */
    static void knob(Canvas c, Paint p, float x, float y, float r, Skin s, float turn, boolean open) {
        int base = s.dark ? Skin.mix(s.body, 0xffffffff, 0.18f) : 0xff26315a;
        for (int i = 4; i >= 1; i--) disc(c, p, x, y + r * 0.12f, r * (1 + 0.035f * i), Skin.mix(s.body, 0xff000000, 0.7f), 18);
        disc(c, p, x, y, r, Skin.mix(base, 0xff000000, 0.45f), 255);
        for (int i = 0; i <= 8; i++) disc(c, p, x - r * 0.02f * i, y - r * 0.028f * i, r * (0.9f - 0.055f * i), Skin.mix(base, 0xffffffff, 0.028f * i), 255);
        c.save(); c.translate(x, y); c.rotate(turn);
        p.setColor(open ? s.glow : Skin.CREAM); p.setAlpha(255);
        c.drawRoundRect(-r * 0.055f, -r * 0.8f, r * 0.055f, -r * 0.2f, r * 0.05f, r * 0.05f, p);
        c.restore();
    }
}
