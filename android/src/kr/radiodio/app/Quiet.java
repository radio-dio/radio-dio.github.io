package kr.radiodio.app;

/** 소리를 차례로 받아, 마지막으로 말소리가 난 뒤가 몇 밀리초인지 센다. 10밀리초마다의 크기로 본다 */
final class Quiet {
    static final double LOUD = Math.pow(10, -45 / 20.0);
    private final int step, rate;
    private double sum;
    private int in;
    private long all, last;

    Quiet(int rate) { this.rate = rate; step = Math.max(1, rate / 100); }

    void add(double v) {
        all++; sum += v * v;
        if (++in < step) return;
        if (Math.sqrt(sum / in) > LOUD) last = all;
        sum = 0; in = 0;
    }

    /** 말소리가 아예 없으면 0(믿지 않는다) */
    int ms() { return last == 0 ? 0 : (int) ((all - last) * 1000 / rate); }
}
