package kr.radiodio.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/** 홈 화면 위젯의 그림. 앱과 같은 몸통 색, 본문 화면, 채널 알약, 작은 다이얼. 몸통 바탕은 레이아웃이 칠한다 */
final class Face {
    /** 가장자리, 다이얼 자리의 너비(dp). res/layout/widget.xml과 같이 바꿀 것 */
    static final float PAD = 8, KEY = 78;
    /** 본문 화면에서 채널 줄이 차지하는 몫. 역시 widget.xml의 무게와 같게 */
    static final float TABS = 0.46f;
    static final String[] KEYS = {"night", "drive", "space", "now"}, NAMES = {"Night", "Drive", "Lit", "Now"};
    private static final int MUTE = 0xffa7adc3, DARK = 0xff14202a;

    /** 위젯에 보일 것 */
    static final class Card {
        String ch = "night", title = "", sub = "";
        boolean air;
        int skin, at = -1;
        Plan plan;

        String key() { return ch + "|" + skin + "|" + air + "|" + title + "|" + sub + "|" + at + "|" + (plan == null ? 0 : plan.items.size()); }
    }

    /** w, h: 위젯 크기(dp). d: 1dp의 픽셀 수. scale: 폰의 글자 크기 배율 */
    static void draw(Canvas c, float w, float h, float d, float scale, Card k, Typeface bold, Typeface body) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Skin s = new Skin(k.skin);
        float z = Math.max(0.9f, Math.min(1.15f, scale));
        float l = PAD * d, t = PAD * d, r = (w - PAD - KEY) * d, b = (h - PAD) * d, hs = b - t, cut = t + hs * TABS;
        p.setColor(s.screen);
        c.drawRoundRect(l, t, r, b, 18 * d, 18 * d, p);

        // 채널 넷. 지금 것은 앱처럼 알약으로
        float in = 5 * d, cell = (r - l - 2 * in) / 4, ph = Math.min(28 * d, cut - t - 5 * d), py = t + 5 * d, size = Math.min(13.5f * z, cell / d * 0.27f) * d;
        p.setTypeface(bold); p.setTextSize(size);
        for (int i = 0; i < 4; i++) {
            float x = l + in + cell * i;
            boolean on = KEYS[i].equals(k.ch);
            if (on) { p.setColor(s.glow); c.drawRoundRect(x, py, x + cell, py + ph, ph / 2, ph / 2, p); }
            p.setColor(on ? DARK : MUTE);
            c.drawText(NAMES[i], x + (cell - p.measureText(NAMES[i])) / 2, py + ph / 2 + size * 0.36f, p);
        }

        // 제목과 그 아래 한 줄. 낮은 칸에서는 한 줄에 함께
        float x = l + 16 * d, room = r - 14 * d - x, top = py + ph, left = b - top;
        float big = Math.min(17 * z, left / d * 0.42f) * d, small = 12.5f * z * d;
        big = Math.max(big, 14 * d);
        if (k.sub.isEmpty()) line(c, p, bold, big, Skin.CREAM, k.title, x, top + left / 2 + big * 0.33f, room);
        else if (left >= big * 1.2f + small * 1.35f + 5 * d) {
            float y = top + (left - big * 1.2f - small * 1.35f) / 2 - 1 * d;
            line(c, p, bold, big, Skin.CREAM, k.title, x, y + big * 0.95f, room);
            line(c, p, body, small, MUTE, k.sub, x, y + big * 1.2f + small * 1.05f, room);
        } else {
            float y = top + left / 2 + big * 0.33f, used = line(c, p, bold, big, Skin.CREAM, k.title, x, y, room);
            if (room - used > 48 * d) line(c, p, body, small, MUTE, k.sub, x + used + 8 * d, y, room - used - 8 * d);
        }

        dial(c, p, (w - PAD - KEY / 2 + 2) * d, h / 2 * d, Math.min(KEY + 2, h - 8) * d, s, k);
    }

    /** 한 줄에 들어갈 만큼만 쓰고, 쓴 너비를 준다 */
    private static float line(Canvas c, Paint p, Typeface f, float size, int color, String s, float x, float y, float room) {
        p.setTypeface(f); p.setTextSize(size); p.setColor(color);
        if (p.measureText(s) > room) {
            int n = s.length();
            while (n > 0 && p.measureText(s.substring(0, n).trim() + "…") > room) n = s.offsetByCodePoints(n, -1);
            s = s.substring(0, n).trim() + "…";
        }
        c.drawText(s, x, y, p);
        return p.measureText(s);
    }

    /** 앱의 큰 다이얼을 줄인 것. 가운데 단추는 누르기 좋게 더 크다 */
    private static void dial(Canvas c, Paint p, float x, float y, float size, Skin s, Card k) {
        float r = size / 2, dot = r * 0.93f, rim = r * 0.8f;
        int n = k.plan == null ? 0 : k.plan.items.size(), faint = Skin.mix(s.body, s.ink, 0.55f), slow = s.dark ? 0xff9fb2f0 : 0xff3f4f8f;
        for (int i = 0; i < n && k.plan.scene == null; i++) {
            Plan.Item it = k.plan.items.get(i);
            c.save(); c.translate(x, y); c.rotate(Art.angle(i, n));
            if (i == k.at) { disc(c, p, 0, -dot, r * 0.085f, Skin.CREAM); disc(c, p, 0, -dot, r * 0.052f, 0xffb3262b); }
            else disc(c, p, 0, -dot, it.kind == Plan.TALK ? r * 0.052f : r * 0.03f, it.kind == Plan.TALK ? s.ink : it.slow ? slow : faint);
            c.restore();
        }
        int base = s.dark ? Skin.mix(s.body, 0xffffffff, 0.16f) : 0xff1b2549;
        float hand = n == 0 || k.plan.scene != null || k.at < 0 ? -Art.SWEEP / 2 : Art.angle(k.at, n);
        disc(c, p, x, y, rim, Skin.mix(base, 0xff000000, 0.42f));
        disc(c, p, x, y, rim * 0.95f, base);
        c.save(); c.translate(x, y); c.rotate(hand);
        p.setColor(Skin.CREAM);
        c.drawRoundRect(-r * 0.026f, -rim * 0.9f, r * 0.026f, -rim * 0.7f, r * 0.026f, r * 0.026f, p);
        c.restore();
        disc(c, p, x, y, rim * 0.62f, s.glow);
        p.setColor(0xff2a1416);
        float u = rim * 0.62f / 24;                          // 앱의 재생 그림(24칸)과 같은 모양
        if (k.air) {
            c.drawRect(x - 9 * u, y - 10 * u, x - 2.5f * u, y + 10 * u, p);
            c.drawRect(x + 2.5f * u, y - 10 * u, x + 9 * u, y + 10 * u, p);
        } else {
            Path q = new Path();
            q.moveTo(x - 7 * u, y - 11 * u); q.lineTo(x + 12 * u, y); q.lineTo(x - 7 * u, y + 11 * u); q.close();
            c.drawPath(q, p);
        }
    }

    private static void disc(Canvas c, Paint p, float x, float y, float r, int color) { p.setColor(color); c.drawCircle(x, y, r, p); }
}
