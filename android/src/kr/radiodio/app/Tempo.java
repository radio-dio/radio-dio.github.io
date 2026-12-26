package kr.radiodio.app;

/** 빠르기·소리 크기·밀도 재기. 웹 라디오의 tempo.js와 같은 셈 */
final class Tempo {
    int bpm;
    double rms, density;

    private static final int N = 1024, H = 128;
    private static final int[] REV = new int[N];
    private static final double[] COS = new double[N / 2], SIN = new double[N / 2];
    static {
        for (int i = 1, j = 0; i < N; i++) {
            int bit = N >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            REV[i] = j;
        }
        for (int k = 0; k < N / 2; k++) { COS[k] = Math.cos(-2 * Math.PI * k / N); SIN[k] = Math.sin(-2 * Math.PI * k / N); }
    }

    private static void fft(double[] re, double[] im) {
        for (int i = 1; i < N; i++) {
            int j = REV[i];
            if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= N; len <<= 1) {
            int half = len >> 1, step = N / len;
            for (int i = 0; i < N; i += len) for (int k = 0, w = 0; k < half; k++, w += step) {
                int a = i + k, b = a + half;
                double cr = COS[w], ci = SIN[w], xr = re[b] * cr - im[b] * ci, xi = re[b] * ci + im[b] * cr;
                re[b] = re[a] - xr; im[b] = im[a] - xi; re[a] += xr; im[a] += xi;
            }
        }
    }

    private static float[] onsets(float[] x, int n, int sr) {
        int bins = N / 2, frames = Math.max(0, (n - N) / H), kMax = Math.min(bins, (int) Math.floor(8000.0 / ((double) sr / N)));
        double[] win = new double[N], re = new double[N], im = new double[N];
        for (int i = 0; i < N; i++) win[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / N);
        float[] prev = new float[bins], cur = new float[bins], env = new float[frames];
        double[][] mag = new double[2][bins];
        for (int f = 0; f < frames; f += 2) {
            int o = f * H;
            boolean two = f + 1 < frames;
            for (int i = 0; i < N; i++) { re[i] = x[o + i] * win[i]; im[i] = two ? x[o + H + i] * win[i] : 0; }
            fft(re, im);
            for (int k = 1; k < kMax; k++) {
                double xr = re[k], xi = im[k], yr = re[N - k], yi = im[N - k];
                double ar = xr + yr, ai = xi - yi, br = xr - yr, bi = xi + yi;
                mag[0][k] = 0.5 * Math.sqrt(ar * ar + ai * ai);
                mag[1][k] = 0.5 * Math.sqrt(br * br + bi * bi);
            }
            for (int q = 0; q < (two ? 2 : 1); q++) {
                double s = 0;
                for (int k = 1; k < kMax; k++) {
                    float m = (float) Math.log1p(100 * mag[q][k]);
                    cur[k] = m;
                    float d = m - prev[k];
                    if (d > 0 && f + q > 0) s += d;
                }
                env[f + q] = (float) s;
                float[] t = prev; prev = cur; cur = t;
            }
        }
        int w = (int) Math.round(0.4 * sr / H);
        float[] out = new float[frames];
        double acc = 0;
        for (int f = 0; f < frames; f++) {
            acc += env[f];
            if (f >= w) acc -= env[f - w];
            out[f] = (float) Math.max(0, env[f] - acc / Math.min(f + 1, w));
        }
        return out;
    }

    private static double at(double[] ac, double lag) {
        int i = (int) Math.floor(lag);
        double f = lag - i;
        return i + 1 >= ac.length ? 0 : ac[i] * (1 - f) + ac[i + 1] * f;
    }

    private static double score(double[] ac, double fr, double bpm) {
        double L = 60 * fr / bpm, lg = Math.log(bpm / 100) / Math.log(2);
        return (at(ac, L) + 0.5 * at(ac, 2 * L) + 0.25 * at(ac, 4 * L)) * Math.exp(-0.5 * lg * lg);
    }

    /** x: 곡 가운데 한 대목(모노) */
    static Tempo of(float[] x, int len, int sr) {
        int n = Math.min(len, 60 * sr);
        double sq = 0;
        for (int i = 0; i < n; i++) sq += (double) x[i] * x[i];
        float[] env = onsets(x, n, sr);
        double fr = (double) sr / H;
        int maxLag = Math.min((int) Math.ceil(4 * 60 * fr / 50) + 2, env.length - 2);
        if (maxLag < 10) return null;
        double mean = 0;
        for (float e : env) mean += e;
        mean /= env.length;
        double[] ac = new double[maxLag + 1];
        for (int L = 0; L <= maxLag; L++) {
            double s = 0;
            for (int i = 0; i + L < env.length; i++) s += (env[i] - mean) * (env[i + L] - mean);
            ac[L] = s / (env.length - L);
        }
        double z = ac[0] == 0 ? 1 : ac[0];
        for (int L = 0; L <= maxLag; L++) ac[L] /= z;
        double best = 0, bpm = 0;
        for (double b = 50; b <= 190; b += 0.5) { double s = score(ac, fr, b); if (s > best) { best = s; bpm = b; } }
        double thr = 1.5 * mean;
        int peaks = 0;
        for (int i = 1; i < env.length - 1; i++) if (env[i] > thr && env[i] >= env[i - 1] && env[i] > env[i + 1]) peaks++;
        if (bpm > 0) {
            double L0 = 60 * fr / bpm, r = Math.round(bpm);
            if (bpm > 125 && at(ac, 2 * L0) > 1.25 * at(ac, L0) && score(ac, fr, r / 2) > 0.8 * best) bpm /= 2;
            else if (bpm < 62 && score(ac, fr, Math.round(bpm * 2)) > 0.8 * best) bpm *= 2;
        }
        Tempo t = new Tempo();
        t.bpm = bpm == 0 ? -1 : (int) Math.round(bpm);
        t.rms = 10 * Math.log10(sq / Math.max(1, n) + 1e-12);
        t.density = peaks / Math.max(1e-9, env.length / fr);
        return t;
    }
}
