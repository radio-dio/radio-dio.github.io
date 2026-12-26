package kr.radiodio.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 양쪽 정렬된 본문 */
final class Prose extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final float line, gap;
    private String[] paras = new String[0];
    private final List<List<Lines.Line>> laid = new ArrayList<List<Lines.Line>>();
    private int laidWidth = -1;
    private final int ink;
    private int from = -1, to = -1, para = -1;

    Prose(Context c, float sp, int color, Typeface f, float lineHeight, float paraGap) {
        super(c);
        p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, c.getResources().getDisplayMetrics()));
        ink = color; p.setTypeface(f);
        line = p.getTextSize() * lineHeight; gap = p.getTextSize() * paraGap;
    }

    void text(String s) {
        if (s.equals(getContentDescription())) return;
        setContentDescription(s);
        paras = s.isEmpty() ? new String[0] : s.split("\n+");
        laidWidth = -1; para = -1;
        requestLayout(); invalidate();
    }

    /** 읽는 문장을 밝힌다. done: 0~1, 0보다 작으면 모두 밝게. 문장이 바뀌면 그 세로 자리, 아니면 -1 */
    int read(float done) {
        if (done < 0 || paras.length == 0) { if (para >= 0) { para = -1; invalidate(); } return -1; }
        int all = 0;
        for (String s : paras) for (int i = 0; i < s.length(); i++) if (s.charAt(i) != ' ') all++;
        int want = Math.min(all - 1, (int) (done * all)), n = 0;
        for (int i = 0; i < paras.length; i++) for (int k = 0; k < paras[i].length(); k++) if (paras[i].charAt(k) != ' ' && n++ == want) {
            int a = Lines.sentence(paras[i], k, false), b = Lines.sentence(paras[i], k, true);
            if (i == para && a == from) return -1;
            para = i; from = a; to = b;
            invalidate();
            float y = getPaddingTop();
            for (int j = 0; j < i && j < laid.size(); j++) y += laid.get(j).size() * line + gap;
            if (i < laid.size()) for (Lines.Line l : laid.get(i)) { if (l.end > a) break; y += line; }
            return (int) y;
        }
        return -1;
    }

    private void lay(int width) {
        if (width == laidWidth) return;
        laidWidth = width; laid.clear();
        for (String s : paras) {
            float[] w = new float[s.length()];
            p.getTextWidths(s, w);
            laid.add(Lines.of(s, w, width, p.getTextSize()));
        }
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws);
        lay(Math.max(1, w - getPaddingLeft() - getPaddingRight()));
        float h = getPaddingTop() + getPaddingBottom();
        for (int i = 0; i < laid.size(); i++) h += laid.get(i).size() * line + (i > 0 ? gap : 0);
        setMeasuredDimension(w, resolveSize((int) Math.ceil(h), hs));
    }

    @Override protected void onDraw(Canvas c) {
        float y = getPaddingTop(), base = (line - p.descent() - p.ascent()) / 2;
        for (int i = 0; i < laid.size(); i++) {
            if (i > 0) y += gap;
            String s = paras[i];
            for (Lines.Line l : laid.get(i)) {
                for (int k = l.start; k < l.end; k++) {
                    char ch = s.charAt(k);
                    if (ch == ' ' || Character.isLowSurrogate(ch)) continue;
                    p.setColor(para < 0 || i == para && k >= from && k < to ? ink : Skin.mix(ink, 0xff141c37, 0.38f));
                    c.drawText(s, k, k + (Character.isHighSurrogate(ch) && k + 1 < l.end ? 2 : 1), getPaddingLeft() + l.x[k - l.start], y + base, p);
                }
                y += line;
            }
        }
    }
}
