package kr.radiodio.app;

/** 라디오 몸통 색. 채널마다 따로 고른다 */
final class Skin {
    static final int NAVY = 0xff141c37, CREAM = 0xfff6ead2;
    static final String[] NAMES = {"분홍", "민트", "노랑", "하늘", "연보라", "자두", "숲", "한밤"};
    private static final int[] BODY = {0xfff0a19b, 0xff7fd1c2, 0xfff0cd78, 0xff9cc4e8, 0xffc3b1e6, 0xff4b2840, 0xff1f4a42, 0xff232d57};
    private static final int[] GLOW = {0xfff3a6a0, 0xff7fd1c2, 0xfff2cf7a, 0xffa3caec, 0xffcbbbea, 0xfff3a6a0, 0xff8fd9c4, 0xffa9b9f2};
    static final int COUNT = 8;

    /** 몸통, 그 위의 글자, 화면 안과 재생 단추의 강조색, 본문 화면 바탕 */
    final int body, ink, glow, screen;
    final boolean dark;

    Skin(int i) {
        i = i < 0 || i >= COUNT ? 0 : i;
        body = BODY[i]; glow = GLOW[i]; dark = i >= 5;
        ink = dark ? CREAM : NAVY;
        screen = dark ? mix(body, 0xff000000, 0.55f) : NAVY;
    }

    /** Night는 자기 전에 눈부시지 않게 어두운 자두색부터 */
    static int first(String ch) { return ch.equals("drive") ? 1 : ch.equals("space") ? 4 : ch.equals("now") ? 2 : 5; }
    static int color(int i) { return BODY[i]; }

    static int mix(int a, int b, float t) {
        int r = 0xff;
        for (int s = 16; s >= 0; s -= 8) r = r << 8 | Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t);
        return r;
    }

    static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); }
    private static double lum(int c) {
        double[] k = {0.2126, 0.7152, 0.0722}; double l = 0;
        for (int i = 0; i < 3; i++) { double v = (c >> 16 - 8 * i & 255) / 255.0; l += k[i] * (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4)); }
        return l;
    }
}
