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

    Prose(Context c, float sp, int color, Typeface f, float lineHeight, float paraGap) {
        super(c);
        p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, c.getResources().getDisplayMetrics()));
        p.setColor(color); p.setTypeface(f);
        line = p.getTextSize() * lineHeight; gap = p.getTextSize() * paraGap;
    }

    void text(String s) {
        if (s.equals(getContentDescription())) return;
        setContentDescription(s);
        paras = s.isEmpty() ? new String[0] : s.split("\n+");
        laidWidth = -1;
        requestLayout(); invalidate();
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
                    c.drawText(s, k, k + (Character.isHighSurrogate(ch) && k + 1 < l.end ? 2 : 1), getPaddingLeft() + l.x[k - l.start], y + base, p);
                }
                y += line;
            }
        }
    }
}
