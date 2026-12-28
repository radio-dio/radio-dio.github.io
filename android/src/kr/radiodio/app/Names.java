package kr.radiodio.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 곡 이름은 파일명이 기준이다. 태그는 파일명에 없는 것을 채울 때만 쓴다(웹 라디오의 nameOf와 같은 규칙) */
final class Names {
    private static final Pattern NUM = Pattern.compile("^(?:\\d{1,2}-\\d{1,3}[\\s._-]+|\\d{1,3}\\s*[._)-]+\\s*|0\\d{1,2}\\s+|\\d{2}\\s+(?=\\S))");
    private static final Pattern NONE = Pattern.compile("^(?:track|audio|music|unknown|untitled|트랙|제목 없음|곡)?[\\s_.-]*\\d*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HASH = Pattern.compile("^[0-9a-f-]{16,}$", Pattern.CASE_INSENSITIVE);

    static String plain(String x) {
        return x == null ? "" : Normalizer.normalize(x, Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** {제목, 가수} */
    static String[] of(String path, String tagTitle, String tagArtist) {
        String tt = clean(tagTitle), ta = clean(tagArtist), p = Normalizer.normalize(path, Normalizer.Form.NFC);
        int cut = p.lastIndexOf('/');
        String dir = cut < 0 ? "" : p.substring(p.lastIndexOf('/', cut - 1) + 1, cut), file = p.substring(cut + 1).replaceAll("\\.[^.]+$", "");
        String base = (file.matches("(?s).*\\s.*") ? file : file.replace('_', ' ')).trim();
        if (plain(tt).isEmpty() || !plain(tt).equals(plain(base))) {
            Matcher m = NUM.matcher(base);
            if (m.find()) {
                String m0 = m.group(), num = m0.replaceAll("^\\D*(\\d+).*$", "$1").trim();
                boolean title = m0.matches("^\\d{2}\\s+$") && num.charAt(0) != '0' && tt.startsWith(num);
                String rest = base.substring(m.end()).trim();
                if (!title && !rest.isEmpty()) base = rest;
            }
        }
        if (base.isEmpty() || NONE.matcher(base).matches() || HASH.matcher(base).matches())
            return new String[]{!tt.isEmpty() ? tt : !base.isEmpty() ? base : file, ta};
        String[] m = base.split("\\s+[-–—]\\s+");
        if (m.length < 2) return new String[]{base, ta};
        List<String> who = new ArrayList<String>();
        if (!plain(ta).isEmpty()) who.add(plain(ta));
        if (!plain(dir).isEmpty()) who.add(plain(dir));
        String last = plain(m[m.length - 1]);
        StringBuilder b = new StringBuilder();
        boolean back = !last.isEmpty() && who.contains(last) && !who.contains(plain(m[0]));
        for (int i = back ? 0 : 1; i < (back ? m.length - 1 : m.length); i++) b.append(b.length() > 0 ? " - " : "").append(m[i]);
        return new String[]{b.toString(), back ? m[m.length - 1] : m[0]};
    }

    private static String clean(String s) { return s == null || s.equals("<unknown>") ? "" : s.trim(); }

    /** 라이브·리마스터 같은 꼬리를 뗀 제목 */
    static String title(Song s) {
        String t = plain(s.title.replaceAll("\\([^()]*\\)|\\[[^\\[\\]]*\\]", " ").replaceAll("(?i)\\s-\\s.*\\b(?:live|remaster(?:ed)?|version|ver|mix|edit)\\b.*$", ""));
        return t.isEmpty() ? plain(s.title) : t;
    }

    /** 같은 노래를 묶는 이름. 앨범과 모음집에 따로 든 파일, 라이브·리마스터판을 하나로 본다. 가수를 모르면 파일마다 따로 */
    static String same(Song s) {
        String w = who(s);
        return w.startsWith("key:") ? w : w + "|" + title(s);
    }

    /** 같은 가수를 묶는 이름. 괄호 속 다른 이름과 feat.는 뗀다 */
    static String who(Song s) {
        String main = s.artist.split("(?i)\\s*(?:[,;]|\\s(?:feat|ft)\\b\\.?|\\((?:feat|ft|with)\\b)")[0 ];
        String a = plain(main.replaceAll("\\([^()]*\\)", ""));
        if (a.isEmpty()) a = plain(main);
        return a.isEmpty() ? "key:" + s.path : a;
    }
}
