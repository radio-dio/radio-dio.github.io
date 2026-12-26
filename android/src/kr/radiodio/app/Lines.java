package kr.radiodio.app;

import java.util.ArrayList;
import java.util.List;

/** 양쪽 정렬. 한글은 글자 사이에서 줄을 바꾸고, 남는 자리를 글자와 띄어쓰기에 고르게 나눈다 */
final class Lines {
    private static final String NO_START = ",.!?)]}」』〉》”’…·~%:;、。", NO_END = "([{「『〈《“‘";

    /** 한 줄: 글자 start~end, 글자마다의 왼쪽 자리 x */
    static final class Line { int start, end; float[] x; float width; boolean last; }

    /** k가 든 문장의 처음(end = false)이나 끝 */
    static int sentence(String s, int k, boolean end) {
        if (end) {
            for (; k < s.length(); k++) if (stop(s, k)) return k + 1;
            return s.length();
        }
        for (k--; k >= 0; k--) if (stop(s, k)) { k++; while (k < s.length() && s.charAt(k) == ' ') k++; return k; }
        return 0;
    }

    /** 뒤에 띄어쓰기가 오는 문장 부호(닫는 따옴표까지) */
    private static boolean stop(String s, int k) {
        if (k + 1 < s.length() && s.charAt(k + 1) != ' ') return false;
        while (k > 0 && "”’\"')".indexOf(s.charAt(k)) >= 0) k--;
        return ".?!…".indexOf(s.charAt(k)) >= 0;
    }

    private static boolean word(char c) { return c < 0x250 && (Character.isLetterOrDigit(c) || c == '\'' || c == '-'); }

    /** i 앞에서 줄을 바꿔도 되는지 */
    static boolean canBreak(String s, int i) {
        char a = s.charAt(i - 1), b = s.charAt(i);
        if (b == ' ' || Character.isLowSurrogate(b)) return false;
        if (NO_START.indexOf(b) >= 0 || NO_END.indexOf(a) >= 0) return false;
        return a == ' ' || !(word(a) && word(b));
    }

    static List<Line> of(String s, float[] w, float width, float em) {
        List<Line> out = new ArrayList<Line>();
        int i = 0, n = s.length();
        while (i < n) {
            while (i < n && s.charAt(i) == ' ') i++;
            if (i >= n) break;
            // 끝에 한두 글자만 다음 줄로 떨어지겠으면, 글자 사이를 조금 좁혀 이 줄에 담는다
            float left = 0, parts = 0;
            int stop = n;
            while (stop > i && s.charAt(stop - 1) == ' ') stop--;
            for (int k = i; k < stop; k++) { left += w[k]; if (k < stop - 1) parts += part(s, k); }
            if (left > width && left - width <= 0.045f * em * parts) { out.add(place(s, w, i, stop, width, em, false)); break; }
            float sum = 0;
            int j = i, good = -1;
            while (j < n) {
                if (j > i && canBreak(s, j)) good = j;
                if (s.charAt(j) != ' ' && sum + w[j] > width && j > i) break;
                sum += w[j++];
            }
            int end = j >= n ? n : good > i ? good : j, e = end;
            while (e > i && s.charAt(e - 1) == ' ') e--;
            out.add(place(s, w, i, e, width, em, end >= n));
            i = end;
        }
        return out;
    }

    private static Line place(String s, float[] w, int a, int b, float width, float em, boolean last) {
        Line l = new Line();
        l.start = a; l.end = b; l.last = last; l.x = new float[b - a];
        float sum = 0, parts = 0;
        for (int i = a; i < b; i++) { sum += w[i]; if (i < b - 1) parts += part(s, i); }
        float add = last || parts == 0 ? 0 : (width - sum) / parts;
        if (add > 0.2f * em) add = 0;            // 긴 영어 낱말 때문에 너무 벌어질 줄은 그대로 둔다
        float x = 0;
        for (int i = a; i < b; i++) { l.x[i - a] = x; x += w[i] + (i < b - 1 ? add * part(s, i) : 0); }
        l.width = x;
        return l;
    }

    /** 띄어쓰기는 글자 사이의 두 배까지만 더 받는다 */
    private static float part(String s, int i) { return Character.isLowSurrogate(s.charAt(i + 1)) ? 0 : s.charAt(i) == ' ' ? 2 : 1; }
}
